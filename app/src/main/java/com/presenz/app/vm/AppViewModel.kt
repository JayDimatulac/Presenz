package com.presenz.app.vm

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.presenz.app.data.AuthStore
import com.presenz.app.data.PresenzDb

/** Shared by all screens: the database, the local sign-in, and the PIN lockout. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    val db = PresenzDb.get(app)
    val auth = AuthStore(app)

    var role by mutableStateOf("")
        private set

    private var fails = 0
    private var lockUntil = 0L

    /** Returns an error message, or null when the PIN is right (and the role is signed in). */
    fun tryPin(role: String, pin: String): String? {
        val now = System.currentTimeMillis()
        if (now < lockUntil) return "Too many attempts. Try again in ${(lockUntil - now) / 1000 + 1} s."
        if (auth.verify(role, pin)) {
            fails = 0
            this.role = role
            return null
        }
        fails++
        if (fails >= 5) {
            fails = 0
            lockUntil = now + 30_000
            return "Too many attempts. Locked for 30 seconds."
        }
        return "Wrong PIN. ${5 - fails} tries left."
    }

    fun signOut() { role = "" }
}
