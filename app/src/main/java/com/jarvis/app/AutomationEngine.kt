package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class AutomationRule(
    val id: String,
    val name: String,
    val triggerKeyword: String,
    val actionSummary: String,
    val enabled: Boolean,
    val createdAt: Long
)

object AutomationEngine {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_RULES = "automation_rules_json"

    fun getRules(context: Context): List<AutomationRule> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RULES, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<AutomationRule>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    AutomationRule(
                        id = obj.optString("id", ""),
                        name = obj.optString("name", ""),
                        triggerKeyword = obj.optString("triggerKeyword", ""),
                        actionSummary = obj.optString("actionSummary", ""),
                        enabled = obj.optBoolean("enabled", true),
                        createdAt = obj.optLong("createdAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.createdAt }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveRules(context: Context, rules: List<AutomationRule>) {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("triggerKeyword", r.triggerKeyword)
                    put("actionSummary", r.actionSummary)
                    put("enabled", r.enabled)
                    put("createdAt", r.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RULES, arr.toString())
            .apply()
    }

    fun addRule(
        context: Context,
        name: String,
        triggerKeyword: String,
        actionSummary: String
    ): Boolean {
        val cleanTrigger = triggerKeyword.trim()
        val cleanAction = actionSummary.trim()
        if (cleanTrigger.isEmpty() || cleanAction.isEmpty()) return false
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifEmpty { "$cleanTrigger -> $cleanAction" }
        val rules = getRules(context).toMutableList()
        rules.add(
            0,
            AutomationRule(
                id = "rule_$now",
                name = cleanName,
                triggerKeyword = cleanTrigger,
                actionSummary = cleanAction,
                enabled = true,
                createdAt = now
            )
        )
        saveRules(context, rules)
        return true
    }

    fun toggleRule(context: Context, id: String): Boolean {
        val updated = getRules(context).map {
            if (it.id == id) it.copy(enabled = !it.enabled) else it
        }
        saveRules(context, updated)
        return true
    }

    fun deleteRule(context: Context, id: String): Boolean {
        val updated = getRules(context).filterNot { it.id == id }
        saveRules(context, updated)
        return true
    }

    fun matchTrigger(context: Context, inputText: String): AutomationRule? {
        val lower = inputText.lowercase(Locale.ROOT)
        return getRules(context).firstOrNull { rule ->
            rule.enabled && rule.triggerKeyword.isNotBlank() &&
                lower.contains(rule.triggerKeyword.lowercase(Locale.ROOT))
        }
    }
  fun editRule(context: Context, id: String, triggerKeyword: String, actionSummary: String): Boolean {
    val t = triggerKeyword.trim(); val a = actionSummary.trim(); if (t.isEmpty() || a.isEmpty()) return false
    val updated = getRules(context).map { if (it.id == id) it.copy(name = "\$t -> \$a", triggerKeyword = t, actionSummary = a) else it }
    saveRules(context, updated); return true
  }
}
