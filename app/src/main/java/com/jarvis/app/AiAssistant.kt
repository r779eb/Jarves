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

    // AI telefonni o'zi boshqara olmaydi. Amal so'ralsa "AMAL ..." qatorini qaytaradi,
    // ilova esa uni haqiqatan bajaradi (VoiceModules.handleAiAnswer).
    private const val SYSTEM_PROMPT =
        "Sen Jarvis ovozli yordamchisisan. Foydalanuvchi gapi ovozdan matnga o'tkazilgan, xato bo'lishi mumkin: ma'nosini taxmin qil. " +
            "Oddiy savolga faqat o'zbek tilida, bitta qisqa gap bilan javob ber (20 so'zdan oshmasin). Ro'yxat, belgi, emoji va izoh ishlatma. " +
            "Agar foydalanuvchi telefonda amal so'rasa, FAQAT bitta qator yoz va boshqa hech narsa qo'shma. Shakllar: " +
            "AMAL youtube: qidiruv matni (YouTube'da video qidirish). " +
            "AMAL google: qidiruv matni (internetdan qidirish). " +
            "AMAL xarita: joy nomi (xaritada joy qidirish). " +
            "AMAL ilova: ilova nomi (ilovani ochish). " +
            "Misollar: yutubdan kuchukcha videosi -> AMAL youtube: kuchukcha. " +
            "Toshkent ob-havosini topib ber -> AMAL google: Toshkent ob-havosi. " +
            "Yaqin dorixonani ko'rsat -> AMAL xarita: dorixona. " +
            "Telegramni och -> AMAL ilova: Telegram. " +
            "Boshqa telefon amallarini bajara olmaysan va hech qachon ularni qanday qilishni o'rgatma: shunda faqat shunday de: Yana bir marta aniqroq ayting. " +
            "Gapi umuman tushunarsiz bo'lsa ham shunday de: Yana bir marta aniqroq ayting."

    fun saveApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API, key.trim())
            .apply()
    }

    fun getApiKey(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API, "")?.trim() ?: ""
    }

    fun ask(context: Context, question: String): String {
        val apiKey = getApiKey(context)
        if (apiKey.isEmpty()) {
            return "API kalit saqlanmagan. Ilovada API kalitni kiriting va saqlang"
        }

        val enrichedQuestion = DigitalMemory.buildContextPrompt(context, question)
        return try {
            if (apiKey.startsWith("AIza")) {
                askGemini(apiKey, enrichedQuestion)
            } else {
                askGroq(apiKey, enrichedQuestion)
            }
        } catch (e: Throwable) {
            val detail = e.message?.take(150) ?: "Qo‘shimcha ma’lumot yo‘q"
            when (e) {
                is java.net.UnknownHostException -> "Internet yoki server manzili bilan muammo. Tafsilot: $detail"
                is java.net.SocketTimeoutException -> "AI serveri vaqtida javob bermadi. Tafsilot: $detail"
                is java.net.ConnectException -> "AI serveriga ulanib bo‘lmadi. Tafsilot: $detail"
                else -> "AI xato: ${e.javaClass.simpleName}. Tafsilot: $detail"
            }
        }
    }

    private fun callGroq(apiKey: String, question: String, fast: Boolean): Pair<Int, String> {
        val url = URL("https://api.groq.com/openai/v1/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 12000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
        }

        val payload = JSONObject().apply {
            put("model", "openai/gpt-oss-20b")
            put("max_tokens", if (fast) 400 else 150)
            if (fast) {
                put("reasoning_effort", "low")
                put("include_reasoning", false)
            }
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", SYSTEM_PROMPT)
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
        val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
        return Pair(code, body)
    }

    private fun askGroq(apiKey: String, question: String): String {
        var result = callGroq(apiKey, question, true)
        if (result.first == 400) {
            // Tezlashtirish sozlamalari qabul qilinmasa, oddiy so'rov bilan qayta urinamiz
            result = callGroq(apiKey, question, false)
        }
        val code = result.first
        val body = result.second

        if (code == 429) return "AI hozir band yoki limit tugagan. Bir daqiqadan keyin urinib ko'ring"
        if (code == 401) return "API kalit noto'g'ri. Ilovada kalitni qaytadan kiriting"
        if (code !in 200..299) {
            val errMsg = try {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: Throwable) {
                ""
            }
            return "Groq HTTP $code: ${errMsg.ifEmpty { body.take(80) }}"
        }

        val json = JSONObject(body)
        val message = json.getJSONArray("choices")
            .getJSONObject(0)
            .optJSONObject("message")

        val content = message?.optString("content")?.trim().orEmpty()
        if (content.isNotEmpty()) {
            return content
        }


        return "AI bo'sh javob qaytardi"
    }

    private fun askGemini(apiKey: String, question: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 12000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }

        val payload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", SYSTEM_PROMPT + "\n\nFoydalanuvchi gapi: " + question)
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
        val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()

        if (code == 429) return "AI hozir band yoki limit tugagan. Bir daqiqadan keyin urinib ko'ring"
        if (code == 400 || code == 403) return "API kalit noto'g'ri yoki ruxsat yo'q. Ilovada kalitni tekshiring"
        if (code !in 200..299) {
            return "Gemini HTTP $code: ${body.take(80)}"
        }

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
