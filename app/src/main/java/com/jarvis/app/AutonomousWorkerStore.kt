package com.jarvis.app
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
object AutonomousWorkerStore {
  private const val PREFS = "jarvis_prefs"
  private const val KEY_TASKS = "aw_tasks_json"
  fun getTasks(context: Context): List<WorkerTask> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TASKS, "[]") ?: "[]"
    return try { val a = JSONArray(raw); (0 until a.length()).mapNotNull { i -> val o = a.optJSONObject(i) ?: return@mapNotNull null; WorkerTask(o.optString("id"), o.optString("title"), o.optString("platformId"), o.optString("deadline"), TaskCategory.valueOf(o.optString("category", "FULL_AUTO")), WorkerStatus.valueOf(o.optString("status", "NEW")), o.optString("requirements"), o.optString("outputFormat"), o.optString("outputFilePath"), o.optString("lastError"), o.optLong("updatedAt")) }.sortedByDescending { it.updatedAt } } catch (_: Throwable) { emptyList() }
  }
  fun saveTask(context: Context, t: WorkerTask) {
    val list = (listOf(t) + getTasks(context).filterNot { it.id == t.id }).take(50)
    val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("id", it.id); put("title", it.title); put("platformId", it.platformId); put("deadline", it.deadline); put("category", it.category.name); put("status", it.status.name); put("requirements", it.requirements); put("outputFormat", it.outputFormat); put("outputFilePath", it.outputFilePath); put("lastError", it.lastError); put("updatedAt", it.updatedAt) }) } }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TASKS, arr.toString()).apply()
  }
  fun buildDashboardSummary(context: Context): String {
    val list = getTasks(context)
    return "WORK DASHBOARD: Yangi=${list.count{it.status==WorkerStatus.NEW}}, Kutilmoqda=${list.count{it.status==WorkerStatus.PENDING}}, Jarayonda=${list.count{it.status==WorkerStatus.IN_PROGRESS}}, Tasdiqda=${list.count{it.status==WorkerStatus.WAITING_APPROVAL}}, Tugagan=${list.count{it.status==WorkerStatus.COMPLETED}}, Xato=${list.count{it.status==WorkerStatus.FAILED}}"
  }

  fun getByStatus(context: Context, status: WorkerStatus): List<WorkerTask> = getTasks(context).filter { it.status == status }
  fun getUploadedFiles(context: Context): List<WorkerTask> = getTasks(context).filter { it.outputFilePath.isNotBlank() }
  fun updateTaskStatus(context: Context, taskId: String, status: WorkerStatus, filePath: String? = null, error: String? = null): WorkerTask? {
    val cur = getTasks(context).firstOrNull { it.id == taskId } ?: return null
    val next = cur.copy(status = status, outputFilePath = filePath ?: cur.outputFilePath, lastError = error ?: cur.lastError, updatedAt = System.currentTimeMillis())
    saveTask(context, next)
    return next
  }

  fun deleteTask(context: Context, taskId: String): Boolean {
    val cur = getTasks(context)
    val next = cur.filterNot { it.id == taskId }
    if (next.size == cur.size) return false
    val arr = org.json.JSONArray()
    next.forEach { item ->
      val obj = org.json.JSONObject()
      obj.put("id", item.id)
      obj.put("title", item.title)
      obj.put("platformId", item.platformId)
      obj.put("deadline", item.deadline)
      obj.put("category", item.category.name)
      obj.put("status", item.status.name)
      obj.put("requirements", item.requirements)
      obj.put("outputFormat", item.outputFormat)
      obj.put("outputFilePath", item.outputFilePath)
      obj.put("lastError", item.lastError)
      obj.put("updatedAt", item.updatedAt)
      arr.put(obj)
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TASKS, arr.toString()).apply()
    return true
  }
}
