package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CommandRunner {

    private val apps = mapOf(
        "instagram" to "com.instagram.android",
        "telegram" to "org.telegram.messenger",
        "youtube" to "com.google.android.youtube",
        "kalendar" to "com.google.android.calendar",
        "calendar" to "com.google.android.calendar",
        "kamera" to "com.sec.android.app.camera",
        "galereya" to "com.sec.android.gallery3d",
        "xaritalar" to "com.google.android.apps.maps",
        "chrome" to "com.android.chrome",
        "whatsapp" to "com.whatsapp"
    )

    fun run(context: Context, command: String): String {
        val text = command.lowercase(Locale.ROOT).trim()

        if (text.contains("sana") || text.contains("bugun nechanchi")) {
            val format = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("uz"))
            return "Bugun " + format.format(Date())
        }

        if (text.contains("soat nech") || text.contains("vaqt")) {
            val format = SimpleDateFormat("HH:mm", Locale.getDefault())
            return "Soat " + format.format(Date())
        }

        if (text.contains("orqaga")) {
            JarvisAccessibilityService.instance?.goBack()
            return ""
        }

        if (text.contains("bosh ekran") || text.contains("uyga")) {
            JarvisAccessibilityService.instance?.goHome()
            return ""
        }

        if (text.contains("pastga") || text.contains("keyingi video") || text.contains("o'tkaz")) {
            JarvisAccessibilityService.instance?.swipeUp()
            return ""
        }

        if (text.contains("tepaga")) {
            JarvisAccessibilityService.instance?.swipeDown()
            return ""
        }

        if (text.contains("youtubeda qidir")) {
            val query = text.substringAfter("qidir").trim()
            val intent = Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "YouTube'da qidiryapman"
        }

        if (text.contains("qidir")) {
            val query = text.substringAfter("qidir").trim()
            val intent = Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "Qidiryapman"
        }

        if (text.contains("och") || text.contains("kir")) {
            for ((name, pkg) in apps) {
                if (text.contains(name)) {
                    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        return "$name ochilyapti"
                    }
                    return "$name o'rnatilmagan"
                }
            }
        }

        return "Buyruqni tushunmadim"
    }
}
