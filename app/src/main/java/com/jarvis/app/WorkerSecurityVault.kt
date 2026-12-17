package com.jarvis.app

import android.content.Context
import android.util.Base64

object WorkerSecurityVault {
    private const val VAULT_PREFS = "jarvis_worker_vault"

    private fun keyFor(platformId: String): String {
        val clean = platformId.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_")
        return "tok_${clean.ifEmpty { "default" }}"
    }

    fun writeToken(context: Context, platformId: String, rawToken: String) {
        val trimmed = rawToken.trim()
        val encoded = if (trimmed.isEmpty()) "" else Base64.encodeToString(
            trimmed.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(keyFor(platformId), encoded)
            .apply()
    }

    fun readToken(context: Context, platformId: String): String {
        val encoded = context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .getString(keyFor(platformId), "")
            .orEmpty()
        if (encoded.isBlank()) return ""
        return try {
            String(Base64.decode(encoded, Base64.NO_WRAP), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    fun clearToken(context: Context, platformId: String) {
        context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(keyFor(platformId))
            .apply()
    }
}
