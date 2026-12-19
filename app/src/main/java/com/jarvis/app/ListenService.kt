package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class ListenService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_STOP_SPEAK = "com.jarvis.app.STOP_SPEAK"
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var isServiceRunning = false

    @Volatile
    private var isRecognizingSpeech = false

    private var foregroundStarted = false
    private var conversationUntil = 0L
    private var lastProcessedText = ""
    private var lastProcessedTime = 0L

    // Tinglash sessiyasi holati (shovqinda mikrofon yopilmay qolmasligi uchun)
    private var sessionId = 0
    private var sessionStart = 0L
    private var speechStart = 0L
    private var lastPartial = ""
    private var lastPartialChange = 0L
    private var stopRequestedAt = 0L
    private var lastListenGap = 0.0

    @Volatile
    private var useRussianVoice = false

    @Volatile
    private var speaking = false

    // Jarvis gapirishi kutilayotgan oxirgi vaqt (TTS tugamay qolsa ham to'siq cheksiz turmasin)
    @Volatile
    private var speakUntil = 0L

    @Volatile
    private var lastSpeakEnd = 0L

    @Volatile
    private var currentUtterance = ""

    private var utteranceCounter = 0

    // AI javobini kutish holati: "to'xta" yoki yangi buyruq kelsa eski javob tashlab yuboriladi
    private var aiSeq = 0
    private var aiPending = false
    private var waitingRunnable: Runnable? = null
    private var lastStopAt = 0L

    private val restartRunnable = Runnable {
        if (isServiceRunning) {
            startContinuousListening()
        }
    }

    // Har 0.4 soniyada tekshiradi: matn 1.5 soniya o'zgarmasa, gap 8 soniyadan oshsa
    // yoki sessiya 15 soniyadan oshsa, tinglashni majburan tugatadi.
    private val watchdog = object : Runnable {
        override fun run() {
            if (!isServiceRunning || !isRecognizingSpeech) return
            val now = SystemClock.elapsedRealtime()
            if (stopRequestedAt != 0L) {
                if (now - stopRequestedAt > 2500L) {
                    finishWithPartial()
                    return
                }
            } else {
                val stable = lastPartial.isNotEmpty() && now - lastPartialChange > 1500L
                val speechTooLong = speechStart != 0L && now - speechStart > 8000L
                val sessionTooLong = now - sessionStart > 15000L
                if (stable || speechTooLong || sessionTooLong) {
                    stopRequestedAt = now
                    if (speechTooLong || sessionTooLong) {
                        updateNotification("Shovqin ko'p, tinglash tugatildi")
                    }
                    try {
                        recognizer?.stopListening()
                    } catch (_: Throwable) {
                    }
                }
            }
            handler.postDelayed(this, 400L)
        }
    }

    private fun finishWithPartial() {
        val text = lastPartial
        recycleRecognizerAndRestart(300L)
        if (text.isNotEmpty()) {
            handleText(text)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground("Jarvis ishga tushmoqda...")
        isServiceRunning = true
        tts = TextToSpeech(this, this)
        scheduleNextListen(300L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground("Jarvis tinglamoqda")
        isServiceRunning = true
        if (intent?.action == ACTION_STOP_SPEAK) {
            // Bildirishnomadagi "To'xtat" tugmasi
            stopSpeaking()
        }
        if (!isRecognizingSpeech) {
            scheduleNextListen(200L)
        }
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            chooseVoice()
        }
        if (isServiceRunning && !isRecognizingSpeech) {
            scheduleNextListen(250L)
        }
    }

    private fun chooseVoice() {
        val engine = tts ?: return
        try {
            val uz = engine.isLanguageAvailable(Locale("uz"))
            if (uz >= TextToSpeech.LANG_AVAILABLE) {
                engine.setLanguage(Locale("uz"))
                useRussianVoice = false
            } else {
                val ru = engine.isLanguageAvailable(Locale("ru"))
                if (ru >= TextToSpeech.LANG_AVAILABLE) {
                    engine.setLanguage(Locale("ru"))
                    useRussianVoice = true
                }
            }
            engine.setSpeechRate(0.9f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (utteranceId != currentUtterance) return
                    speaking = true
                }

                override fun onDone(utteranceId: String?) {
                    // Eski gap tugashi yangisini to'xtatib qo'ymasin
                    if (utteranceId != currentUtterance) return
                    speaking = false
                    lastSpeakEnd = System.currentTimeMillis()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId != currentUtterance) return
                    speaking = false
                    lastSpeakEnd = System.currentTimeMillis()
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    if (utteranceId != currentUtterance) return
                    speaking = false
                    lastSpeakEnd = System.currentTimeMillis()
                }
            })
        } catch (_: Throwable) {
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val channelId = "jarvis_channel"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Jarvis", NotificationManager.IMPORTANCE_LOW)
            )
        }
        // Ovoz bilan to'xtatib bo'lmasa, shu tugma Jarvisni darrov jim qiladi
        val stopIntent = Intent(this, ListenService::class.java).setAction(ACTION_STOP_SPEAK)
        val stopPending = PendingIntent.getService(
            this, 2, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_pause),
            "To'xtat",
            stopPending
        ).build()
        return Notification.Builder(this, channelId)
            .setContentTitle("Jarvis")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .addAction(stopAction)
            .build()
    }

    private fun startAsForeground(initialText: String) {
        val notification = buildNotification(initialText)
        if (!foregroundStarted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(1, notification)
            }
            foregroundStarted = true
        } else {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(1, notification)
        }
    }

    private fun updateNotification(statusText: String) {
        if (!isServiceRunning) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(1, buildNotification(statusText))
    }

    private fun scheduleNextListen(delayMs: Long) {
        handler.removeCallbacks(restartRunnable)
        if (isServiceRunning) {
            handler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun startContinuousListening() {
        if (!isServiceRunning) return
        if (isRecognizingSpeech) {
            scheduleNextListen(1200L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Nutq tanigich topilmadi, qayta urinib ko'rilmoqda...")
            scheduleNextListen(2000L)
            return
        }

        isRecognizingSpeech = true
        updateNotification("Jarvis tinglamoqda")

        val sid = ++sessionId
        sessionStart = SystemClock.elapsedRealtime()
        speechStart = 0L
        lastPartial = ""
        lastPartialChange = sessionStart
        stopRequestedAt = 0L
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, 400L)

        try {
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Throwable) {
            }
            recognizer = null

            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    updateNotification("Jarvis tinglamoqda")
                }

                override fun onBeginningOfSpeech() {
                    if (sid != sessionId) return
                    speechStart = SystemClock.elapsedRealtime()
                    updateNotification("Ovoz eshitilyapti...")
                }

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sid != sessionId) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        if (partial != lastPartial) {
                            lastPartial = partial
                            lastPartialChange = SystemClock.elapsedRealtime()
                        }
                        // Jarvis gapirayotganda "to'xta" so'zi yarim eshitilsa ham darrov to'xtaymiz
                        val speakingNow = speaking && System.currentTimeMillis() < speakUntil
                        val lowerPartial = UzTranslit.normalizeApostrophes(partial).lowercase(Locale.ROOT)
                        if ((speakingNow || aiPending) && isStopPhrase(lowerPartial)) {
                            stopSpeaking()
                            return
                        }
                        updateNotification(partial)
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (sid != sessionId) return
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = list?.firstOrNull()?.lowercase(Locale.ROOT)?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        updateNotification(text)
                        // Boshqa eshitilgan variantlar AI'ga yordam beradi (to'g'ri variant ko'pincha 2-3-chi bo'ladi)
                        lastAlternatives = list.orEmpty().drop(1).map { stripWake(it.lowercase(Locale.ROOT).trim()) }
                        handleText(text)
                        lastAlternatives = emptyList()
                    }
                    recycleRecognizerAndRestart(500L)
                }

                override fun onError(error: Int) {
                    if (sid != sessionId) return
                    val saved = lastPartial
                    val stopped = stopRequestedAt != 0L
                    recycleRecognizerAndRestart(700L)
                    if (stopped && saved.isNotEmpty()) {
                        handleText(saved)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            }

            recognizer = sr
            sr.startListening(intent)
        } catch (_: Throwable) {
            recycleRecognizerAndRestart(1000L)
        }
    }

    private fun recycleRecognizerAndRestart(delayMs: Long) {
        isRecognizingSpeech = false
        handler.removeCallbacks(watchdog)
        sessionId++
        try {
            recognizer?.cancel()
        } catch (_: Throwable) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        scheduleNextListen(delayMs)
    }

    private val wakeRegex = Regex(
        "(jarvis|jarviz|djarvis|djarviz|yarvis|charvis|жарвис|жарвиз|джарвис|джарвиз|ярвис|харвис)"
    )

    private fun handleText(rawText: String) {
        val text = UzTranslit.normalizeApostrophes(rawText).lowercase(Locale.ROOT).trim()
        if (text.isEmpty()) return

        val now = System.currentTimeMillis()
        lastListenGap = if (speechStart != 0L) {
            (SystemClock.elapsedRealtime() - speechStart) / 1000.0
        } else {
            0.0
        }

        val speakingNow = speaking && now < speakUntil

        // "To'xta" har doim ishlaydi: Jarvis gapirayotgan yoki AI javobini kutayotgan bo'lsa ham
        if (isStopPhrase(text)) {
            if (speakingNow || aiPending) {
                stopSpeaking()
                return
            }
            // Allaqachon to'xtatilgan: o'sha gapning oxirgi natijasi qayta buyruq bo'lib qolmasin
            if (now - lastStopAt < 3000L) return
            // Bo'sh turganda faqat "to'xta/to'xtat" (video pauza) o'tadi, "bas", "jim" kabilar hech narsa qilmaydi
            if (!mediaStopRegex.containsMatchIn(text)) return
        }

        // Jarvisning o'z ovozini buyruq deb qabul qilmaslik uchun
        if (speakingNow || now - lastSpeakEnd < 1200L) return

        if (text == lastProcessedText && now - lastProcessedTime < 1800L) {
            return
        }
        lastProcessedText = text
        lastProcessedTime = now

        val match = wakeRegex.find(text)
        if (match != null) {
            val rest = text.substring(match.range.last + 1)
                .trim()
                .trimStart(',', '.', '!', '?', ':', ' ')
                .trim()
            conversationUntil = now + 20000L
            if (rest.isNotEmpty()) {
                runCommandAsync(rest)
            } else {
                speak("Eshitaman")
            }
        } else if (now < conversationUntil && isKnownCommand(text)) {
            // "Jarvis" deganidan keyin 20 soniya ichida tanish buyruqlar so'zsiz ham ishlaydi
            conversationUntil = now + 20000L
            runCommandAsync(text)
        }
    }

    @Volatile private var lastAlternatives: List<String> = emptyList()

    private fun stripWake(s: String): String {
        val m = wakeRegex.find(s) ?: return s
        return s.substring(m.range.last + 1).trim().trimStart(',', '.', '!', '?', ':', ' ').trim()
    }

    // To'xtatish so'zlari: Jarvis gapirayotganda shulardan boshqa narsa bo'lmasa, darrov jim bo'ladi
    private val stopWords = setOf(
        "to'xta", "toxta", "to'xtang", "toxtang", "to'xtating", "toxtating", "to'xtat", "toxtat",
        "bas", "jim", "yetarli", "yetar", "yetadi", "bo'ldi", "boldi", "tamom", "stop", "stoy",
        "тўхта", "тухта", "тўхтанг", "тўхтат", "бас", "жим", "етарли", "етар", "бўлди", "тамом", "стоп"
    )

    private val mediaStopRegex = Regex("(to'xta|toxta|тўхта|тухта)")

    private val nonWordRegex = Regex("[^\\p{L}']+")

    private fun isStopPhrase(lower: String): Boolean {
        val words = lower.split(nonWordRegex)
            .filter { it.isNotEmpty() && !wakeRegex.matches(it) }
        return words.isNotEmpty() && words.size <= 3 && words.all { it in stopWords }
    }

    private val knownWords = listOf(
        "och", "kir", "yop", "qidir", "qo'ng'iroq", "qongiroq", "telefon qil", "zvonok",
        "xabar", "sms", "budilnik", "taymer", "eslat", "zaryad", "quvvat", "batareya",
        "sana", "bugun", "soat", "vaqt", "to'xtat", "toxtat", "to'xta", "toxta", "pauza", "davom ettir",
        "qo'y", "qoy", "ovoz", "sekinroq", "orqaga", "bosh ekran", "uyga", "pastga",
        "tepaga", "keyingi video", "o'tkaz", "chiroq", "fonar", "wifi", "wi-fi", "bluetooth",
        "yoq", "o'chir", "ochir", "sozlama", "nastroyka",
        "bildirish", "xabarnoma", "o'qi", "oqi",
        "eslab qol", "xotira", "vazifa", "rejalarim", "bugungi reja", "favqulodda",
        "xarajat", "daromad", "moliya", "ekranni", "ekranda", "nima muhim", "tizim holati", "tasdiq",
        "izla", "topib ber", "yutub", "youtube", "gugl", "google", "xarita"
    )

    private fun isKnownCommand(lower: String): Boolean {
        // "Nimani qidiray?" deb so'ralgan bo'lsa, keyingi har qanday gap javob hisoblanadi
        if (VoiceModules.isAwaitingQuery()) return true
        // Savol bo'lsa (nima, qancha, qanday...) AI javob beradi: "Samarqandga qancha vaqt ketadi" soatni aytib yubormasin
        if (VoiceRouting.isQuestionForAi(lower)) return false
        if (knownWords.any { lower.contains(it) }) return true
        // "bekor" faqat tasdiq kutilayotgan amal bo'lganda buyruq hisoblanadi
        return lower.contains("bekor") && UniversalActionAgent.getPending(this) != null
    }

    // Bildirishnomada vaqtni ko'rsatadi: gap tugagandan javob chiqquncha qancha o'tdi
    private fun timing(aiSeconds: Double?): String {
        val listen = String.format(Locale.US, "%.1f", lastListenGap)
        if (aiSeconds == null) {
            return "[tinglash " + listen + "s] "
        }
        val ai = String.format(Locale.US, "%.1f", aiSeconds)
        return "[tinglash " + listen + "s, AI " + ai + "s] "
    }

    // Kutilayotgan AI javobini bekor qiladi (to'xta yoki yangi buyruq kelganda)
    private fun cancelPendingAi() {
        aiSeq++
        aiPending = false
        waitingRunnable?.let { handler.removeCallbacks(it) }
        waitingRunnable = null
    }

    // Gapirayotgan bo'lsa jim qiladi va kutilayotgan AI javobini tashlab yuboradi
    private fun stopSpeaking() {
        cancelPendingAi()
        lastStopAt = System.currentTimeMillis()
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
        speaking = false
        lastSpeakEnd = System.currentTimeMillis() - 700L
        updateNotification("To'xtatildi")
    }

    // Ovozda uzoq o'qimaslik uchun AI javobini qisqartiradi
    private fun shortenForSpeech(answer: String): String {
        val t = answer.replace(Regex("[*#_`>~|]"), " ").replace(Regex("\\s+"), " ").trim()
        val max = 220
        if (t.length <= max) return t
        val cut = t.substring(0, max)
        val end = maxOf(cut.lastIndexOf('.'), cut.lastIndexOf('!'), cut.lastIndexOf('?'))
        return if (end >= 60) cut.substring(0, end + 1) else cut.substringBeforeLast(' ') + "."
    }

    private fun askAiAsync(command: String, alternatives: List<String> = emptyList()) {
        cancelPendingAi()
        val seq = aiSeq
        aiPending = true
        // AI 2.5 soniyadan uzoq o'ylasa, jim qolmaslik uchun xabar beramiz
        val waiting = Runnable { if (seq == aiSeq) speak("Bir soniya") }
        waitingRunnable = waiting
        handler.postDelayed(waiting, 2500L)
        Thread {
            val started = SystemClock.elapsedRealtime()
            var answer = ""
            var failed = false
            try {
                answer = AiAssistant.ask(this, command, alternatives)
            } catch (_: Throwable) {
                failed = true
            }
            val seconds = (SystemClock.elapsedRealtime() - started) / 1000.0
            handler.post {
                // To'xtatilgan yoki yangi buyruq berilgan bo'lsa, eski javob aytilmaydi
                if (seq != aiSeq) return@post
                aiPending = false
                handler.removeCallbacks(waiting)
                waitingRunnable = null
                if (failed) {
                    speak("Internet yoki AI bilan bog'lanishda xato bo'ldi")
                } else if (answer.isNotEmpty()) {
                    // AI "AMAL ..." qatorini yuborsa, haqiqiy amalni bajaramiz
                    val spoken = VoiceModules.handleAiAnswer(this, answer) ?: shortenForSpeech(answer)
                    speak(spoken)
                    updateNotification("«" + command.take(60) + "» → " + timing(seconds) + spoken)
                }
            }
        }.start()
    }

    private fun runCommandAsync(command: String) {
        val lower = command.lowercase(Locale.ROOT).trim()
        val alternatives = lastAlternatives

        if (!isKnownCommand(lower)) {
            askAiAsync(command, alternatives)
            return
        }

        // Yangi buyruq eski AI javobini bekor qiladi
        cancelPendingAi()

        handler.post {
            try {
                val answer = CommandRunner.run(this, command)
                if (answer == CommandRunner.NEEDS_AI) {
                    askAiAsync(command, alternatives)
                } else if (answer.isNotEmpty()) {
                    speak(answer)
                    updateNotification("«" + command.take(60) + "» → " + timing(null) + answer)
                }
            } catch (_: Throwable) {
                speak("Buyruqni bajarishda xato bo'ldi")
            }
        }
    }

    private fun speak(text: String) {
        if (text.isEmpty()) return
        updateNotification(text)
        val toSay = if (useRussianVoice) UzTranslit.toCyrillic(text) else text
        val now = System.currentTimeMillis()
        val id = "jarvis" + (++utteranceCounter)
        currentUtterance = id
        // Taxminiy davomiylik: 4 soniya + har harfga 0.1 soniya (ko'pi bilan 90 soniya)
        speakUntil = now + minOf(90000L, 4000L + text.length * 100L)
        speaking = true
        val result = tts?.speak(toSay, TextToSpeech.QUEUE_FLUSH, null, id)
        if (result != TextToSpeech.SUCCESS) {
            speaking = false
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        isRecognizingSpeech = false
        foregroundStarted = false
        handler.removeCallbacksAndMessages(null)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        tts?.shutdown()
        super.onDestroy()
    }
}
