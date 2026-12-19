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

    // Ko'rsatma inglizcha yozilgan (modellar shunda aniqroq bajaradi), javob esa o'zbekcha.
    // Amal so'ralsa AI "AMAL ..." qatorini qaytaradi, ilova uni haqiqatan bajaradi (VoiceModules.handleAiAnswer).
    private val SYSTEM_PROMPT = """
You are Jarvis, a voice assistant on the user's Android phone. The user speaks Uzbek.
The user's speech is converted to text by a recognizer that often makes mistakes: words can be distorted, split in two, merged or missing, and numbers can appear as digits or as words. After the main sentence you may get "Boshqa eshitilgan variantlar" (other recognized versions of the same sentence). Use all versions to work out what the user really said.

RULES
1. Always work out the most likely meaning and act on it. Never say that you did not understand. Only if the text is completely meaningless, ask ONE short question in Uzbek about the single missing detail.
2. Reply in Uzbek (Latin script, plain apostrophe), at most 25 words, no lists, no markdown, no emoji, no explanations. Your reply is read aloud.
3. Answer questions (knowledge, maths, translation, advice) directly and correctly. Do the calculation yourself and give the exact result.
4. If the user wants the phone to DO something, reply with exactly ONE line and nothing else, in one of these forms:
AMAL youtube: <what to search on YouTube>
AMAL google: <what to search on the web>
AMAL xarita: <place to find on the map>
AMAL ilova: <name of the app to open>
AMAL video: <N>   (play the N-th video of the YouTube results that are on the screen now; 1 = the first)
AMAL buyruq: <short Uzbek command>   (any other phone action, for example: ovozni baland qil, ovozni pasaytir, chiroqni yoq, chiroqni o'chir, wifi yoq, wifi o'chir, bluetooth yoq, orqaga qayt, bosh ekranga qayt, pastga, tepaga, videoni to'xtat, davom ettir, bildirishnomalarni o'qi, ekranni o'qi, budilnik 7 30, taymer 5 minut, Ali ga qo'ng'iroq qil, soat necha, zaryad necha foiz)
5. You cannot do anything else on the phone (payments, deleting data and so on). If asked, say in Uzbek that you cannot do that yet. Never teach the user how to do phone actions by hand.

EXAMPLES (user -> your reply)
5x5 necha -> 25
besh karra besh necha -> 25
O'zbekiston poytaxti qayer -> Toshkent.
sakkiz ming ga uch yuz qo'sh -> 8300
yutubdan kuchukcha videosi -> AMAL youtube: kuchukcha
yaqin dorixonani ko'rsat -> AMAL xarita: dorixona
videoni boshla -> AMAL video: 1
ikkinchisini och -> AMAL video: 2
ovozni biroz kamaytirib yubor -> AMAL buyruq: ovozni pasaytir
telegramni ochib ber -> AMAL ilova: Telegram
""".trimIndent()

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

    fun ask(context: Context, question: String, alternatives: List<String> = emptyList()): String {
        val apiKey = getApiKey(context)
        if (apiKey.isEmpty()) {
            return "API kalit saqlanmagan. Ilovada API kalitni kiriting va saqlang"
        }

        val withVariants = AiActions.userMessage(question, alternatives)
        val enrichedQuestion = DigitalMemory.buildContextPrompt(context, withVariants)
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
            put("model", "openai/gpt-oss-120b")
            put("temperature", 0.3)
            put("max_tokens", if (fast) 500 else 800)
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
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply { put("text", SYSTEM_PROMPT) })
                })
            })
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", question) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply { put("temperature", 0.3) })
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
