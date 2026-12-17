package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class FeedbackRecord(
    val id: String,
    val positive: Boolean,
    val note: String,
    val createdAt: Long
)

object SelfImprovementFeedbackLoop {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_FEEDBACK = "feedback_loop_records_json"

    fun recordFeedback(context: Context, positive: Boolean, note: String = ""): Boolean {
        val cleanNote = note.trim().ifEmpty {
            if (positive) "Foydali javob" else "Xato yoki noto'g'ri tavsiya"
        }
        val now = System.currentTimeMillis()
        val list = getRecords(context).toMutableList()
        list.add(
            0,
            FeedbackRecord(
                id = "fb_$now",
                positive = positive,
                note = cleanNote,
                createdAt = now
            )
        )
        val trimmed = list.take(50)
        val arr = JSONArray()
        for (r in trimmed) {
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("positive", r.positive)
                    put("note", r.note)
                    put("createdAt", r.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FEEDBACK, arr.toString())
            .apply()
        return true
    }

    fun getRecords(context: Context): List<FeedbackRecord> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FEEDBACK, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<FeedbackRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    FeedbackRecord(
                        id = obj.optString("id", ""),
                        positive = obj.optBoolean("positive", true),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.createdAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun buildQualityReport(context: Context): String {
        val records = getRecords(context)
        if (records.isEmpty()) {
            return "Baholash ma'lumotlari hali yo'q. (Eslatma: tizim kod yoki xavfsizlik qoidalarini mustaqil o'zgartirmaydi.)"
        }
        val good = records.count { it.positive }
        val bad = records.size - good
        val pct = (good * 100) / records.size

        val issueCounts = mutableMapOf<String, Int>()
        for (r in records.filterNot { it.positive }) {
            val key = r.note.lowercase(Locale.ROOT).trim()
            if (key.isNotEmpty()) {
                issueCounts[key] = (issueCounts[key] ?: 0) + 1
            }
        }
        val topIssue = issueCounts.entries.maxByOrNull { it.value }
        val issueText = if (topIssue != null) {
            "Takroriy muammo: ${topIssue.key} (${topIssue.value} marta)."
        } else {
            "Takroriy xato qayd etilmagan."
        }
        return "Sifat: $pct% ($good ijobiy / $bad salbiy). $issueText"
    }
}
