package com.jarvis.app

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

object WorkerBrowserAndSchedule {
    fun saveTokenSafely(context: Context, platformId: String, token: String) {
        WorkerSecurityVault.writeToken(context, platformId, token)
    }

    fun getTokenSafely(context: Context, platformId: String): String {
        return WorkerSecurityVault.readToken(context, platformId)
    }

    fun connectAndVerify(
        context: Context,
        id: String,
        name: String,
        type: String,
        baseUrl: String,
        authType: String,
        token: String
    ): Pair<Boolean, String> {
        val platform = ConnectedPlatform(id, name, type, baseUrl, authType, false)
        saveTokenSafely(context, id, token)
        val (ok, msg) = UniversalPlatformConnector.verifyConnection(platform, token)
        WorkerDiscoveryAndAudit.savePlatform(context, platform.copy(connected = ok))
        WorkerDiscoveryAndAudit.logAudit(context, id, "CONNECT", msg, ok)
        return ok to msg
    }

    fun disconnect(context: Context, platformId: String): String {
        WorkerDiscoveryAndAudit.disconnectPlatform(context, platformId)
        WorkerSecurityVault.clearToken(context, platformId)
        WorkerDiscoveryAndAudit.logAudit(context, platformId, "DISCONNECT", "Ulanish uzildi va token tozalandi", true)
        return "Platforma uzildi: $platformId"
    }

    fun runAuthorizedWebStep(context: Context, taskId: String, urlString: String): Pair<Boolean, String> {
        if (!urlString.startsWith("https://") && !urlString.startsWith("http://")) {
            return false to "Faqat http/https URL ruxsat etilgan."
        }
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
            }
            val code = conn.responseCode
            conn.disconnect()
            val ok = code in 200..299
            WorkerDiscoveryAndAudit.logAudit(context, taskId, "WEB_STEP", "$urlString -> HTTP $code", ok)
            ok to "Web javobi: HTTP $code"
        } catch (e: Throwable) {
            val err = "Web xatosi: ${e.message ?: "noma'lum"}"
            WorkerDiscoveryAndAudit.logAudit(context, taskId, "WEB_STEP", err, false)
            false to err
        }
    }

    fun runScheduledTick(context: Context, mode: String = "daily"): String {
        val baseSummary = if (mode == "weekly") {
            WorkerScheduleAndDashboard.buildWeeklySummary(context)
        } else {
            WorkerScheduleAndDashboard.buildDailyCheckReport(context)
        }
        val openInfo = WorkerScheduleAndDashboard.buildOpenAndDeadlineList(context)
        val fullReport = "$baseSummary | $openInfo"
        WorkerDiscoveryAndAudit.logAudit(context, "schedule", "TICK_$mode", fullReport, true)
        return fullReport
    }
}
