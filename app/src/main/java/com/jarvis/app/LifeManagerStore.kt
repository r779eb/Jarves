package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class LifeTask(
    val id: String,
    val title: String,
    val category: String, // task, payment, meeting, trip, goal
    val dueOffsetHours: Int,
    val done: Boolean,
    val createdAt: Long
)

object LifeManagerStore {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_TASKS = "life_manager_tasks_json"

    fun getAll(context: Context): List<LifeTask> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TASKS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<LifeTask>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    LifeTask(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", ""),
                        category = obj.optString("category", "task"),
                        dueOffsetHours = obj.optInt("dueOffsetHours", 24),
                        done = obj.optBoolean("done", false),
                        createdAt = obj.optLong("createdAt", 0L)
                    )
                )
            }
            list.sortedBy { it.done }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, tasks: List<LifeTask>) {
        val arr = JSONArray()
        for (t in tasks) {
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("category", t.category)
                    put("dueOffsetHours", t.dueOffsetHours)
                    put("done", t.done)
                    put("createdAt", t.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TASKS, arr.toString())
            .apply()
    }

    fun addTask(
        context: Context,
        title: String,
        category: String = "task",
        dueOffsetHours: Int = 24
    ): Boolean {
        val clean = title.trim()
        if (clean.isEmpty()) return false
        val now = System.currentTimeMillis()
        val inferredCategory = if (category == "task") inferCategory(clean) else category
        val list = getAll(context).toMutableList()
        list.add(
            0,
            LifeTask(
                id = "tsk_$now",
                title = clean,
                category = inferredCategory,
                dueOffsetHours = dueOffsetHours.coerceAtLeast(1),
                done = false,
                createdAt = now
            )
        )
        saveAll(context, list)
        return true
    }

    fun toggleDone(context: Context, id: String): Boolean {
        val updated = getAll(context).map {
            if (it.id == id) it.copy(done = !it.done) else it
        }
        saveAll(context, updated)
        return true
    }

    fun deleteTask(context: Context, id: String): Boolean {
        val updated = getAll(context).filterNot { it.id == id }
        saveAll(context, updated)
        return true
    }

    fun getPredictions(context: Context): List<String> {
        val openTasks = getAll(context).filterNot { it.done }
        val tips = mutableListOf<String>()

        if (openTasks.size >= 5) {
            tips.add("Ehtimoliy yuklama: ${openTasks.size} ta bajarilmagan vazifa bor. Eng muhim 2 tasini birinchi bajaring.")
        }

        val urgentPayments = openTasks.filter { it.category == "payment" && it.dueOffsetHours <= 24 }
        if (urgentPayments.isNotEmpty()) {
            tips.add("To'lov muddati yaqin: ${urgentPayments.first().title} bo'yicha tekshiruv qiling.")
        }

        val urgentMeetings = openTasks.filter { it.category == "meeting" && it.dueOffsetHours <= 6 }
        if (urgentMeetings.isNotEmpty()) {
            tips.add("Uchrashuv yaqin: ${urgentMeetings.first().title} ga tayyorgarlik va yo'l vaqtini hisoblang.")
        }

        val trips = openTasks.filter { it.category == "trip" }
        if (trips.isNotEmpty()) {
            tips.add("Safar tayyorgarligi: ${trips.first().title} uchun hujjat, zaryad va zarur narsalarni tekshiring.")
        }

        if (tips.isEmpty()) {
            tips.add("Hozircha favqulodda kechikish yoki to'lov xavfi aniqlanmadi.")
        }
        return tips
    }

    private fun inferCategory(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("to'lov") || lower.contains("tolov") || lower.contains("pul") -> "payment"
            lower.contains("uchrashuv") || lower.contains("majlis") || lower.contains("ko'rish") -> "meeting"
            lower.contains("safar") || lower.contains("yo'l") || lower.contains("sayohat") -> "trip"
            lower.contains("maqsad") -> "goal"
            else -> "task"
        }
    }
}
