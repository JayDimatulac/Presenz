package com.presenz.app.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Local sign-in for each role ("student" / "teacher").
 * The PIN is never stored: only a salted SHA-256 hash is kept on the phone.
 */
class AuthStore(context: Context) {
    private val p = context.getSharedPreferences("presenz_auth", Context.MODE_PRIVATE)

    fun hasProfile(role: String) = p.contains("$role.pin")
    fun code(role: String): String = p.getString("$role.code", "") ?: ""
    fun name(role: String): String = p.getString("$role.name", "") ?: ""

    fun register(role: String, code: String, name: String, pin: String) {
        val salt = ByteArray(8).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        p.edit()
            .putString("$role.code", code.trim().uppercase())
            .putString("$role.name", name.trim())
            .putString("$role.salt", salt)
            .putString("$role.pin", hash(salt, pin))
            .apply()
    }

    fun verify(role: String, pin: String): Boolean {
        val salt = p.getString("$role.salt", "") ?: ""
        return hash(salt, pin) == p.getString("$role.pin", null)
    }

    fun clear(role: String) {
        p.edit().remove("$role.code").remove("$role.name").remove("$role.salt").remove("$role.pin").apply()
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }
}
