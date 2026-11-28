package com.presenz.app.vm

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.presenz.app.ble.CheckInState
import com.presenz.app.ble.StudentClient
import com.presenz.app.data.PresenzDb
import kotlinx.coroutines.launch

class StudentViewModel(app: Application) : AndroidViewModel(app) {
    private val db = PresenzDb.get(app)
    private val client = StudentClient(app)
    val state = client.state

    private val deviceId: String =
        Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    init {
        // keep the student's own history (Records and Alerts tabs)
        viewModelScope.launch {
            state.collect { s ->
                when (s) {
                    is CheckInState.Success ->
                        db.addEvent(if (s.late) "LATE" else "PRESENT", s.courseCode, s.courseName, s.sessionNo, "")
                    is CheckInState.Failed ->
                        if (s.rejected) db.addEvent("BLOCKED", "", "", 0, s.reason)
                    else -> {}
                }
            }
        }
    }

    fun checkIn(name: String, srCode: String) = client.start(name, srCode, deviceId)

    fun reset() = client.reset()

    override fun onCleared() = client.reset()
}
