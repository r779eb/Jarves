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

  fun priorityScore(task: WorkerTask): Int {
    var score = 0
    if (task.deadline.isNotBlank()) score += 50
    if (task.status == WorkerStatus.NEW || task.status == WorkerStatus.PENDING) score += 30
    if (task.category == TaskCategory.HUMAN_REQUIRED) score += 20
    return score
  }
  fun sortByPriorityAndDeadline(tasks: List<WorkerTask>): List<WorkerTask> {
    return tasks.sortedWith(compareByDescending<WorkerTask> { priorityScore(it) }.thenBy { it.deadline.ifBlank { "9999-12-31" } })
  }
  fun discoverGitHubIssues(context: Context, platformId: String, ownerRepo: String, token: String): Pair<Boolean, String> {
    val cleanRepo = ownerRepo.trim().trim('/')
    if (cleanRepo.isBlank() || token.isBlank()) return false to "Repo (owner/name) yoki token kiritilmagan."
    return try {
      val url = java.net.URL("https://api.github.com/repos/\$cleanRepo/issues?state=open")
      val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = "GET"; connectTimeout = 8000; readTimeout = 8000
        setRequestProperty("Authorization", "Bearer \$token")
        setRequestProperty("Accept", "application/vnd.github+json")
      }
      val code = conn.responseCode
      if (code !in 200..299) { conn.disconnect(); logAudit(context, platformId, "DISCOVER", "HTTP \$code", false); return false to "GitHub javobi: HTTP \$code" }
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      conn.disconnect()
      val arr = org.json.JSONArray(body)
      var added = 0
      for (i in 0 until minOf(arr.length(), 15)) {
        val obj = arr.optJSONObject(i) ?: continue
        if (obj.has("pull_request")) continue
        val num = obj.optInt("number", i + 1)
        val title = obj.optString("title", "Issue #\$num")
        val desc = obj.optString("body", "GitHub issue #\$num")
        val task = WorkerTask("gh_\$num", title, platformId, "", TaskUnderstandingEngine.classify(title, desc), WorkerStatus.NEW, desc, "md", "", "", System.currentTimeMillis())
        AutonomousWorkerStore.saveTask(context, task)
        added++
      }
      logAudit(context, platformId, "DISCOVER", "\$added ta yangi vazifa topildi", true)
      true to "\$added ta vazifa yuklab olindi."
    } catch (e: Throwable) {
      val msg = "Discovery xatosi: \${e.message ?: "noma'lum"}"
      logAudit(context, platformId, "DISCOVER", msg, false)
      false to msg
    }
  }

  fun splitCompletedAndOpen(tasks: List<WorkerTask>): Pair<List<WorkerTask>, List<WorkerTask>> {
    val done = tasks.filter { it.status == WorkerStatus.COMPLETED }
    val open = tasks.filterNot { it.status == WorkerStatus.COMPLETED }
    return done to open
  }
  fun findDependentTasks(tasks: List<WorkerTask>, targetTitle: String): List<WorkerTask> {
    val key = targetTitle.trim().lowercase()
    if (key.isEmpty()) return emptyList()
    return tasks.filter { it.requirements.lowercase().contains(key) || it.title.lowercase().contains(key) }
  }

  fun clearAudit(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .edit()
      .remove(KEY_AUDIT)
      .apply()
  }
}
