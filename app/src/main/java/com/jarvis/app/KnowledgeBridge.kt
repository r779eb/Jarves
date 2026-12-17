package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class LearningTopic(
    val id: String,
    val topic: String,
    val level: String, // beginner, intermediate, advanced
    val nextStep: String,
    val updatedAt: Long
)

object KnowledgeBridge {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_TOPICS = "knowledge_bridge_topics_json"

    fun getTopics(context: Context): List<LearningTopic> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOPICS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<LearningTopic>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    LearningTopic(
                        id = obj.optString("id", ""),
                        topic = obj.optString("topic", ""),
                        level = obj.optString("level", "beginner"),
                        nextStep = obj.optString("nextStep", "Asosiy tushunchalar va amaliy mashq"),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun addOrUpdateTopic(
        context: Context,
        topic: String,
        level: String = "beginner",
        nextStep: String = "Asosiy tushunchalar va amaliy mashq"
    ): Boolean {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) return false
        val now = System.currentTimeMillis()
        val list = getTopics(context).toMutableList()
        list.add(
            0,
            LearningTopic(
                id = "lrn_$now",
                topic = cleanTopic,
                level = level.trim().ifEmpty { "beginner" },
                nextStep = nextStep.trim().ifEmpty { "Asosiy tushunchalar va amaliy mashq" },
                updatedAt = now
            )
        )
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("topic", item.topic)
                    put("level", item.level)
                    put("nextStep", item.nextStep)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOPICS, arr.toString())
            .apply()
        return true
    }

    fun buildStudyPlan(topic: String, level: String): String {
        val cleanTopic = topic.trim().ifEmpty { "Yangi mavzu" }
        return when (level.lowercase()) {
            "advanced" -> "Reja ($cleanTopic, yuqori daraja): 1) Chekka holatlar va arxitektura tahlili; 2) Murakkab amaliy topshiriq; 3) Xatolarni solishtirish va takrorlash."
            "intermediate" -> "Reja ($cleanTopic, o'rta daraja): 1) Amaliy misol orqali mustahkamlash; 2) Xatoli holatlarni tahlil qilish; 3) Qisqa test."
            else -> "Reja ($cleanTopic, boshlang'ich daraja): 1) Sodda misol bilan tushunish; 2) 3 ta oddiy amaliy qadam; 3) Qisqa takrorlash."
        }
    }
}
