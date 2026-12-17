package com.jarvis.app
import android.content.Context
import java.io.File
object SmartFileGenerator {
  fun generateTextFile(context: Context, fileName: String, content: String): File {
    val dir = File(context.filesDir, "worker_outputs").apply { mkdirs() }
    val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    return File(dir, safeName).apply { writeText(content, Charsets.UTF_8) }
  }

  fun generateStructuredExport(context: Context, baseName: String, format: String, rows: List<List<String>>): java.io.File {
    val ext = format.trim().lowercase().ifEmpty { "csv" }
    val body = if (ext == "csv") rows.joinToString("\n") { r -> r.joinToString(",") { c -> "\"\${c.replace("\"", "\"\"")}\"" } } else rows.joinToString("\n") { it.joinToString(" | ") }
    return generateTextFile(context, "\$baseName.\$ext", body)
  }
}
object SmartSubmissionSystem {
  fun prepareSubmission(context: Context, task: WorkerTask): Pair<Boolean, String> {
    if (task.category == TaskCategory.HUMAN_REQUIRED) return false to "C-kategoriya: bu vazifani inson o'zi bajarishi va tasdiqlashi shart."
    val (ok, msg) = QualityControlEngine.verifyFile(task.outputFilePath, task.outputFormat)
    if (!ok) return false to "Yuklash to'xtatildi: $msg"
    val confirm = UniversalActionAgent.requestConfirmation(context, "platform_upload", task.title, "Fayl: ${File(task.outputFilePath).name}")
    return true to confirm
  }
  fun generateForTaskFormat(context: Context, task: WorkerTask, body: String): java.io.File {
    val fmt = task.outputFormat.trim().lowercase().ifEmpty { "txt" }
    val fileName = "\${task.id}.\$fmt"
    val content = if (fmt == "pdf") "%PDF-1.4\n1 0 obj << /Type /Catalog >> endobj\n%% \${task.title}\n\$body\n%%EOF" else body
    return generateTextFile(context, fileName, content)
  }
}
