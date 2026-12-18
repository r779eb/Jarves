package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class VoiceInputEngine(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onReady: () -> Unit = {}
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerIntent: Intent? = null
    private var isListening: Boolean = false

    init {
        setupRecognizer()
    }

    private fun setupRecognizer() {
        val appContext = context.applicationContext

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("Ushbu qurilmada ovozli tanib olish mavjud emas.")
            return
        }

        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null

        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        } catch (e: Exception) {
            onError("SpeechRecognizer yaratishda xato: ${e.localizedMessage ?: "noma'lum"}")
            return
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                onReady()
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio yozish xatosi"
                    SpeechRecognizer.ERROR_CLIENT -> "Mijoz xatosi"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon ruxsati yetishmaydi"
                    SpeechRecognizer.ERROR_NETWORK -> "Tarmoq xatosi"
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Tarmoq vaqti tugadi"
                    SpeechRecognizer.ERROR_NO_MATCH -> "Ovoz tushunilmadi"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Tizim band"
                    SpeechRecognizer.ERROR_SERVER -> "Server xatosi"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ovoz aniqlanmadi"
                    else -> "Noma'lum xato ($error)"
                }
                onError("Ovozni tanib olish xatosi: $message")
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val topMatch = matches?.firstOrNull()?.trim()
                if (!topMatch.isNullOrEmpty()) {
                    onResult(topMatch)
                } else {
                    onError("Matn aniqlanmadi.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer = recognizer

        recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }

    fun startListening() {
        if (isListening) return

        if (speechRecognizer == null || recognizerIntent == null) {
            setupRecognizer()
        }

        val intent = recognizerIntent
        val recognizer = speechRecognizer
        if (recognizer == null || intent == null) {
            onError("Ovoz sozlamalari tayyor emas.")
            return
        }

        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            onError("Tinglashni boshlashda xato: ${e.localizedMessage ?: "noma'lum"}")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        } finally {
            isListening = false
        }
    }

    fun destroy() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            recognizerIntent = null
            isListening = false
        }
    }
}
