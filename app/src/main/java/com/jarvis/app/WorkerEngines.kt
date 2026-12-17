package com.jarvis.app
import java.io.File
import java.util.Locale
object TaskUnderstandingEngine {
  fun classify(title: String, requirements: String): TaskCategory {
    val s = (title + " " + requirements).lowercase(Locale.ROOT)
    return when {
      s.contains("imtihon") || s.contains("test") || s.contains("shartnoma") || s.contains("huquq") || s.contains("tolov") || s.contains("to'lov") || s.contains("moliya") -> TaskCategory.HUMAN_REQUIRED
      s.contains("tahlil") || s.contains("taqdimot") || s.contains("tarjima") || s.contains("reja") || s.contains("hisobot") -> TaskCategory.AI_ASSISTED
      else -> TaskCategory.FULL_AUTO
    }
  }
}
object QualityControlEngine {
  fun verifyFile(filePath: String, expectedFormat: String): Pair<Boolean, String> {
    if (filePath.isBlank()) return false to "Natija fayli biriktirilmagan."
    val f = File(filePath)
    if (!f.exists() || !f.canRead()) return false to "Fayl topilmadi yoki o'qib bo'lmaydi."
    if (f.length() <= 0L) return false to "Fayl bo'sh (0 bayt)."
    if (expectedFormat.isNotBlank() && !f.name.lowercase(Locale.ROOT).endsWith("." + expectedFormat.lowercase(Locale.ROOT))) return false to "Format mos emas (kutilgan: $expectedFormat)."
    return true to "Sifat nazoratidan o'tdi (${f.length()} bayt)."
  }
}

object TaskUnderstandingDetail {
  fun analyze(task: WorkerTask): String {
    val missing = mutableListOf<String>()
    if (task.requirements.isBlank()) missing.add("bajarish talablari")
    if (task.deadline.isBlank()) missing.add("topshirish muddati")
    if (task.outputFormat.isBlank()) missing.add("yakuniy format")
    val askUser = if (missing.isEmpty()) "Yetishmayotgan ma'lumot yo'q." else "Aniqlashtirish kerak: " + missing.joinToString(", ")
    return "Vazifa: \${task.title} | Kategoriya: \${task.category} | Format: \${task.outputFormat.ifBlank { "txt" }} | Muddat: \${task.deadline.ifBlank { "ko'rsatilmagan" }} | \$askUser"
  }
}
