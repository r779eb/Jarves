package com.jarvis.app
import java.net.HttpURLConnection
import java.net.URL
object UniversalPlatformConnector {
  fun verifyConnection(platform: ConnectedPlatform, token: String): Pair<Boolean, String> {
    if (platform.baseUrl.isBlank() || token.isBlank()) return false to "URL yoki token kiritilmagan."
    return try {
      val url = URL(platform.baseUrl.trimEnd('/') + if (platform.type.equals("github", true)) "/user" else "")
      val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"; connectTimeout = 7000; readTimeout = 7000
        setRequestProperty("Authorization", "Bearer $token")
        setRequestProperty("Accept", "application/json")
      }
      val code = conn.responseCode; conn.disconnect()
      if (code in 200..299) true to "Ulanish tasdiqlandi (HTTP $code)" else false to "Server rad etdi (HTTP $code)"
    } catch (e: Throwable) { false to "Ulanish xatosi: ${e.message ?: "noma'lum"}" }
  }
}
