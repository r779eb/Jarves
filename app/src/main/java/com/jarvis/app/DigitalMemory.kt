package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class MemoryItem(
    val id: String,
    val title: String,
    val content: String,
    val category: String,
    val updatedAt: Long
)

object DigitalMemory {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_MEMORIES = "digital_memory_items_json"
    private const val KEY_INCOGNITO = "digital_memory_incognito"

    fun isIncognito(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_INCOGNITO, false)
    }

    fun setIncognito(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INCOGNITO, enabled)
            .apply()
    }

    fun getAll(context: Context): List<MemoryItem> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MEMORIES, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<MemoryItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    MemoryItem(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", ""),
                        content = obj.optString("content", ""),
                        category = obj.optString("category", "general"),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveList(context: Context, items: List<MemoryItem>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("content", item.content)
                    put("category", item.category)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MEMORIES, arr.toString())
            .apply()
    }

    fun addMemory(
        context: Context,
        title: String,
        content: String,
        category: String = "general"
    ): Boolean {
        if (isIncognito(context)) return false
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        if (cleanTitle.isEmpty() && cleanContent.isEmpty()) return false

        val now = System.currentTimeMillis()
        val effectiveTitle = if (cleanTitle.isNotEmpty()) cleanTitle else cleanContent.take(36)
        val current = getAll(context).toMutableList()
        val newItem = MemoryItem(
            id = "mem_$now",
            title = effectiveTitle,
            content = cleanContent,
            category = category.ifBlank { "general" },
            updatedAt = now
        )
        current.add(0, newItem)
        saveList(context, current)
        return true
    }

    fun updateMemory(
        context: Context,
        id: String,
        newTitle: String,
        newContent: String
    ): Boolean {
        val current = getAll(context).map { item ->
            if (item.id == id) {
                item.copy(
                    title = newTitle.trim().ifEmpty { item.title },
                    content = newContent.trim().ifEmpty { item.content },
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                item
            }
        }
        saveList(context, current)
        return true
    }

    fun deleteMemory(context: Context, id: String): Boolean {
        val current = getAll(context).filterNot { it.id == id }
        saveList(context, current)
        return true
    }

    fun exportAsJson(context: Context): String {
        val items = getAll(context)
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("content", item.content)
                    put("category", item.category)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        return JSONObject().apply {
            put("module", "DigitalMemory")
            put("incognito", isIncognito(context))
            put("count", items.size)
            put("items", arr)
        }.toString(2)
    }

    // Xotira AI ga faqat savolga haqiqatan mos kelganda va incognito o'chiq bo'lganda yuboriladi.
    // Aks holda shaxsiy yozuvlar har bir savol bilan internetga ketib, javobni ham sekinlashtirardi.
    fun buildContextPrompt(context: Context, query: String): String {
        if (isIncognito(context)) return query
        val items = getAll(context)
        if (items.isEmpty()) return query

        val tokens = query.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}_]+"))
            .filter { it.length >= 3 }
        if (tokens.isEmpty()) return query

        val matched = items.map { item ->
            val hay = "${item.title} ${item.content} ${item.category}".lowercase(Locale.ROOT)
            tokens.count { hay.contains(it) } to item
        }.filter { it.first > 0 }
            .sortedByDescending { it.first }
            .map { it.second }
            .take(3)
        if (matched.isEmpty()) return query

        val sb = StringBuilder()
        sb.append("Foydalanuvchi xotirasidan tegishli ma'lumotlar:\n")
        for (m in matched) {
            sb.append("- [${m.title}] ${m.content}\n")
        }
        sb.append("\nSo'rov: ").append(query)
        return sb.toString()
    }
}
