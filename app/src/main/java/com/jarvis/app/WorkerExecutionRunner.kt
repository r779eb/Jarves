package com.jarvis.app
import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
object WorkerExecutionRunner {
  fun executeTask(context: Context, task: WorkerTask, draftBody: String): WorkerTask {
    if (task.category == TaskCategory.HUMAN_REQUIRED) {
      val err = "C-kategoriya: foydalanuvchi ishtiroki va tasdiqi talab etiladi."
      WorkerDiscoveryAndAudit.logAudit(context, task.id, "HUMAN_GATE", err, false)
      return task.copy(status = WorkerStatus.WAITING_APPROVAL, lastError = err, updatedAt = System.currentTimeMillis())
    }
    val ext = task.outputFormat.trim().ifEmpty { "txt" }
    val file = SmartFileGenerator.generateTextFile(context, "${task.id}.$ext", draftBody)
    val (qcOk, qcMsg) = QualityControlEngine.verifyFile(file.absolutePath, ext)
    if (!qcOk) {
      WorkerDiscoveryAndAudit.logAudit(context, task.id, "QUALITY_CHECK", qcMsg, false)
      return task.copy(status = WorkerStatus.FAILED, outputFilePath = file.absolutePath, lastError = qcMsg, updatedAt = System.currentTimeMillis())
    }
    WorkerDiscoveryAndAudit.logAudit(context, task.id, "QUALITY_CHECK", qcMsg, true)
    return task.copy(status = WorkerStatus.WAITING_APPROVAL, outputFilePath = file.absolutePath, lastError = "", updatedAt = System.currentTimeMillis())
  }
  fun uploadConfirmedTask(context: Context, task: WorkerTask, endpointUrl: String, token: String): WorkerTask {
    val (qcOk, qcMsg) = QualityControlEngine.verifyFile(task.outputFilePath, task.outputFormat)
    if (!qcOk) {
      WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD_VERIFY", qcMsg, false)
      return task.copy(status = WorkerStatus.FAILED, lastError = qcMsg, updatedAt = System.currentTimeMillis())
    }
    if (endpointUrl.isBlank() || token.isBlank()) {
      val err = "Platforma endpoint yoki token yo'q; yuklash tasdiqlanmadi."
      WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
      return task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
    }
    return try {
      val bodyBytes = File(task.outputFilePath).readBytes()
      val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"; doOutput = true; connectTimeout = 8000; readTimeout = 8000
        setRequestProperty("Authorization", "Bearer $token")
        setRequestProperty("Content-Type", "application/octet-stream")
      }
      conn.outputStream.use { it.write(bodyBytes) }
      val code = conn.responseCode; conn.disconnect()
      if (code in 200..299) {
        WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", "HTTP $code bilan yuklandi va tasdiqlandi", true)
        task.copy(status = WorkerStatus.COMPLETED, lastError = "", updatedAt = System.currentTimeMillis())
      } else {
        val err = "Platforma qabul qilmadi (HTTP $code)"
        WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
        task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
      }
    } catch (e: Throwable) {
      val err = "Yuklash xatosi: ${e.message ?: "noma'lum"}"
      WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD", err, false)
      task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis())
    }
  }
  fun uploadTaskResult(context: Context, task: WorkerTask, endpointUrl: String, token: String, isGitHubIssueComment: Boolean = false): WorkerTask {
    val payload = if (isGitHubIssueComment) org.json.JSONObject().put("body", "Jarves natijasi (\${task.title}): fayl=\${java.io.File(task.outputFilePath).name}").toString() else java.io.File(task.outputFilePath).takeIf { it.exists() }?.readText().orEmpty()
    if (payload.isBlank()) { val err = "Yuboriladigan matn/fayl bo'sh."; WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD_PAYLOAD", err, false); return task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis()) }
    return try {
      val conn = (java.net.URL(endpointUrl).openConnection() as java.net.HttpURLConnection).apply { requestMethod = "POST"; doOutput = true; connectTimeout = 8000; readTimeout = 8000; setRequestProperty("Authorization", "Bearer \$token"); setRequestProperty("Content-Type", if (isGitHubIssueComment) "application/json" else "text/plain; charset=utf-8") }
      conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
      val code = conn.responseCode; conn.disconnect()
      if (code in 200..299) { WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD_CONFIRM", "HTTP \$code", true); task.copy(status = WorkerStatus.COMPLETED, lastError = "", updatedAt = System.currentTimeMillis()) } else { val err = "Server javobi: HTTP \$code"; WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD_CONFIRM", err, false); task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis()) }
    } catch (e: Throwable) { val err = "Xato: \${e.message ?: "noma'lum"}"; WorkerDiscoveryAndAudit.logAudit(context, task.id, "UPLOAD_CONFIRM", err, false); task.copy(status = WorkerStatus.FAILED, lastError = err, updatedAt = System.currentTimeMillis()) }
  }
  fun retryTask(context: Context, task: WorkerTask): WorkerTask {
    val updated = task.copy(status = WorkerStatus.PENDING, lastError = "", updatedAt = System.currentTimeMillis())
    WorkerDiscoveryAndAudit.logAudit(context, task.id, "RETRY", "Vazifa PENDING holatiga qaytarildi", true)
    return updated
  }
}
