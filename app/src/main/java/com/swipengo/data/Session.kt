package com.swipengo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The signed-in user. Only a revocable token is stored, never the password. */
object Session {
    private lateinit var prefs: SharedPreferences

    var me by mutableStateOf<Me?>(null)
        private set
    @Volatile var token: String? = null
        private set
    var contactSync by mutableStateOf(false)
        private set

    fun init(context: Context) {
        prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
        // The previous version of the app kept the plaintext password here
        context.getSharedPreferences("app_cache", Context.MODE_PRIVATE).edit { clear() }
        token = prefs.getString("token", null)
        me = prefs.getString("me", null)?.let { runCatching { Backend.gson.fromJson(it, Me::class.java) }.getOrNull() }
        contactSync = prefs.getBoolean("contactSync", false)
        if (me == null) token = null
    }

    fun open(auth: AuthResponse) {
        token = auth.token
        prefs.edit { putString("token", auth.token) }
        update(auth.user)
    }

    fun update(user: Me) {
        if (token == null) return
        prefs.edit { putString("me", Backend.gson.toJson(user)) }
        me = user
    }

    fun enableContactSync(on: Boolean) {
        contactSync = on
        prefs.edit { putBoolean("contactSync", on) }
    }

    fun close() {
        token = null
        me = null
        contactSync = false
        prefs.edit { clear() }
    }

    fun expire(expired: String) {
        if (expired == token) close()
    }
}
