package com.jarvis.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CommandRunner {

    private val apps = mapOf(
        "gemini" to "com.google.android.apps.gemini",
        "jemini" to "com.google.android.apps.gemini",
        "chatgpt" to "com.openai.chatgpt",
        "chat gpt" to "com.openai.chatgpt",
        "instagram" to "com.instagram.android",
        "telegram" to "org.telegram.messenger",
        "youtube" to "com.google.android.youtube",
        "kalendar" to "com.google.android.calendar",
        "calendar" to "com.google.android.calendar",
        "kamera" to "com.sec.android.app.camera",
        "galereya" to "com.sec.android.gallery3d",
        "xaritalar" to "com.google.android.apps.maps",
        "chrome" to "com.android.chrome",
        "whatsapp" to "com.whatsapp",
        "sms" to "com.samsung.android.messaging",
        "xabarlar" to "com.samsung.android.messaging"
    )

    fun run(context: Context, command: String): String {
        val text = command.lowercase(Locale.ROOT).trim()

        if (text.contains("videoni to'xtat") || text.contains("videoni toxtat") ||
            text.contains("pauza") || text.contains("to'xtat") || text.contains("toxtat")
        ) {
            sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
            return ""
        }

        if (text.contains("davom ettir") || text.contains("videoni qo'y") ||
            text.contains("videoni qoy") || text.contains("qo'y") || text.contains("qoy")
        ) {
            sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY)
            return ""
        }

        if (text.contains("ovozni baland") || text.contains("ovozini ko'tar") || text.contains("ovozni kotar")) {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
            return ""
        }

        if (text.contains("ovozni pasay") || text.contains("ovozini pasay") || text.contains("sekinroq")) {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
            return ""
        }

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

        if (text.contains("xabar yoz") || text.contains("sms yoz") || text.contains("xabar yubor") || text.contains("sms yubor")) {
            return handleSms(context, text)
        }

        if (text.contains("qo'ng'iroq") || text.contains("qongiroq") || text.contains("telefon qil") || text.contains("zvonok")) {
            return handleCall(context, text)
        }

        if (text.contains("youtubeda qidir") || text.contains("youtube da qidir")) {
            val query = text.substringAfter("qidir").trim()
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "YouTube'da qidiryapman"
        }

        if (text.contains("qidir")) {
            val query = text.substringAfter("qidir").trim()
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "Qidiryapman"
        }

        val matchedApp = findAppEntry(text)
        if (matchedApp != null && (text.contains("kirib") || text.contains("ochib") || text.contains("deb") || text.contains("yoz"))) {
            val promptText = extractPromptForApp(command, matchedApp.first)
            if (promptText.isNotEmpty()) {
                return openAppAndTypePrompt(context, matchedApp.first, matchedApp.second, promptText)
            }
        }

        if (text.contains("och") || text.contains("kir")) {
            if (matchedApp != null) {
                val intent = context.packageManager.getLaunchIntentForPackage(matchedApp.second)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return matchedApp.first + " ochilyapti"
                }
                return matchedApp.first + " o'rnatilmagan"
            }
        }

        return "Buyruqni tushunmadim"
    }

    private fun findAppEntry(lowerText: String): Pair<String, String>? {
        for (entry in apps) {
            if (lowerText.contains(entry.key)) {
                return entry.key to entry.value
            }
        }
        return null
    }

    private fun extractPromptForApp(originalCommand: String, appName: String): String {
        val lower = originalCommand.lowercase(Locale.ROOT)
        val idx = lower.indexOf(appName)
        if (idx < 0) return ""

        var tail = originalCommand.substring(idx + appName.length).trim()
        val prefixes = listOf(
            "ga kirib ", "ga kir ", "ga ochib ", "ga och ",
            "ka kirib ", "ka kir ", "qa kirib ", "qa kir ",
            "kirib ", "ochib "
        )
        val tailLower = tail.lowercase(Locale.ROOT)
        for (p in prefixes) {
            if (tailLower.startsWith(p)) {
                tail = tail.substring(p.length).trim()
                break
            }
        }
        return tail.removePrefix(":").trim()
    }

    private fun openAppAndTypePrompt(
        context: Context,
        appName: String,
        pkg: String,
        prompt: String
    ): String {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return "$appName o'rnatilmagan"

        copyToClipboard(context, prompt)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)

        Handler(Looper.getMainLooper()).postDelayed({
            tryPasteIntoFocusedOrFirstEditText(prompt)
        }, 1600L)

        return "$appName ochildi, savol tayyorlandi"
    }

    private fun copyToClipboard(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("jarvis_prompt", text)
        clipboard.setPrimaryClip(clip)
    }

    private fun tryPasteIntoFocusedOrFirstEditText(text: String) {
        val root = JarvisAccessibilityService.instance?.rootInActiveWindow ?: return
        val target = findEditText(root) ?: return

        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditText(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findEditText(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun sendMediaKey(context: Context, keyCode: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val eventTime = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun handleCall(context: Context, text: String): String {
        val rawTarget = text
            .replace("qo'ng'iroq qil", "")
            .replace("qongiroq qil", "")
            .replace("qo'ng'iroq", "")
            .replace("qongiroq", "")
            .replace("telefon qil", "")
            .replace("zvonok qil", "")
            .trim()

        val name = cleanSuffix(rawTarget)
        if (name.isEmpty()) return "Kimga qo'ng'iroq qilay?"

        val phone = findPhoneNumber(context, name) ?: extractDigits(name)
        if (phone.isEmpty()) return name + " kontaktlardan topilmadi"

        val hasCallPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$phone"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return name + " ga qo'ng'iroq qilyapman"
    }

    private fun handleSms(context: Context, text: String): String {
        val keywords = listOf("xabar yoz", "sms yoz", "xabar yubor", "sms yubor")
        var keyword = ""
        for (k in keywords) {
            if (text.contains(k)) {
                keyword = k
                break
            }
        }

        val before = text.substringBefore(keyword).trim()
        val after = text.substringAfter(keyword).removePrefix(":").trim()

        val name = cleanSuffix(before)
        if (name.isEmpty()) return "Kimga xabar yozay?"

        val phone = findPhoneNumber(context, name) ?: extractDigits(name)
        if (phone.isEmpty()) return name + " kontaktlardan topilmadi"

        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone"))
        if (after.isNotEmpty()) {
            intent.putExtra("sms_body", after)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return name + " ga xabar oynasi ochildi"
    }

    private fun cleanSuffix(raw: String): String {
        var s = raw.trim()
        val suffixes = listOf("ga", "ka", "qa")
        for (suf in suffixes) {
            if (s.length > 3 && s.endsWith(suf)) {
                s = s.dropLast(suf.length)
                break
            }
        }
        return s.trim()
    }

    private fun extractDigits(input: String): String {
        val cleaned = input.filter { it.isDigit() || it == '+' }
        return if (cleaned.count { it.isDigit() } >= 5) cleaned else ""
    }

    private fun findPhoneNumber(context: Context, queryName: String): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$queryName%"),
            null
        )

        cursor?.use {
            if (it.moveToFirst()) {
                return it.getString(1)?.replace(" ", "")?.replace("-", "")
            }
        }
        return null
    }
}
