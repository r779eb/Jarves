package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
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

    @Volatile
    private var speakStart = 0L

    @Volatile
    private var lastSpeakEnd = 0L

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
                    speaking = true
                    speakStart = System.currentTimeMillis()
                }

                override fun onDone(utteranceId: String?) {
                    speaking = false
                    lastSpeakEnd = System.currentTimeMillis()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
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
        return Notification.Builder(this, channelId)
            .setContentTitle("Jarvis")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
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
                        updateNotification(partial)
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (sid != sessionId) return
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = list?.firstOrNull()?.lowercase(Locale.ROOT)?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        updateNotification(text)
                        handleText(text)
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

        // Jarvisning o'z ovozini buyruq deb qabul qilmaslik uchun
        val busy = speaking && now - speakStart < 20000L
        if (busy || now - lastSpeakEnd < 1200L) return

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

    private val knownWords = listOf(
        "och", "kir", "yop", "qidir", "qo'ng'iroq", "qongiroq", "telefon qil", "zvonok",
        "xabar", "sms", "budilnik", "taymer", "eslat", "zaryad", "quvvat", "batareya",
        "sana", "bugun", "soat", "vaqt", "to'xtat", "toxtat", "pauza", "davom ettir",
        "qo'y", "qoy", "ovoz", "sekinroq", "orqaga", "bosh ekran", "uyga", "pastga",
        "tepaga", "keyingi video", "o'tkaz", "chiroq", "fonar", "wifi", "wi-fi", "bluetooth",
        "yoq", "o'chir", "ochir", "sozlama", "nastroyka"
    )

    private fun isKnownCommand(lower: String): Boolean {
        return knownWords.any { lower.contains(it) }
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

    private fun askAiAsync(command: String) {
        // AI 2.5 soniyadan uzoq o'ylasa, jim qolmaslik uchun xabar beramiz
        val waiting = Runnable { speak("Bir soniya") }
        handler.postDelayed(waiting, 2500L)
        Thread {
            val started = SystemClock.elapsedRealtime()
            try {
                val answer = AiAssistant.ask(this, command)
                val seconds = (SystemClock.elapsedRealtime() - started) / 1000.0
                handler.post {
                    handler.removeCallbacks(waiting)
                    if (answer.isNotEmpty()) {
                        speak(answer)
                        updateNotification(timing(seconds) + answer)
                    }
                }
            } catch (_: Throwable) {
                handler.post {
                    handler.removeCallbacks(waiting)
                    speak("Internet yoki AI bilan bog'lanishda xato bo'ldi")
                }
            }
        }.start()
    }

    private fun runCommandAsync(command: String) {
        val lower = command.lowercase(Locale.ROOT).trim()

        if (!isKnownCommand(lower)) {
            askAiAsync(command)
            return
        }

        handler.post {
            try {
                val answer = CommandRunner.run(this, command)
                if (answer == CommandRunner.NEEDS_AI) {
                    askAiAsync(command)
                } else if (answer.isNotEmpty()) {
                    speak(answer)
                    updateNotification(timing(null) + answer)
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
        tts?.speak(toSay, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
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
