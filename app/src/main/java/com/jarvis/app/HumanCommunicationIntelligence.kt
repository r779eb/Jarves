package com.jarvis.app
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
data class MeetingNote(val id: String, val title: String, val summary: String, val createdAt: Long)
object HumanCommunicationIntelligence {
  private const val PREFS_NAME = "jarvis_prefs"
  private const val KEY_NOTES = "human_comm_notes_json"
  fun draftProfessionalReply(msg: String, tone: String = "rasmiy"): String {
    val c = msg.trim()
    if (c.isEmpty()) return "Javob tayyorlash uchun xabar matnini kiriting."
    return "Javob loyihasi ($tone): \"$c\" masalasini ko'rib chiqib, tez orada javob beraman."
  }
  fun summarizePoints(rawText: String): String {
    val parts = rawText.split(Regex("[.!?\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "Umumlashtirish uchun matn kiriting."
    return "Asosiy nuqtalar: " + parts.take(3).joinToString(" | ")
  }
  fun saveMeetingNote(context: Context, title: String, summary: String): Boolean {
    val s = summary.trim(); if (s.isEmpty()) return false
    val now = System.currentTimeMillis()
    val t = title.trim().ifEmpty { "Uchrashuv qaydi" }
    val list = (listOf(MeetingNote("mtg_$now", t, s, now)) + getMeetingNotes(context)).take(30)
    val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("id", it.id); put("title", it.title); put("summary", it.summary); put("createdAt", it.createdAt) }) } }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_NOTES, arr.toString()).apply(); return true
  }
  fun getMeetingNotes(context: Context): List<MeetingNote> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_NOTES, "[]") ?: "[]"
    return try { val arr = JSONArray(raw); (0 until arr.length()).mapNotNull { i -> val o = arr.optJSONObject(i) ?: return@mapNotNull null; MeetingNote(o.optString("id", ""), o.optString("title", ""), o.optString("summary", ""), o.optLong("createdAt", 0L)) }.sortedByDescending { it.createdAt } } catch (_: Throwable) { emptyList() }
  }
}
