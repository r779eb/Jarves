package com.jarvis.app

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Telefondagi hozirgi bildirishnomalarni o'qib berish uchun.
 * Hech narsa saqlanmaydi: faqat "o'qi" deyilganda ekrandagi ro'yxat olinadi.
 */
class JarvisNotificationService : NotificationListenerService() {

    companion object {
        @Volatile
        var instance: JarvisNotificationService? = null

        private const val MAX_READ = 4
        private const val MAX_PART = 110

        private val skipPackages = setOf("android", "com.android.systemui")

        fun readCurrent(context: Context): String {
            val svc = instance
            if (svc == null) {
                try {
                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                } catch (_: Throwable) {
                }
                return "Bildirishnomalarni o'qish uchun ruxsat kerak. Sozlamani ochdim, Assistant01 ni yoqing"
            }
            return svc.describeActive()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun describeActive(): String {
        val all = try {
            activeNotifications
        } catch (_: Throwable) {
            null
        } ?: return "Bildirishnomalarni olib bo'lmadi"

        val items = all
            .filter { it.packageName != packageName && it.packageName !in skipPackages }
            .filter { !it.isOngoing }
            .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
            .sortedByDescending { it.postTime }
            .mapNotNull { describe(it) }

        if (items.isEmpty()) return "Yangi bildirishnoma yo'q"

        val sb = StringBuilder()
        sb.append(items.size).append(" ta bildirishnoma. ")
        items.take(MAX_READ).forEachIndexed { i, s ->
            sb.append(i + 1).append(": ").append(s).append(". ")
        }
        if (items.size > MAX_READ) {
            sb.append("Yana ").append(items.size - MAX_READ).append(" ta bor")
        }
        return sb.toString().trim()
    }

    private fun describe(sbn: StatusBarNotification): String? {
        val extras = sbn.notification?.extras ?: return null
        val title = clean(extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        var text = clean(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        if (text.isEmpty()) {
            text = clean(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
        }
        if (title.isEmpty() && text.isEmpty()) return null

        val app = try {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Throwable) {
            sbn.packageName
        }

        val body = listOf(title, text).filter { it.isNotEmpty() }.joinToString(": ")
        return "$app, $body"
    }

    // Havola va emoji ovozda o'qilganda xalaqit beradi, shuning uchun olib tashlaymiz
    private fun clean(s: String?): String {
        if (s == null) return ""
        var t = s.replace(Regex("https?://\\S+"), "havola")
            .replace(Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (t.length > MAX_PART) {
            t = t.substring(0, MAX_PART).trimEnd() + "..."
        }
        return t
    }
}
