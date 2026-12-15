package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object AiAssistant {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_API = "ai_api_key"

    fun saveApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API, key.trim())
            .apply()
    }

    fun getApiKey(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API, "") ?: ""
    }

    fun ask(context: Context, question: String): String {
        val apiKey = getApiKey(context)
        if (apiKey.isEmpty()) {
            return "Buyruqni tushunmadim. Aqlli javob uchun ilovada API kalitni saqlang"
        }

        return try {
            if (apiKey.startsWith("AIza")) {
                askGemini(apiKey, question)
            } else {
                askGroq(apiKey, question)
            }
        } catch (e: Throwable) {
            val detail = e.message?.take(80) ?: e.javaClass.simpleName
            "AI xato: ${e.javaClass.simpleName}: $detail"
        }
    }

    private fun askGroq(apiKey: String, question: String): String {
        val url = URL("https://api.groq.com/openai/v1/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
        }

        val payload = JSONObject().apply {
            put("model", "openai/gpt-oss-20b")
            put("max_tokens", 120)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "Sen Jarvis nomli telefon yordamchisisan. O'zbek tilida juda qisqa, aniq va ovozda o'qishga qulay qilib 1-2 gap bilan javob ber.")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", question)
                })
            })
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
            it.write(payload.toString())
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        if (code !in 200..299) return "AI xatosi: $code"

        val json = JSONObject(body)
        return json.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
    }

    private fun askGemini(apiKey: String, question: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }

        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", "Sen Jarvis telefon yordamchisisan. O'zbek tilida 1-2 gap bilan qisqa javob ber: $question")
                        })
                    })
                })
            })
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
            it.write(payload.toString())
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        if (code !in 200..299) return "Gemini xatosi: $code"

        val json = JSONObject(body)
        return json.getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
            .trim()
    }
}
