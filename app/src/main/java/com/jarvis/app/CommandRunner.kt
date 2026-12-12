package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CommandRunner {

    private class App(val words: List<String>, val uri: String, val title: String)

    private val apps = listOf(
        App(listOf("instagram", "insta", "instagrem"), "https://www.instagram.com/", "Instagram"),
        App(listOf("telegram", "telegrem"), "https://t.me/", "Telegram"),
        App(listOf("youtube", "yutub", "yutube"), "https://www.youtube.com/", "YouTube"),
        App(listOf("whatsapp", "vatsap", "votsap", "watsap"), "https://wa.me/", "WhatsApp"),
        App(listOf("chrome", "xrom", "brauzer", "browser"), "https://www.google.com/", "Chrome"),
        App(listOf("kalendar", "calendar", "taqvim", "kalendr"), "content://com.android.calendar/time/", "Kalendar"),
        App(listOf("xarita", "karta", "maps"), "geo:0,0", "Xarita")
    )

    private fun launch(context: Context, intent: Intent): Boolean {
        val ctx: Context = JarvisAccessibilityService.instance ?: context
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun view(context: Context, uri: String): Boolean {
        return launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
    }

    fun run(context: Context, command: String): String {
        val text = command.lowercase(Locale.ROOT)
            .replace("‘", "'").replace("’", "'").replace("`", "'").trim()
        val service = JarvisAccessibilityService.instance

        fun has(vararg words: String): Boolean = words.any { text.contains(it) }

        if (has("orqaga", "nazad", "back")) {
            service?.goBack()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }
        if (has("bosh ekran", "uyga", "domoy", "home")) {
            service?.goHome()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }
        if (has("pastga", "keyingi", "next", "dalshe", "skrol", "otkaz", "utkaz", "o'tkaz")) {
            service?.swipeUp()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }
        if (has("tepaga", "yuqoriga", "vverx")) {
            service?.swipeDown()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }

        val searchWord = listOf("qidir", "izla", "search", "poisk", "naydi").firstOrNull { text.contains(it) }
        if (searchWord != null) {
            val query = text.substringAfter(searchWord).trim()
            val yt = has("youtube", "yutub", "yutube")
            val url = if (yt) "https://www.youtube.com/results?search_query=" else "https://www.google.com/search?q="
            return if (view(context, url + Uri.encode(query))) "Qidiryapman" else "Ochib bo'lmadi"
        }

        if (has("kamera", "camera")) {
            return if (launch(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) "Kamera ochilyapti" else "Kamera ochilmadi"
        }
        if (has("galereya", "gallery")) {
            val g = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
            return if (launch(context, g)) "Galereya ochilyapti" else "Galereya ochilmadi"
        }

        for (app in apps) {
            if (app.words.any { text.contains(it) }) {
                return if (view(context, app.uri)) app.title + " ochilyapti" else app.title + " ochilmadi"
            }
        }

        if (has("soat", "vaqt", "vremya", "time")) {
            val f = SimpleDateFormat("HH:mm", Locale.getDefault())
            return "Soat " + f.format(Date())
        }
        if (has("sana", "bugun", "chislo", "date")) {
            val f = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("uz"))
            return "Bugun " + f.format(Date())
        }

        return "Buyruqni tushunmadim"
    }
}
