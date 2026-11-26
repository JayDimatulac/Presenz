package com.presenz.app.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.presenz.app.ble.TeacherBeacon
import com.presenz.app.data.AttendanceRecord
import com.presenz.app.data.BleConfig
import com.presenz.app.data.CodeGenerator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TeacherViewModel(app: Application) : AndroidViewModel(app) {

    data class UiState(
        val running: Boolean = false,
        val subject: String = "",
        val code: String = "------",
        val progress: Float = 1f,
        val records: List<AttendanceRecord> = emptyList(),
        val notice: String? = null
    )

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var secret = CodeGenerator.newSecret()
    private var beacon: TeacherBeacon? = null
    private var ticker: Job? = null
    private var lastWindow = -1L

    fun start(subject: String) {
        secret = CodeGenerator.newSecret()
        lastWindow = CodeGenerator.currentWindow()
        val code = CodeGenerator.codeFor(secret, lastWindow)
        beacon = TeacherBeacon(getApplication(), ::handleWrite).also { it.start(code) }
        _ui.value = UiState(running = true, subject = subject, code = code)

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

    /** Called from the Bluetooth thread. Returns a GATT status. */
    @Synchronized
    private fun handleWrite(payload: String): Int {
        val p = payload.split("|")
        if (p.size < 5 || !_ui.value.running) return BleConfig.STATUS_BAD
        val (code, name, id, rssiStr, dev) = p

        if (!CodeGenerator.isValid(secret, code)) {
            _ui.update { it.copy(notice = "Rejected $name: expired code") }
            return BleConfig.STATUS_EXPIRED
        }
        if (_ui.value.records.any { it.studentId == id || it.deviceId == dev }) {
            _ui.update { it.copy(notice = "Blocked duplicate check-in ($name)") }
            return BleConfig.STATUS_DUPLICATE
        }
        val rec = AttendanceRecord(name, id, System.currentTimeMillis(), rssiStr.toIntOrNull() ?: 0, dev)
        _ui.update { it.copy(records = it.records + rec, notice = null) }
        return BleConfig.STATUS_OK
    }

    fun end() {
        ticker?.cancel()
        beacon?.stop()
        beacon = null
        _ui.update { it.copy(running = false, progress = 0f) }
    }

    fun newSession() { end(); _ui.value = UiState() }

    override fun onCleared() { end() }
}
