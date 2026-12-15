package com.jarvis.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CommandRunner {

    private val cyr = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e",
        'ё' to "yo", 'ж' to "j", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k",
        'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "x", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'ъ' to "'", 'ы' to "i", 'ь' to "", 'э' to "e",
        'ю' to "yu", 'я' to "ya", 'ў' to "o'", 'қ' to "q", 'ғ' to "g'", 'ҳ' to "h"
    )

    private val openVerbs = setOf(
        "och", "oching", "ochib", "ber", "kir", "kiring", "kirgiz",
        "ishga", "tushir", "tushiring", "otkroy", "otkry", "zapusti", "open"
    )

    private val callFiller = setOf("qil", "qiling", "qilib", "ber", "et", "ga", "ni", "kerak")

    private val alias = listOf(
        "kamera" to "camera", "galereya" to "gallery", "kalkulyator" to "calculator",
        "taqvim" to "calendar", "kalendar" to "calendar", "xarita" to "maps",
        "fayllar" to "my files", "yutub" to "youtube", "instagrem" to "instagram",
        "telegrem" to "telegram", "vatsap" to "whatsapp", "votsap" to "whatsapp",
        "xrom" to "chrome", "brauzer" to "chrome", "soat" to "clock",
        "musiqa" to "music", "xabarlar" to "messages"
    )

    class AppInfo(val title: String, val key: String, val pkg: String)

    private fun latin(s: String): String {
        val sb = StringBuilder()
        for (c in s.lowercase(Locale.ROOT)) sb.append(cyr[c] ?: c.toString())
        return sb.toString()
    }

    fun norm(s: String): String = latin(s).filter { it.isLetterOrDigit() }

    private fun granted(context: Context, perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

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

    fun installedApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val out = ArrayList<AppInfo>()
        for (ri in pm.queryIntentActivities(main, 0)) {
            val title = ri.loadLabel(pm).toString()
            out.add(AppInfo(title, norm(title), ri.activityInfo.packageName))
        }
        return out
    }

    private fun openApp(context: Context, spoken: String): String? {
        val words = spoken.split(" ").filter { it.isNotBlank() && it !in openVerbs }
        val key = norm(words.joinToString(""))
        if (key.length < 3) return null
        val wanted = alias.firstOrNull { key.contains(norm(it.first)) }?.let { norm(it.second) }
        var best: AppInfo? = null
        for (a in installedApps(context)) {
            if (a.key.length < 3) continue
            val hit = key.contains(a.key) ||
                (wanted != null && a.key.contains(wanted)) ||
                (key.length >= 4 && a.key.contains(key))
            if (hit && (best == null || a.key.length > best.key.length)) best = a
        }
        val app = best ?: return null
        val intent = context.packageManager.getLaunchIntentForPackage(app.pkg) ?: return null
        return if (launch(context, intent)) app.title + " ochilyapti" else app.title + " ochilmadi"
    }

    private fun findContact(context: Context, name: String): String? {
        if (!granted(context, Manifest.permission.READ_CONTACTS)) return null
        val q = norm(name)
        if (q.length < 2) return null
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        ) ?: return null
        var found: String? = null
        cursor.use {
            while (it.moveToNext()) {
                val n = norm(it.getString(0) ?: "")
                if (n.length >= 2 && (n.contains(q) || q.contains(n))) {
                    found = it.getString(1)
                    break
                }
            }
        }
        return found
    }

    private fun call(context: Context, rest: String): String {
        val digits = rest.filter { it.isDigit() || it == '+' }
        var number: String? = if (digits.length >= 5) digits else null
        if (number == null) {
            number = findContact(context, rest)
            if (number == null) {
                return if (granted(context, Manifest.permission.READ_CONTACTS))
                    "Kontaktni topolmadim" else "Kontaktlarga ruxsat berilmagan"
            }
        }
        val canCall = granted(context, Manifest.permission.CALL_PHONE)
        val action = if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val ok = launch(context, Intent(action, Uri.parse("tel:" + Uri.encode(number))))
        return if (!ok) "Qo'ng'iroq qilib bo'lmadi"
        else if (canCall) "Qo'ng'iroq qilyapman" else "Terish oynasi ochildi"
    }

    fun run(context: Context, command: String): String {
        val text = command.lowercase(Locale.ROOT)
            .replace("‘", "'").replace("’", "'").replace("`", "'").trim()
        val service = JarvisAccessibilityService.instance

        fun has(vararg words: String): Boolean = words.any { text.contains(it) }

        val callWord = listOf("qo'ng'iroq", "qo'ngiroq", "qongiroq", "telefon qil", "zvonit", "pozvoni", "call")
            .firstOrNull { text.contains(it) }
        if (callWord != null) {
            val rest = text.substringAfter(callWord)
                .split(" ").filter { it.isNotBlank() && it !in callFiller }
                .joinToString(" ")
            return call(context, rest)
        }

        if (has("yop", "zakroy", "zakry", "close")) {
            return Closer.close(context, text)
        }
        if (has("orqaga", "nazad", "back")) {
            service?.goBack()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }
        if (has("bosh ekran", "uyga", "domoy", "home")) {
            service?.goHome()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }
        if (has("pastga", "keyingi", "next", "dalshe", "skrol", "otkaz", "utkaz", "o'tkaz", "o'tka", "utka", "otka", "svayp", "keyingisi")) {
            service?.swipeUp()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }
        if (has("tepaga", "yuqoriga", "vverx")) {
            service?.swipeDown()
            return if (service == null) "Maxsus imkoniyatlar yoqilmagan" else ""
        }

        if (has("wifi", "vayfay", "vay fay")) {
            return if (launch(context, Intent(Settings.ACTION_WIFI_SETTINGS))) "Wi-Fi sozlamalari" else "Ochilmadi"
        }
        if (has("bluetooth", "blyutuz")) {
            return if (launch(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) "Bluetooth sozlamalari" else "Ochilmadi"
        }
        if (has("sozlama", "nastroyki", "settings")) {
            return if (launch(context, Intent(Settings.ACTION_SETTINGS))) "Sozlamalar ochilyapti" else "Ochilmadi"
        }

        val searchWord = listOf("qidir", "izla", "search", "poisk", "naydi").firstOrNull { text.contains(it) }
        if (searchWord != null) {
            val query = text.substringAfter(searchWord).trim()
            val yt = has("youtube", "yutub", "yutube")
            val url = if (yt) "https://www.youtube.com/results?search_query=" else "https://www.google.com/search?q="
            return if (view(context, url + Uri.encode(query))) "Qidiryapman" else "Ochib bo'lmadi"
        }

        val hasVerb = text.split(" ").any { it in openVerbs }
        if (hasVerb) {
            val r = openApp(context, text)
            return r ?: "Bunday ilovani topolmadim"
        }

        if (has("soat", "vaqt", "vremya", "time")) {
            val f = SimpleDateFormat("HH:mm", Locale.getDefault())
            return "Soat " + f.format(Date())
        }
        if (has("sana", "bugun", "chislo", "date")) {
            val f = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("uz"))
            return "Bugun " + f.format(Date())
        }

        if (text.length <= 30) {
            val r = openApp(context, text)
            if (r != null) return r
        }

        return "Buyruqni tushunmadim"
    }
}
