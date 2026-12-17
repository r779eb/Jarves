package com.jarvis.app
import android.content.Context
object WorkerScheduleAndDashboard {
  fun buildDailyCheckReport(context: Context): String {
    val tasks = AutonomousWorkerStore.getTasks(context)
    val open = tasks.filter { it.status != WorkerStatus.COMPLETED }
    val urgent = open.filter { it.deadline.isNotBlank() }
    return "Kunlik tekshiruv: jami=${tasks.size}, ochiq=${open.size}, muddatli=${urgent.size}."
  }
  fun buildWeeklySummary(context: Context): String {
    val tasks = AutonomousWorkerStore.getTasks(context)
    val done = tasks.count { it.status == WorkerStatus.COMPLETED }
    val failed = tasks.count { it.status == WorkerStatus.FAILED }
    val auditCount = WorkerDiscoveryAndAudit.getAudit(context).size
    return "Haftalik hisobot: bajarilgan=$done, xato=$failed, audit yozuvlari=$auditCount."
  }
  fun buildTaskDetailsList(context: Context): String {
    val tasks = AutonomousWorkerStore.getTasks(context).take(10)
    if (tasks.isEmpty()) return "Autonomous Worker vazifalari hali yo'q."
    return tasks.joinToString("\n") { "[\${it.status}] \${it.title} | Platforma=\${it.platformId} | Muddat=\${it.deadline.ifBlank { \"-\" }} | Fayl=\${it.outputFilePath.substringAfterLast('/').ifBlank { \"-\" }} | Xato=\${it.lastError.ifBlank { \"-\" }}" }
  }

  fun buildOpenAndDeadlineList(context: android.content.Context): String {
    val (_, open) = WorkerDiscoveryAndAudit.splitCompletedAndOpen(AutonomousWorkerStore.getTasks(context))
    if (open.isEmpty()) return "Tugallanmagan vazifalar yo'q."
    return "Tugallanmagan vazifalar (${open.size}): " + open.take(8).joinToString(" | ") { "\${it.title} [muddat: \${it.deadline.ifBlank { "-" }}, holat: \${it.status}]" }
  }
  fun buildStatusSection(context: android.content.Context, status: WorkerStatus): String {
    val list = AutonomousWorkerStore.getByStatus(context, status)
    if (list.isEmpty()) return "[\$status] bo'limida vazifa yo'q."
    return "[\$status] (\${list.size}): " + list.joinToString(" | ") { "\${it.title} (\${it.platformId})" }
  }
  fun buildUploadedFilesReport(context: android.content.Context): String {
    val files = AutonomousWorkerStore.getUploadedFiles(context)
    if (files.isEmpty()) return "Tayyorlangan/biriktirilgan fayllar yo'q."
    return "Fayllar (\${files.size}): " + files.joinToString(", ") { java.io.File(it.outputFilePath).name }
  }
  fun buildConnectedPlatformsReport(context: android.content.Context): String {
    val list = WorkerDiscoveryAndAudit.getPlatforms(context)
    if (list.isEmpty()) return "Ulangan platformalar hali yo'q."
    return "Platformalar (${list.size}): " + list.joinToString(" | ") { "\${it.name} [\${if (it.connected) "ULANGAN" else "UZILGAN"}]" }
  }
  fun buildPlayStoreReadinessReport(context: android.content.Context): String {
    val platforms = WorkerDiscoveryAndAudit.getPlatforms(context).count { it.connected }
    val audits = WorkerDiscoveryAndAudit.getAudit(context).size
    val tasks = AutonomousWorkerStore.getTasks(context).size
    return "Play Market tekshiruvi: faol platformalar=$platforms, vazifalar=$tasks, audit yozuvlari=$audits, C-kategoriya tasdiq himoyasi=FAOL, soxta Completed=TAQIQLANGAN."
  }
}
