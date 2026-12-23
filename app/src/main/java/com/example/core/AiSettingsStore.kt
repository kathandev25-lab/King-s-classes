package com.example.core

import android.content.Context
import java.security.MessageDigest

object AiSettingsStore {
    private const val PREFS_NAME = "kings_classes_ai_prefs"
    private const val KEY_USER_GEMINI_API_KEY = "user_gemini_api_key"
    // SHA-256 digest of the configured Master Mode unlock code
    private const val MASTER_CODE_SHA256 =
        "d9daa663b47c9be3bc19d29feca7be5c52bf3c58058d1466c1d6b3bbd0577a76"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getPersonalApiKey(context: Context): String =
        prefs(context).getString(KEY_USER_GEMINI_API_KEY, "").orEmpty().trim()

    fun savePersonalApiKey(context: Context, key: String) {
        val clean = key.trim()
        prefs(context).edit().apply {
            if (clean.isEmpty()) remove(KEY_USER_GEMINI_API_KEY)
            else putString(KEY_USER_GEMINI_API_KEY, clean)
        }.commit()
    }

    fun clearPersonalApiKey(context: Context) {
        prefs(context).edit().remove(KEY_USER_GEMINI_API_KEY).commit()
    }

    fun maskedKeyLabel(key: String): String {
        val clean = key.trim()
        if (clean.isBlank()) return ""
        return if (clean.length <= 6) "••••••" else "••••${clean.takeLast(4)}"
    }

    fun verifyMasterPassword(input: String): Boolean {
        val clean = input.trim()
        if (clean.isEmpty()) return false
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(clean.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            digest.toByteArray(Charsets.UTF_8),
            MASTER_CODE_SHA256.toByteArray(Charsets.UTF_8)
        )
    }
}
