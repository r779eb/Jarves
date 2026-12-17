package com.jarvis.app
import android.content.Context
import java.io.File
object SmartFileGenerator {
  fun generateTextFile(context: Context, fileName: String, content: String): File {
    val dir = File(context.filesDir, "worker_outputs").apply { mkdirs() }
    val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    return File(dir, safeName).apply { writeText(content, Charsets.UTF_8) }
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
}
