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
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class ListenService : Service(), TextToSpeech.OnInitListener {

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var isServiceRunning = false

    @Volatile
    private var isRecognizingSpeech = false

    private var waitingForCommand = false
    private var lastProcessedText = ""
    private var lastProcessedTime = 0L

    private val restartRunnable = Runnable {
        if (isServiceRunning && !isRecognizingSpeech) {
            startContinuousListening()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        if (!isServiceRunning) {
            isServiceRunning = true
            scheduleNextListen(150L)
        }
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("uz")
        }
        if (!isServiceRunning) {
            isServiceRunning = true
        }
        scheduleNextListen(200L)
    }

    private fun updateNotification(statusText: String) {
        val channelId = "jarvis_channel"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Jarvis", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Jarvis")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }
        manager.notify(1, notification)
    }

    private fun startAsForeground() {
        updateNotification("Jarvis tinglamoqda")
    }

    private fun scheduleNextListen(delayMs: Long) {
        handler.removeCallbacks(restartRunnable)
        if (isServiceRunning) {
            handler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun startContinuousListening() {
        if (!isServiceRunning || isRecognizingSpeech) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Nutq tanigich mavjud emas")
            scheduleNextListen(2000L)
            return
        }

        isRecognizingSpeech = true

        try {
            recognizer?.destroy()
            recognizer = null

            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    updateNotification("Jarvis tinglamoqda")
                }

                override fun onBeginningOfSpeech() {
                    updateNotification("Ovoz eshitilyapti...")
                }

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        updateNotification(partial)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = list?.firstOrNull()?.lowercase(Locale.ROOT)?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        updateNotification(text)
                        handleText(text)
                    }
                    recycleRecognizerAndRestart(500L)
                }

                override fun onError(error: Int) {
                    recycleRecognizerAndRestart(650L)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L)
            }

            recognizer = sr
            sr.startListening(intent)
        } catch (_: Throwable) {
            recycleRecognizerAndRestart(1000L)
        }
    }

    private fun recycleRecognizerAndRestart(delayMs: Long) {
        isRecognizingSpeech = false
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

    private fun handleText(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        val now = System.currentTimeMillis()
        if (text == lastProcessedText && now - lastProcessedTime < 1800L) {
            return
        }
        lastProcessedText = text
        lastProcessedTime = now

        val hasWake = text.contains("jarvis") || text.contains("жarvis")
        if (!waitingForCommand) {
            if (hasWake) {
                val rest = text.substringAfter("jarvis").substringAfter("жarvis").trim()
                if (rest.isNotEmpty() && rest != text) {
                    runCommandAsync(rest)
                } else {
                    waitingForCommand = true
                    speak("Eshitaman")
                }
            }
        } else {
            waitingForCommand = false
            runCommandAsync(text)
        }
    }

    private fun runCommandAsync(command: String) {
        handler.post {
            try {
                val answer = CommandRunner.run(this, command)
                if (answer.isNotEmpty()) {
                    speak(answer)
                }
            } catch (_: Throwable) {
                speak("Buyruqni bajarishda xato bo'ldi")
            }
        }
    }

    private fun speak(text: String) {
        if (text.isNotEmpty()) {
            updateNotification(text)
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    override fun onDestroy() {
        isServiceRunning = false
        isRecognizingSpeech = false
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
