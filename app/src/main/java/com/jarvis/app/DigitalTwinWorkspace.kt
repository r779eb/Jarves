package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ProjectItem(
    val id: String,
    val name: String,
    val status: String, // active, paused, done
    val nextStep: String,
    val updatedAt: Long
)

object DigitalTwinWorkspace {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_PROJECTS = "digital_twin_projects_json"

    fun getProjects(context: Context): List<ProjectItem> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROJECTS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ProjectItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    ProjectItem(
                        id = obj.optString("id", ""),
                        name = obj.optString("name", ""),
                        status = obj.optString("status", "active"),
                        nextStep = obj.optString("nextStep", "Keyingi bosqichni belgilash"),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveProjects(context: Context, items: List<ProjectItem>) {
        val arr = JSONArray()
        for (p in items) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("status", p.status)
                    put("nextStep", p.nextStep)
                    put("updatedAt", p.updatedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROJECTS, arr.toString())
            .apply()
    }

    fun addOrUpdateProject(
        context: Context,
        name: String,
        nextStep: String = "Keyingi vazifani bajarish",
        status: String = "active"
    ): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        val now = System.currentTimeMillis()
        val cleanStep = nextStep.trim().ifEmpty { "Keyingi vazifani bajarish" }
        val existing = getProjects(context)
        val found = existing.find { it.name.equals(cleanName, ignoreCase = true) }

        val updated = if (found != null) {
            existing.map {
                if (it.id == found.id) {
                    it.copy(status = status, nextStep = cleanStep, updatedAt = now)
                } else {
                    it
                }
            }
        } else {
            listOf(
                ProjectItem(
                    id = "prj_$now",
                    name = cleanName,
                    status = status,
                    nextStep = cleanStep,
                    updatedAt = now
                )
            ) + existing
        }
        saveProjects(context, updated)
        return true
    }

    fun cycleStatus(context: Context, id: String): Boolean {
        val order = listOf("active", "paused", "done")
        val now = System.currentTimeMillis()
        val updated = getProjects(context).map { p ->
            if (p.id == id) {
                val nextIdx = (order.indexOf(p.status) + 1) % order.size
                p.copy(status = order[nextIdx], updatedAt = now)
            } else {
                p
            }
        }
        saveProjects(context, updated)
        return true
    }

    fun deleteProject(context: Context, id: String): Boolean {
        val updated = getProjects(context).filterNot { it.id == id }
        saveProjects(context, updated)
        return true
    }

    fun buildSummaryReport(context: Context): String {
        val list = getProjects(context)
        if (list.isEmpty()) return "Hozircha loyihalar ro'yxati bo'sh."
        val active = list.filter { it.status == "active" }
        val paused = list.filter { it.status == "paused" }
        val done = list.filter { it.status == "done" }

        val sb = StringBuilder()
        sb.append("Loyihalar hisoboti: faol ${active.size}, to'xtatilgan ${paused.size}, yakunlangan ${done.size}.\n")
        val unfinished = active + paused
        if (unfinished.isNotEmpty()) {
            val top = unfinished.first()
            sb.append("Davom ettirish: ${top.name} -> ${top.nextStep}.")
        }
        return sb.toString()
    }
}
