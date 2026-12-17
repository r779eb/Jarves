package com.jarvis.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object WorkerSubmission {
    fun generateTextFile(context: Context, task: WorkerTask, content: String): String {
        val dir = File(context.filesDir, "worker_outputs").apply { mkdirs() }
        val safeName = task.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val ext = task.outputFormat.trim().lowercase().ifEmpty { "txt" }
        val outFile = File(dir, "${safeName}.${ext}")
        outFile.writeText(content, Charsets.UTF_8)
        return outFile.absolutePath
    }

    fun generateForTaskFormat(context: Context, task: WorkerTask, bodyText: String): String {
        val fmt = task.outputFormat.trim().lowercase()
        val formatted = when (fmt) {
            "csv" -> "id,title,status\n\"${task.id}\",\"${task.title.replace("\"", "\"\"")}\",\"${task.status.name}\"\n"
            "json" -> "{\"id\":\"${task.id}\",\"title\":\"${task.title}\",\"body\":${org.json.JSONObject.quote(bodyText)}}"
            "md" -> "# ${task.title}\n\n$bodyText\n"
            else -> bodyText
        }
        return generateTextFile(context, task, formatted)
    }

    fun uploadVerifiedResult(
        context: Context,
        task: WorkerTask,
        uploadUrl: String,
        token: String
    ): WorkerTask {
        val file = File(task.outputFilePath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            val err = "Fayl mavjud emas yoki bo'sh."
            WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
            return task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
        }
        if (uploadUrl.isBlank()) {
            val err = "Yuklash manzili (URL) ko'rsatilmagan."
            WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
            return task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
        }
        return try {
            val bytes = file.readBytes()
            val conn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 8000
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            conn.disconnect()
            if (code in 200..299) {
                WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", "HTTP $code (${file.name})", true)
                task.copy(status = WorkerStatus.COMPLETED, lastError = "", updatedAt = System.currentTimeMillis())
            } else {
                val err = "Server rad etdi: HTTP $code"
                WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
                task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
            }
        } catch (e: Throwable) {
            val err = "Yuklash xatosi: ${e.message ?: "noma'lum"}"
            WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
            task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
        }
    }
}
