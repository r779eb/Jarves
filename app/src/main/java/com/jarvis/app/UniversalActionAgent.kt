package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ActionAuditEntry(
    val id: String,
    val actionType: String,
    val target: String,
    val status: String,
    val detail: String,
    val timestamp: Long
)

object UniversalActionAgent {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_PENDING = "uaa_pending_action_json"
    private const val KEY_AUDIT = "uaa_audit_log_json"

    fun requestConfirmation(
        context: Context,
        actionType: String,
        target: String,
        detail: String
    ): String {
        val now = System.currentTimeMillis()
        val entry = ActionAuditEntry(
            id = "act_$now",
            actionType = actionType.trim(),
            target = target.trim(),
            status = "pending",
            detail = detail.trim(),
            timestamp = now
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING, entry.toJson().toString())
            .apply()
        appendAudit(context, entry)
        return "Tasdiq talab etiladi: ${entry.actionType} -> ${entry.target}. 'tasdiqlayman' yoki 'bekor qil' deng."
    }

    fun getPending(context: Context): ActionAuditEntry? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING, null) ?: return null
        return try {
            fromJson(JSONObject(raw))
        } catch (_: Throwable) {
            null
        }
    }

    fun confirmPending(context: Context): String {
        val pending = getPending(context)
            ?: return RealityCheck.notCompletedMessage("Kutilayotgan tasdiq amali")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING)
            .apply()
        val executed = pending.copy(
            status = "executed",
            detail = if (pending.detail.isNotBlank()) pending.detail else "Tasdiqlandi",
            timestamp = System.currentTimeMillis()
        )
        appendAudit(context, executed)
        return "Bajarildi: ${executed.actionType} (${executed.target})."
    }

    fun cancelPending(context: Context): String {
        val pending = getPending(context)
            ?: return "Bekor qilinadigan amal yo'q."
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING)
            .apply()
        val cancelled = pending.copy(
            status = "cancelled",
            detail = "Bekor qilindi",
            timestamp = System.currentTimeMillis()
        )
        appendAudit(context, cancelled)
        return "Bekor qilindi: ${cancelled.actionType} (${cancelled.target})."
    }

    fun recordFailure(context: Context, actionType: String, target: String, reason: String) {
        val failed = ActionAuditEntry(
            id = "err_${System.currentTimeMillis()}",
            actionType = actionType.trim(),
            target = target.trim(),
            status = "failed",
            detail = reason.trim(),
            timestamp = System.currentTimeMillis()
        )
        appendAudit(context, failed)
    }

    fun getAuditLog(context: Context): List<ActionAuditEntry> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AUDIT, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ActionAuditEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(fromJson(obj))
            }
            list.sortedByDescending { it.timestamp }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun appendAudit(context: Context, entry: ActionAuditEntry) {
        val current = getAuditLog(context).toMutableList()
        current.add(0, entry)
        val trimmed = current.take(40)
        val arr = JSONArray()
        for (item in trimmed) {
            arr.put(item.toJson())
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AUDIT, arr.toString())
            .apply()
    }

    private fun ActionAuditEntry.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("actionType", actionType)
        put("target", target)
        put("status", status)
        put("detail", detail)
        put("timestamp", timestamp)
    }

    private fun fromJson(obj: JSONObject): ActionAuditEntry = ActionAuditEntry(
        id = obj.optString("id", ""),
        actionType = obj.optString("actionType", ""),
        target = obj.optString("target", ""),
        status = obj.optString("status", "pending"),
        detail = obj.optString("detail", ""),
        timestamp = obj.optLong("timestamp", 0L)
    )
}
