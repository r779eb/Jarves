package com.jarvis.app

import android.Manifest
import android.app.ActivityOptions
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CommandRunner {

    const val NEEDS_AI = "__NEEDS_AI__"
    private const val NEED_ACCESSIBILITY = "Accessibility yoqilmagan. Sozlamalardan Assistant01 ni yoqing"

    private val apps = mapOf(
        "gemini" to "com.google.android.apps.bard",
        "jemini" to "com.google.android.apps.bard",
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
        val text = UzTranslit.normalizeApostrophes(command).lowercase(Locale.ROOT).trim()

        // Bildirishnomalarni o'qib berish (o'rgatmasdan, to'g'ridan-to'g'ri o'qiydi)
        val mentionsNotification = text.contains("bildirish") || text.contains("bildirgi") ||
            text.contains("xabarnoma") || text.contains("уведомл") || text.contains("билдириш") ||
            text.contains("uvedomlen")
        val mentionsRead = Regex("(?:^|\\s)(?:o'qi|oqi|o'qib|oqib|ayt|eshit|ko'rsat)").containsMatchIn(text)
        val mentionsMessages = text.contains("xabar") && !text.contains("yoz") && !text.contains("yubor")
        val wantsToClear = text.contains("o'chir") || text.contains("ochir") ||
            text.contains("tozala") || text.contains("yop")
        if ((mentionsNotification && !wantsToClear) || (mentionsMessages && mentionsRead)) {
            return JarvisNotificationService.readCurrent(context)
        }

        // Xotira, vazifalar, favqulodda, moliya, ekranni o'qish va tasdiq (VoiceModules)
        VoiceModules.handle(context, text)?.let { return it }

        if (text.contains("videoni to'xtat") || text.contains("videoni toxtat") ||
            text.contains("pauza") || text == "to'xtat" || text == "toxtat" ||
            text == "to'xta" || text == "toxta"
        ) {
            sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
            return ""
        }

        if (text.contains("davom ettir") || text.contains("videoni qo'y") ||
            text.contains("videoni qoy") || text == "qo'y" || text == "qoy"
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

        if (text.contains("zaryad") || text.contains("quvvat") || text.contains("batareya necha")) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            return if (level in 1..100) "Quvvat $level foiz" else "Quvvat darajasini aniqlab bo'lmadi"
        }

        if (text.contains("budilnik")) {
            return handleAlarm(context, text)
        }

        if (text.contains("taymer") || text.contains("eslat")) {
            return handleTimer(context, text)
        }

        val settingResult = handleSetting(context, text)
        if (settingResult != null) {
            return settingResult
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
            val svc = JarvisAccessibilityService.instance ?: return NEED_ACCESSIBILITY
            svc.goBack()
            return ""
        }

        if (text.contains("bosh ekran") || text.contains("uyga")) {
            val svc = JarvisAccessibilityService.instance ?: return NEED_ACCESSIBILITY
            svc.goHome()
            return ""
        }

        if (text.contains("pastga") || text.contains("keyingi video") || text.contains("o'tkaz")) {
            val svc = JarvisAccessibilityService.instance ?: return NEED_ACCESSIBILITY
            svc.swipeUp()
            return ""
        }

        if (text.contains("tepaga")) {
            val svc = JarvisAccessibilityService.instance ?: return NEED_ACCESSIBILITY
            svc.swipeDown()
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

        if (text.contains("yop")) {
            if (JarvisAccessibilityService.instance == null) return NEED_ACCESSIBILITY
            val target = text
                .replace("ilovani yop", "")
                .replace("yopib tashla", "")
                .replace("yop", "")
                .replace("ni", "")
                .trim()
            return Closer.closeApp(context, target)
        }

        if (text.contains("och") || text.contains("kir")) {
            if (matchedApp != null) {
                val candidates = when (matchedApp.first) {
                    "xabarlar", "sms" -> listOf("com.samsung.android.messaging", "com.google.android.apps.messaging")
                    "telegram" -> listOf("org.telegram.messenger", "org.thunderdog.challegram")
                    else -> listOf(matchedApp.second)
                }

                for (pkg in candidates) {
                    if (launchPackageReliably(context, pkg)) {
                        return matchedApp.first + " ochilyapti"
                    }
                }

                if (matchedApp.first == "xabarlar" || matchedApp.first == "sms") {
                    val msgIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_APP_MESSAGING)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (msgIntent.resolveActivity(context.packageManager) != null) {
                        return try {
                            context.startActivity(msgIntent)
                            matchedApp.first + " ochilyapti"
                        } catch (_: Throwable) {
                            "Xabarlarni ochishda xato bo'ldi"
                        }
                    }
                }

                return matchedApp.first + " o'rnatilmagan"
            }

            val installed = Closer.findInstalledApp(context, text)
            if (installed != null && launchPackageReliably(context, installed.second)) {
                return installed.first + " ochilyapti"
            }
        }

        return NEEDS_AI
    }

    fun startIntentSafely(context: Context, intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val opts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                ActivityOptions.makeBasic().toBundle()
            } else {
                null
            }
            context.startActivity(intent, opts)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun launchPackageReliably(context: Context, pkg: String): Boolean {
        try {
            val direct = context.packageManager.getLaunchIntentForPackage(pkg)
            if (direct != null) {
                direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (startIntentSafely(context, direct)) {
                    return true
                }
            }
        } catch (_: Throwable) {
        }

        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setPackage(pkg)
            }
            val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(mainIntent, 0)
            }
            val info = resolveList.firstOrNull()
            if (info != null) {
                val comp = android.content.ComponentName(info.activityInfo.packageName, info.activityInfo.name)
                val compIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = comp
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                if (startIntentSafely(context, compIntent)) {
                    return true
                }
            }
        } catch (_: Throwable) {
        }

        return false
    }

    private fun handleAlarm(context: Context, text: String): String {
        val nums = Regex("\\d+").findAll(text).map { it.value.toInt() }.toList()
        if (nums.isEmpty()) {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return "Budilniklar ochildi"
        }
        val hour = nums[0].coerceIn(0, 23)
        val minute = if (nums.size > 1) nums[1].coerceIn(0, 59) else 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis budilnik")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            String.format(Locale.getDefault(), "%02d:%02d ga budilnik qo'yildi", hour, minute)
        } catch (_: Throwable) {
            "Budilnik qo'yib bo'lmadi"
        }
    }

    private fun handleTimer(context: Context, text: String): String {
        val num = Regex("\\d+").find(text)?.value?.toIntOrNull()
            ?: return "Necha daqiqaga taymer qo'yay?"
        val seconds = if (text.contains("soniya") || text.contains("sekund")) {
            num
        } else if (text.contains("soat")) {
            num * 3600
        } else {
            num * 60
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis taymer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "Taymer ishga tushirildi"
        } catch (_: Throwable) {
            "Taymerni ishga tushirib bo'lmadi"
        }
    }

    private fun handleSetting(context: Context, text: String): String? {
        val hasOff = text.contains("o'chir") || text.contains("ochir") || text.contains("o'chib") || text.contains("ochib")
        val hasOn = text.contains("yoq") || text.contains("yoqing") || text.contains("yoqib")

        if (!hasOff && !hasOn && !text.contains("sozlama") && !text.contains("nastroyka")) {
            return null
        }

        val enable = hasOn && !hasOff

        if (text.contains("chiroq") || text.contains("fonar") || text.contains("fleshka")) {
            return toggleFlashlight(context, enable)
        }

        if (text.contains("wi-fi") || text.contains("wifi") || text.contains("vayfay") || text.contains("vay fay")) {
            return toggleWifi(context, enable)
        }

        if (text.contains("bluetooth") || text.contains("blyutuz") || text.contains("blutus")) {
            return toggleBluetooth(context, enable)
        }

        if (text.contains("ovozi o'chir") || text.contains("ovozi ochir") || text.contains("ovozsiz") || text.contains("jim")) {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.ringerMode = if (enable) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_SILENT
            return if (enable) "Ovoz yoqildi" else "Ovoz o'chirildi"
        }

        if (text.contains("mobil internet") || text.contains("mobilniy") || text.contains("internet")) {
            openSettingScreen(context, Settings.ACTION_WIRELESS_SETTINGS)
            return "Internet sozlamalari ochildi"
        }

        if (text.contains("aviarejim") || text.contains("samolyot") || text.contains("parvoz")) {
            openSettingScreen(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            return "Aviarejim sozlamalari ochildi"
        }

        if (text.contains("lokatsiya") || text.contains("joylashuv") || text.contains("gps")) {
            openSettingScreen(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            return "Joylashuv sozlamalari ochildi"
        }

        if (text.contains("hotspot") || text.contains("tarqat") || text.contains("modem")) {
            openSettingScreen(context, android.provider.Settings.ACTION_WIRELESS_SETTINGS)
            return "Internet tarqatish sozlamalari ochildi"
        }

        if (text.contains("yorqinlik") || text.contains("ekran") || text.contains("qorong'i") || text.contains("qorong'u") || text.contains("burilish")) {
            openSettingScreen(context, Settings.ACTION_DISPLAY_SETTINGS)
            return "Ekran sozlamalari ochildi"
        }

        if (text.contains("batareya") || text.contains("quvvat") || text.contains("energiya")) {
            openSettingScreen(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
            return "Batareya sozlamalari ochildi"
        }

        if (text.contains("nfc")) {
            openSettingScreen(context, Settings.ACTION_NFC_SETTINGS)
            return "NFC sozlamalari ochildi"
        }

        if (text.contains("sozlama") || text.contains("nastroyka")) {
            openSettingScreen(context, Settings.ACTION_SETTINGS)
            return "Sozlamalar ochildi"
        }

        return null
    }

    private fun toggleFlashlight(context: Context, enable: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull()
                ?: return "Chiroq topilmadi"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                cameraManager.setTorchMode(cameraId, enable)
                if (enable) "Chiroq yoqildi" else "Chiroq o'chirildi"
            } else {
                "Bu qurilmada chiroqni boshqarib bo'lmaydi"
            }
        } catch (_: Throwable) {
            "Chiroqni o'zgartirib bo'lmadi"
        }
    }

    private fun toggleWifi(context: Context, enable: Boolean): String {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                openSettingScreen(context, Settings.Panel.ACTION_WIFI)
                "Wi-Fi paneli ochildi"
            } else {
                @Suppress("DEPRECATION")
                wifiManager.isWifiEnabled = enable
                if (enable) "Wi-Fi yoqildi" else "Wi-Fi o'chirildi"
            }
        } catch (_: Throwable) {
            openSettingScreen(context, Settings.ACTION_WIFI_SETTINGS)
            "Wi-Fi sozlamalari ochildi"
        }
    }

    private fun toggleBluetooth(context: Context, enable: Boolean): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                openSettingScreen(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                return "Bluetooth sozlamalari ochildi"
            }

            val adapter: BluetoothAdapter? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                mgr.adapter
            } else {
                @Suppress("DEPRECATION")
                BluetoothAdapter.getDefaultAdapter()
            }

            if (adapter == null) {
                return "Bluetooth topilmadi"
            }

            if (enable) {
                if (!adapter.isEnabled) {
                    @Suppress("DEPRECATION")
                    adapter.enable()
                }
                "Bluetooth yoqildi"
            } else {
                if (adapter.isEnabled) {
                    @Suppress("DEPRECATION")
                    adapter.disable()
                }
                "Bluetooth o'chirildi"
            }
        } catch (_: Throwable) {
            openSettingScreen(context, Settings.ACTION_BLUETOOTH_SETTINGS)
            "Bluetooth sozlamalari ochildi"
        }
    }

    private fun openSettingScreen(context: Context, action: String) {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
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
