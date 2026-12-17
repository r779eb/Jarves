package com.jarvis.app
import android.content.Context
object UniversalAccessibility {
  private const val PREFS_NAME = "jarvis_prefs"
  private const val KEY_LARGE_TEXT = "ua_large_text_mode"
  fun isLargeTextEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_LARGE_TEXT, false)
  fun setLargeTextEnabled(context: Context, enabled: Boolean) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_LARGE_TEXT, enabled).apply() }
  fun buildSimpleHelp(): String = "Asosiy buyruqlar: vazifa qosh, bugungi rejalar, loyiha qosh, loyihalar, favqulodda, moliya hisoboti, imkoniyatlar, tasdiqlayman, bekor qil."
}
