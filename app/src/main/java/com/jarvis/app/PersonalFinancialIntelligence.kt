package com.jarvis.app
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
data class FinanceEntry(val id: String, val title: String, val amount: Long, val isIncome: Boolean, val category: String, val createdAt: Long)
object PersonalFinancialIntelligence {
  private const val PREFS_NAME = "jarvis_prefs"
  private const val KEY_ENTRIES = "finance_intelligence_entries_json"
  private const val KEY_BUDGET = "finance_monthly_budget"
  fun setMonthlyBudget(context: Context, budget: Long) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putLong(KEY_BUDGET, budget.coerceAtLeast(0L)).apply() }
  fun getMonthlyBudget(context: Context): Long = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_BUDGET, 0L)
  fun addEntry(context: Context, title: String, amount: Long, isIncome: Boolean, category: String = "umumiy"): Boolean {
    val t = title.trim(); if (t.isEmpty() || amount <= 0L) return false
    val now = System.currentTimeMillis()
    val list = (listOf(FinanceEntry("fin_$now", t, amount, isIncome, category.trim().ifEmpty { "umumiy" }, now)) + getEntries(context)).take(100)
    val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("id", it.id); put("title", it.title); put("amount", it.amount); put("isIncome", it.isIncome); put("category", it.category); put("createdAt", it.createdAt) }) } }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_ENTRIES, arr.toString()).apply(); return true
  }
  fun getEntries(context: Context): List<FinanceEntry> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ENTRIES, "[]") ?: "[]"
    return try { val arr = JSONArray(raw); (0 until arr.length()).mapNotNull { i -> val o = arr.optJSONObject(i) ?: return@mapNotNull null; FinanceEntry(o.optString("id", ""), o.optString("title", ""), o.optLong("amount", 0L), o.optBoolean("isIncome", false), o.optString("category", "umumiy"), o.optLong("createdAt", 0L)) }.sortedByDescending { it.createdAt } } catch (_: Throwable) { emptyList() }
  }
  fun buildReport(context: Context): String {
    val list = getEntries(context); val inc = list.filter { it.isIncome }.sumOf { it.amount }; val exp = list.filterNot { it.isIncome }.sumOf { it.amount }; val bal = inc - exp; val bud = getMonthlyBudget(context)
    val alert = if (bud > 0L && exp > bud) " Ogohlantirish: budjet ($bud) oshdi!" else ""
    return "Moliya: kirim $inc, xarajat $exp, qoldiq $bal.$alert"
  }
}
