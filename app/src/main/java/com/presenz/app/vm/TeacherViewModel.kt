package com.presenz.app.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.presenz.app.ble.TeacherBeacon
import com.presenz.app.data.AttendanceRecord
import com.presenz.app.data.BleConfig
import com.presenz.app.data.CodeGenerator
import com.presenz.app.data.PresenzDb
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class TeacherViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        /** Check-ins after this many minutes from the start count as late. */
        const val LATE_AFTER_MS = 10 * 60 * 1000L
    }

    data class UiState(
        val started: Boolean = false,
        val running: Boolean = false,
        val courseId: Long = 0,
        val courseCode: String = "",
        val courseName: String = "",
        val sessionId: Long = 0,
        val sessionNo: Int = 0,
        val enrolled: Int = 0,
        val code: String = "------",
        val progress: Float = 1f,
        val records: List<AttendanceRecord> = emptyList(),
        val notice: String? = null
    )

    private val db = PresenzDb.get(app)
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var secret = CodeGenerator.newSecret()
    private var beacon: TeacherBeacon? = null
    private var ticker: Job? = null
    private var lastWindow = -1L
    private var startedAt = 0L
    private val results = ConcurrentHashMap<String, String>()

    fun start(courseId: Long) {
        if (_ui.value.started) return
        val course = db.courses().firstOrNull { it.id == courseId } ?: return
        val (sid, no) = db.startSession(courseId)
        startedAt = System.currentTimeMillis()
        secret = CodeGenerator.newSecret()
        lastWindow = CodeGenerator.currentWindow()
        val code = CodeGenerator.codeFor(secret, lastWindow)
        _ui.value = UiState(
            started = true, running = true, courseId = courseId, courseCode = course.code, courseName = course.name,
            sessionId = sid, sessionNo = no, enrolled = course.enrolled, code = code
        )
        beacon = TeacherBeacon(getApplication(), ::handleWrite) { results[it] }.also { it.start(code) }
        ticker = viewModelScope.launch {
            while (isActive) { tick(); delay(250) }
        }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val w = CodeGenerator.currentWindow(now)
        if (w != lastWindow) {                          // rotate the code
            lastWindow = w
            val c = CodeGenerator.codeFor(secret, w)
            beacon?.advertise(c)
            _ui.update { it.copy(code = c) }
        }
        _ui.update { it.copy(progress = CodeGenerator.msLeft(now) / CodeGenerator.WINDOW_MS.toFloat()) }
    }

    private fun alert(msg: String) {
        db.addAlert("${_ui.value.courseCode}: $msg")
        _ui.update { it.copy(notice = msg) }
    }

    /** Called from the Bluetooth thread. Returns a GATT status. */
    @Synchronized
    private fun handleWrite(payload: String, address: String): Int {
        val s = _ui.value
        val p = payload.split("|")
        if (p.size < 5 || !s.running) return BleConfig.STATUS_BAD
        val (code, typedName, rawId, rssiStr, dev) = p
        val sr = rawId.trim().uppercase()
        if (sr.isBlank() || dev.isBlank()) return BleConfig.STATUS_BAD

        // 1. rotating code (proof the student heard the broadcast just now)
        if (!CodeGenerator.isValid(secret, code)) {
            alert("Expired code from $sr")
            return BleConfig.STATUS_EXPIRED
        }
        // 2. class list (if the teacher added one)
        val rosterName = db.rosterName(s.courseId, sr)
        if (s.enrolled > 0 && rosterName == null) {
            alert("$sr is not on the class list")
            return BleConfig.STATUS_NOT_ENROLLED
        }
        // 3. one check-in per SR-code and per phone in this session
        if (s.records.any { it.studentId == sr || it.deviceId == dev }) {
            _ui.update { it.copy(notice = "Blocked duplicate check-in ($sr)") }
            return BleConfig.STATUS_DUPLICATE
        }
        // 4. one phone <-> one SR-code, remembered across sessions
        val bind = db.verifyAndBind(sr, dev)
        if (bind != BleConfig.STATUS_OK) {
            alert(
                if (bind == BleConfig.STATUS_CODE_OTHER_PHONE) "$sr is registered to another phone"
                else "A phone registered to another SR-code tried $sr"
            )
            return bind
        }

        val now = System.currentTimeMillis()
        val late = now - startedAt > LATE_AFTER_MS
        val rec = AttendanceRecord(
            studentName = rosterName ?: typedName.ifBlank { sr },
            studentId = sr, timestamp = now, rssi = rssiStr.toIntOrNull() ?: 0,
            deviceId = dev, status = if (late) "LATE" else "PRESENT"
        )
        db.addAttendance(s.sessionId, rec)
        results[address] = "${s.courseCode}|${s.courseName}|${s.sessionNo}|${if (late) "L" else "P"}"
        _ui.update { it.copy(records = it.records + rec, notice = null) }
        return BleConfig.STATUS_OK
    }

    fun end() {
        if (!_ui.value.running) return
        ticker?.cancel()
        beacon?.stop()
        beacon = null
        db.endSession(_ui.value.sessionId)
        _ui.update { it.copy(running = false, progress = 0f) }
    }

    override fun onCleared() { end() }
}
