package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class DocumentNote(
    val id: String,
    val title: String,
    val keyPoints: String,
    val actionItem: String,
    val createdAt: Long
)

object DigitalDocumentIntelligence {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_DOCS = "doc_intelligence_notes_json"

    fun getNotes(context: Context): List<DocumentNote> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DOCS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<DocumentNote>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    DocumentNote(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", ""),
                        keyPoints = obj.optString("keyPoints", ""),
                        actionItem = obj.optString("actionItem", ""),
                        createdAt = obj.optLong("createdAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.createdAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun analyzeTextSnippet(
        context: Context,
        title: String,
        rawText: String
    ): String {
        val cleanTitle = title.trim().ifEmpty { "Hujjat" }
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) return RealityCheck.notCompletedMessage("Hujjat tahlili")

        val sentences = cleanText.split(Regex("[.!?\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        val summary = sentences.take(2).joinToString(". ")
        val action = "$cleanTitle bo'yicha asosiy bandlarni tekshirish"

        val now = System.currentTimeMillis()
        val list = getNotes(context).toMutableList()
        list.add(
            0,
            DocumentNote(
                id = "doc_$now",
                title = cleanTitle,
                keyPoints = summary,
                actionItem = action,
                createdAt = now
            )
        )
        val arr = JSONArray()
        for (item in list.take(30)) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("keyPoints", item.keyPoints)
                    put("actionItem", item.actionItem)
                    put("createdAt", item.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DOCS, arr.toString())
            .apply()

        return "Hujjat ($cleanTitle): $summary. Vazifa: $action. (Eslatma: yuridik yoki moliyaviy yakuniy xulosa mutaxassis tasdig'isiz berilmaydi.)"
    }
  fun analyzeFromUri(context: Context, uri: android.net.Uri): String {
    return try {
      val name = uri.lastPathSegment ?: "Hujjat"
      val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (text.isBlank()) RealityCheck.notCompletedMessage("Fayl matnini o'qish (PDF/rasm uchun matn kiriting)") else analyzeTextSnippet(context, name, text)
    } catch (_: Throwable) { RealityCheck.notCompletedMessage("Fayl o'qish") }
  }
}
