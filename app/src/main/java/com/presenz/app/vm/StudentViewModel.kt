package com.presenz.app.vm

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.presenz.app.ble.StudentClient

class StudentViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("presenz", Context.MODE_PRIVATE)
    private val client = StudentClient(app)
    val state = client.state

    var name by mutableStateOf(prefs.getString("name", "") ?: "")
    var studentId by mutableStateOf(prefs.getString("id", "") ?: "")

    private val deviceId: String =
        Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    fun checkIn() {
        prefs.edit().putString("name", name).putString("id", studentId).apply()
        client.start(name, studentId, deviceId)
    }

    fun reset() = client.reset()

    override fun onCleared() = client.reset()
}
