package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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
import kotlin.math.abs

class ListenService : Service(), TextToSpeech.OnInitListener {

    private var audioRecord: AudioRecord? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var isMonitoring = false

    @Volatile
    private var isRecognizingSpeech = false

    private var waitingForCommand = false
    private var lastTriggerTime = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        if (!isMonitoring) {
            startMonitorLoop()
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
        startMonitorLoop()
    }

    private fun getSensitivityThreshold(): Double {
        val saved = getSharedPreferences("jarvis_prefs", Context.MODE_PRIVATE)
            .getInt("mic_threshold", 900)
        return saved.toDouble()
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
        updateNotification("Jarvis faol")
    }


    private fun startMonitorLoop() {
        if (isMonitoring) return
        isMonitoring = true

        Thread {
            val sampleRate = 16000
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            val bufSize = if (minBuf > 0) minBuf * 2 else 4096

            try {
                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    recorder.release()
                    isMonitoring = false
                    return@Thread
                }

                audioRecord = recorder
                recorder.startRecording()

                val buffer = ShortArray(bufSize / 2)
                var loudFrames = 0

                while (isMonitoring) {
                    if (isRecognizingSpeech) {
                        loudFrames = 0
                        Thread.sleep(200)
                        continue
                    }

                    val readCount = recorder.read(buffer, 0, buffer.size)
                    if (readCount > 0) {
                        var sumAbs = 0L
                        for (i in 0 until readCount) {
                            sumAbs += abs(buffer[i].toInt())
                        }
                        val avgAmplitude = sumAbs.toDouble() / readCount.toDouble()

                        if (avgAmplitude > getSensitivityThreshold()) {
                            loudFrames++
                        } else {
                            loudFrames = 0
                        }

                        val now = System.currentTimeMillis()
                        if (loudFrames >= 1 && now - lastTriggerTime > 3000L) {
                            loudFrames = 0
                            lastTriggerTime = now
                            triggerSpeechRecognition()
                        }
                    }
                    Thread.sleep(100)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    audioRecord?.stop()
                } catch (_: Throwable) {
                }
                try {
                    audioRecord?.release()
                } catch (_: Throwable) {
                }
                audioRecord = null
                isMonitoring = false
            }
        }.start()
    }

    private fun triggerSpeechRecognition() {
        handler.post {
            if (isRecognizingSpeech) return@post
            isRecognizingSpeech = true

            try {
                recognizer?.destroy()
                recognizer = SpeechRecognizer.createSpeechRecognizer(this)
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = list?.firstOrNull()?.lowercase(Locale.ROOT)?.trim() ?: ""
                        if (text.isNotEmpty()) {
                            handler.post { updateNotification(text) }
                        }
                        handleText(text)
                        finishSpeechRecognition()
                    }

                    override fun onError(error: Int) {
                        finishSpeechRecognition()
                    }

                    override fun onReadyForSpeech(params: Bundle?) { handler.post { updateNotification("Jarvis tinglamoqda") } }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                }
                recognizer?.startListening(intent)

                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({
                    if (isRecognizingSpeech) {
                        finishSpeechRecognition()
                    }
                }, 10000L)
            } catch (_: Throwable) {
                finishSpeechRecognition()
            }
        }
    }

    private fun finishSpeechRecognition() {
        handler.removeCallbacksAndMessages(null)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        isRecognizingSpeech = false
    }

    private fun handleText(text: String) {
        if (text.isEmpty()) return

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
        Thread {
            try {
                val answer = CommandRunner.run(this, command)
                if (answer.isNotEmpty()) {
                    handler.post { speak(answer) }
                }
            } catch (_: Throwable) {
                handler.post { speak("Buyruqni bajarishda xato bo'ldi") }
            }
        }.start()
    }

    private fun speak(text: String) {
        if (text.isNotEmpty()) {
            updateNotification(text)
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    override fun onDestroy() {
        isMonitoring = false
        handler.removeCallbacksAndMessages(null)
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Throwable) {
        }
        tts?.shutdown()
        super.onDestroy()
    }
}
