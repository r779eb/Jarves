package com.jarvis.app
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
object WorkerDiscoveryAndAudit {
  private const val PREFS = "jarvis_prefs"
  private const val KEY_PLATFORMS = "aw_platforms_json"
  private const val KEY_AUDIT = "aw_audit_json"
  fun savePlatform(context: Context, p: ConnectedPlatform) {
    val list = (listOf(p) + getPlatforms(context).filterNot { it.id == p.id }).take(25)
    val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("id", it.id); put("name", it.name); put("type", it.type); put("baseUrl", it.baseUrl); put("authType", it.authType); put("connected", it.connected) }) } }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PLATFORMS, arr.toString()).apply()
  }
  fun disconnectPlatform(context: Context, id: String) {
    val updated = getPlatforms(context).map { if (it.id == id) it.copy(connected = false) else it }
    val arr = JSONArray().apply { updated.forEach { put(JSONObject().apply { put("id", it.id); put("name", it.name); put("type", it.type); put("baseUrl", it.baseUrl); put("authType", it.authType); put("connected", it.connected) }) } }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PLATFORMS, arr.toString()).apply()
  }
  fun getPlatforms(context: Context): List<ConnectedPlatform> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PLATFORMS, "[]") ?: "[]"
    return try { val a = JSONArray(raw); (0 until a.length()).mapNotNull { i -> val o = a.optJSONObject(i) ?: return@mapNotNull null; ConnectedPlatform(o.optString("id"), o.optString("name"), o.optString("type"), o.optString("baseUrl"), o.optString("authType"), o.optBoolean("connected", false)) } } catch (_: Throwable) { emptyList() }
  }
  fun logAudit(context: Context, taskId: String, action: String, detail: String, success: Boolean) {
    val rec = WorkerAuditRecord(System.currentTimeMillis(), taskId, action, detail, success)
    val list = (listOf(rec) + getAudit(context)).take(80)
    val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("timestamp", it.timestamp); put("taskId", it.taskId); put("action", it.action); put("detail", it.detail); put("success", it.success) }) } }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_AUDIT, arr.toString()).apply()
  }
  fun getAudit(context: Context): List<WorkerAuditRecord> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_AUDIT, "[]") ?: "[]"
    return try { val a = JSONArray(raw); (0 until a.length()).mapNotNull { i -> val o = a.optJSONObject(i) ?: return@mapNotNull null; WorkerAuditRecord(o.optLong("timestamp"), o.optString("taskId"), o.optString("action"), o.optString("detail"), o.optBoolean("success", false)) } } catch (_: Throwable) { emptyList() }
  }
}
