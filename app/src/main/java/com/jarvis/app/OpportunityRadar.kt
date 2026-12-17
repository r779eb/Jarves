package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class OpportunityItem(
    val id: String,
    val title: String,
    val kind: String, // job, grant, scholarship, contest, course, business, partnership
    val deadline: String,
    val source: String,
    val savedAt: Long
)

object OpportunityRadar {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_OPPS = "opportunity_radar_items_json"

    fun getAll(context: Context): List<OpportunityItem> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OPPS, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<OpportunityItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                out.add(
                    OpportunityItem(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", ""),
                        kind = obj.optString("kind", "course"),
                        deadline = obj.optString("deadline", "Ko'rsatilmagan"),
                        source = obj.optString("source", "Rasmiy manba ko'rsatilmagan"),
                        savedAt = obj.optLong("savedAt", 0L)
                    )
                )
            }
            out.sortedByDescending { it.savedAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun addOpportunity(
        context: Context,
        title: String,
        kind: String = "course",
        deadline: String = "Ko'rsatilmagan",
        source: String = "Rasmiy manba ko'rsatilmagan"
    ): Boolean {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return false
        val now = System.currentTimeMillis()
        val list = getAll(context).toMutableList()
        list.add(
            0,
            OpportunityItem(
                id = "opp_$now",
                title = cleanTitle,
                kind = kind.trim().ifEmpty { "course" },
                deadline = deadline.trim().ifEmpty { "Ko'rsatilmagan" },
                source = source.trim().ifEmpty { "Rasmiy manba ko'rsatilmagan" },
                savedAt = now
            )
        )
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("kind", item.kind)
                    put("deadline", item.deadline)
                    put("source", item.source)
                    put("savedAt", item.savedAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OPPS, arr.toString())
            .apply()
        return true
    }

    fun searchByInterest(context: Context, query: String): List<OpportunityItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        val all = getAll(context)
        if (q.isEmpty()) return all
        return all.filter {
            it.title.lowercase(Locale.ROOT).contains(q) ||
                it.kind.lowercase(Locale.ROOT).contains(q) ||
                it.source.lowercase(Locale.ROOT).contains(q)
        }
    }
}
