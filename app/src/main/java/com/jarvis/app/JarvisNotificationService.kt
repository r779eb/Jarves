package com.jarvis.app

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject

class JarvisNotificationService : NotificationListenerService() {

    companion object {
        private const val PREFS = "jarvis_notif_prefs"
        private const val KEY_ITEMS = "recent_notifs"

        fun getLastNotificationSummary(context: Context): String {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ITEMS, "[]") ?: "[]"
            val arr = try {
                JSONArray(raw)
            } catch (_: Throwable) {
                JSONArray()
            }
            if (arr.length() == 0) {
                return "Yangi bildirishnoma topilmadi. Sozlamalarda bildirishnoma ruxsatini tekshiring"
            }
            val last = arr.optJSONObject(arr.length() - 1) ?: return "Bildirishnoma bo'sh"
            val app = last.optString("app", "Ilova")
            val title = last.optString("title", "")
            val text = last.optString("text", "")
            return listOf(app, title, text).filter { it.isNotBlank() }.joinToString(": ")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        if (item.packageName == packageName) return

        val extras = item.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val appLabel = try {
            val info = packageManager.getApplicationInfo(item.packageName, 0)
            packageManager.getApplicationLabel(info)?.toString() ?: item.packageName
        } catch (_: Throwable) {
            item.packageName
        }

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = try {
            JSONArray(prefs.getString(KEY_ITEMS, "[]") ?: "[]")
        } catch (_: Throwable) {
            JSONArray()
        }

        val obj = JSONObject().apply {
            put("app", appLabel)
            put("title", title)
            put("text", text)
        }
        arr.put(obj)

        val trimmed = JSONArray()
        val start = if (arr.length() > 15) arr.length() - 15 else 0
        for (i in start until arr.length()) {
            trimmed.put(arr.optJSONObject(i))
        }
        prefs.edit().putString(KEY_ITEMS, trimmed.toString()).apply()
    }
}
