package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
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
    private var waitingForCommand = false
    private var lang = "uz-UZ"
    private val channelId = "jarvis_channel"
    private val wake = listOf("jarvis", "jarvi", "xarvis", "harvis", "yarvis", "jarves")
    private val streams = listOf(
        AudioManager.STREAM_MUSIC,
        AudioManager.STREAM_NOTIFICATION,
        AudioManager.STREAM_SYSTEM
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Jarvis", NotificationManager.IMPORTANCE_LOW)
        )
        val n = buildNotification("Jarvis ishga tushmoqda")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, n)
        }
        tts = TextToSpeech(this, this)
        Overlay.show(this)
    }

    override fun onInit(status: Int) {
        val r = tts?.setLanguage(Locale("uz"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale("ru"))
        }
        startListening()
    }

    private fun muteBeep() {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        for (s in streams) {
            try { audio.adjustStreamVolume(s, AudioManager.ADJUST_MUTE, 0) } catch (e: Exception) {}
        }
    }

    private fun unmuteBeep() {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        for (s in streams) {
            try { audio.adjustStreamVolume(s, AudioManager.ADJUST_UNMUTE, 0) } catch (e: Exception) {}
        }
    }

    private fun buildNotification(text: String): Notification {
        return Notification.Builder(this, channelId)
            .setContentTitle("Jarvis")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
    }

    private fun status(text: String) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(1, buildNotification(text))
    }

    private fun latin(s: String): String {
        val m = mapOf(
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e",
            'ё' to "yo", 'ж' to "j", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k",
            'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
            'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "x", 'ц' to "ts",
            'ч' to "ch", 'ш' to "sh", 'ъ' to "'", 'ы' to "i", 'ь' to "", 'э' to "e",
            'ю' to "yu", 'я' to "ya", 'ў' to "o'", 'қ' to "q", 'ғ' to "g'", 'ҳ' to "h"
        )
        val sb = StringBuilder()
        for (c in s.lowercase(Locale.ROOT)) sb.append(m[c] ?: c.toString())
        return sb.toString()
    }

    private fun startListening() {
        handler.post {
            if (tts?.isSpeaking == true) {
                restart(200)
                return@post
            }
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val raw = list?.firstOrNull() ?: ""
                    if (raw.isNotEmpty()) {
                        status("Eshitdim: " + raw)
                        handleText(latin(raw))
                    }
                    restart(200)
                }
                override fun onError(error: Int) {
                    if (error == 12 || error == 13) lang = "ru-RU"
                    if (error != 7 && error != 6) {
                        status("Xato kodi: " + error + " (til: " + lang + ")")
                    }
                    restart(400)
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 700L)
            muteBeep()
            recognizer?.startListening(intent)
        }
    }

    private fun restart(delay: Long) {
        handler.postDelayed({ startListening() }, delay)
    }

    private fun handleText(text: String) {
        val hit = wake.firstOrNull { text.contains(it) }
        if (!waitingForCommand) {
            if (hit != null) {
                val rest = text.substringAfter(hit, "").trim()
                if (rest.length > 2) {
                    runCommand(rest)
                } else {
                    waitingForCommand = true
                    speak("Eshitaman")
                }
            }
        } else {
            waitingForCommand = false
            runCommand(text)
        }
    }

    private fun runCommand(command: String) {
        val answer = CommandRunner.run(this, command)
        if (answer.isNotEmpty()) speak(answer)
    }

    private fun speak(text: String) {
        unmuteBeep()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    override fun onDestroy() {
        unmuteBeep()
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}
