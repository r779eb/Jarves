package com.jarvis.app

/**
 * Ovozli buyruqni "maqsad"ga aylantiradi. Android'ga bog'liq emas,
 * shuning uchun oddiy JVM testlarida tekshiriladi (app/src/test).
 */
sealed class VoiceIntent {
    object ScreenRead : VoiceIntent()
    data class MemoryAdd(val content: String) : VoiceIntent()
    object MemoryList : VoiceIntent()
    object MemoryClear : VoiceIntent()
    data class Incognito(val on: Boolean) : VoiceIntent()
    data class TaskAdd(val title: String) : VoiceIntent()
    object TaskList : VoiceIntent()
    data class TaskDone(val query: String) : VoiceIntent()
    object Predictions : VoiceIntent()
    object EmergencyInfo : VoiceIntent()
    object EmergencyCall : VoiceIntent()
    data class Expense(val amount: Long?, val title: String) : VoiceIntent()
    data class Income(val amount: Long?, val title: String) : VoiceIntent()
    object FinanceReport : VoiceIntent()
    object Status : VoiceIntent()
    data class Search(val site: SearchSite, val query: String) : VoiceIntent()
    object Confirm : VoiceIntent()
    object Cancel : VoiceIntent()
}

/** Ovozdan kelgan summani songa aylantiradi: "50 ming", "50000", "ikki yuz ellik ming", "5 million". */
object UzNumbers {

    data class Parsed(val amount: Long, val rest: String)

    private val units = mapOf(
        "bir" to 1L, "ikki" to 2L, "uch" to 3L, "to'rt" to 4L, "tort" to 4L, "besh" to 5L,
        "olti" to 6L, "yetti" to 7L, "sakkiz" to 8L, "to'qqiz" to 9L, "toqqiz" to 9L
    )
    private val tens = mapOf(
        "o'n" to 10L, "on" to 10L, "yigirma" to 20L, "o'ttiz" to 30L, "ottiz" to 30L,
        "qirq" to 40L, "ellik" to 50L, "oltmish" to 60L, "yetmish" to 70L,
        "sakson" to 80L, "saksan" to 80L, "to'qson" to 90L, "toqson" to 90L
    )
    private val multipliers = mapOf(
        "ming" to 1_000L, "million" to 1_000_000L, "milyon" to 1_000_000L, "mln" to 1_000_000L,
        "milliard" to 1_000_000_000L, "mlrd" to 1_000_000_000L
    )
    private val currency = setOf("so'm", "som", "sum", "so'mlik", "somlik", "so'mga", "somga")
    private val digitsRegex = Regex("^\\d+([.,]\\d{3})*$")

    private fun digitValue(t: String): Long? {
        if (!digitsRegex.matches(t)) return null
        return t.replace(".", "").replace(",", "").toLongOrNull()
    }

    private fun isNumber(t: String): Boolean =
        digitValue(t) != null || t in units || t in tens || t in multipliers || t == "yuz"

    // "bir" kabi kuchsiz so'zlar ("bir kilo non") summa deb adashmasligi uchun
    private fun isStrong(t: String): Boolean =
        digitValue(t) != null || t in tens || t in multipliers || t == "yuz"

    private fun evaluate(tokens: List<String>): Long {
        var total = 0L
        var cur = 0L
        var prevWasDigits = false
        for (t in tokens) {
            val d = digitValue(t)
            if (d != null) {
                // "50 000" kabi guruhlangan raqamlar
                if (prevWasDigits && t.length == 3 && t.all { it.isDigit() }) {
                    cur = cur * 1000 + d
                } else {
                    cur += d
                }
                prevWasDigits = true
                continue
            }
            prevWasDigits = false
            if (t in units) {
                cur += units.getValue(t)
            } else if (t in tens) {
                cur += tens.getValue(t)
            } else if (t == "yuz") {
                cur = (if (cur == 0L) 1L else cur) * 100L
            } else if (t in multipliers) {
                total += (if (cur == 0L) 1L else cur) * multipliers.getValue(t)
                cur = 0L
            }
        }
        return total + cur
    }

    /** Matndan birinchi summani topadi; qolgan so'zlarni (valyuta so'zlarisiz) `rest` ga beradi. */
    fun extract(text: String): Parsed? {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        var best: IntRange? = null
        var weak: IntRange? = null
        var i = 0
        while (i < tokens.size) {
            if (isNumber(tokens[i])) {
                var j = i
                while (j + 1 < tokens.size && isNumber(tokens[j + 1])) j++
                val run = i..j
                if (run.any { isStrong(tokens[it]) }) {
                    best = run
                    break
                }
                if (weak == null) weak = run
                i = j + 1
            } else {
                i++
            }
        }
        val run = best ?: weak ?: return null
        val value = evaluate(tokens.slice(run))
        if (value <= 0L) return null
        val rest = (tokens.take(run.first) + tokens.drop(run.last + 1))
            .filter { it !in currency }
            .joinToString(" ")
        return Parsed(value, rest)
    }
}

object VoiceIntents {

    // So'z boshida: "qayt" ichidagi "ayt" o'qish buyrug'i bo'lib qolmasin
    private val readWord = Regex("(?:^|\\s)(?:o'qi|oqi|o'qib|oqib|ayt|eshit)")

    private val memoryAdd = Regex("eslab\\s+qol\\w*\\s*[:,]?\\s*(.*)")
    private val taskAdd = Regex("(?:vazifa|reja)\\w*\\s+(?:qo'sh|qosh)\\w*\\s*[:,]?\\s*(.*)")
    private val taskAddNew = Regex("yangi\\s+vazifa\\w*\\s*[:,]?\\s*(.*)")
    private val taskNoise = Regex("vazifa\\w*|reja\\w*|bajarildi|bajardim|tugadi|tugatdim")
    private val moneyNoise = listOf("xarajat", "daromad", "kirim", "yoz", "qo'sh", "qosh")

    private fun has(t: String, vararg words: String): Boolean = words.any { t.contains(it) }

    private fun cleanTitle(rest: String): String =
        rest.split(Regex("\\s+"))
            .filter { w -> w.isNotEmpty() && moneyNoise.none { w.startsWith(it) } }
            .joinToString(" ")

    /**
     * @param input kichik harfli, apostrof tekislangan buyruq matni
     * @param hasPending tasdiq kutayotgan amal bor-yo'qligi ("bekor" faqat shunda amal qiladi)
     */
    fun parse(input: String, hasPending: Boolean): VoiceIntent? {
        val t = input.trim().lowercase()
        if (t.isEmpty()) return null

        if (t.contains("tasdiq")) return VoiceIntent.Confirm
        if (hasPending && t.contains("bekor")) return VoiceIntent.Cancel

        // Ekranni o'qish
        if (t.contains("ekran") && (readWord.containsMatchIn(t) || t.contains("ekranda nima"))) {
            return VoiceIntent.ScreenRead
        }

        // Xotira (tartib muhim: savol va "qolma" avval, oddiy "eslab qol" oxirida)
        if (has(t, "eslab qolding", "xotirada nima", "nimalarni eslab", "xotirani o'qi", "xotirani oqi")) {
            return VoiceIntent.MemoryList
        }
        if (has(t, "xotirani tozala", "xotirani o'chir", "xotirani ochir")) return VoiceIntent.MemoryClear
        if (t.contains("eslab qolma")) return VoiceIntent.Incognito(true)
        if (has(t, "eslab qolishni yoq", "xotirani yoq")) return VoiceIntent.Incognito(false)
        memoryAdd.find(t)?.let { return VoiceIntent.MemoryAdd(it.groupValues[1].trim()) }

        // Vazifalar
        taskAdd.find(t)?.let { return VoiceIntent.TaskAdd(it.groupValues[1].trim()) }
        taskAddNew.find(t)?.let { return VoiceIntent.TaskAdd(it.groupValues[1].trim()) }
        if (has(t, "vazifa", "reja") && has(t, "bajarildi", "bajardim", "tugadi", "tugatdim")) {
            val q = t.replace(taskNoise, " ").replace(Regex("\\s+"), " ").trim()
            return VoiceIntent.TaskDone(q)
        }
        if (has(t, "vazifalarim", "rejalarim", "bugungi reja", "ochiq vazifa") || t == "vazifalar" || t == "rejalar") {
            return VoiceIntent.TaskList
        }
        if (has(t, "nima muhim", "ehtimoliy muammo", "ogohlantirish bormi")) return VoiceIntent.Predictions

        // Favqulodda
        if (t.contains("favqulodda")) {
            return if (has(t, "qo'ng'iroq", "qongiroq", "telefon qil", "chaqir", "zvonok")) {
                VoiceIntent.EmergencyCall
            } else {
                VoiceIntent.EmergencyInfo
            }
        }

        // Moliya
        if (has(t, "xarajatlarim", "qancha sarfladim", "moliya hisobot") ||
            (t.contains("moliya") && has(t, "hisobot", "holat", "ahvol"))
        ) {
            return VoiceIntent.FinanceReport
        }
        if (t.contains("xarajat")) {
            val p = UzNumbers.extract(t)
            return VoiceIntent.Expense(p?.amount, cleanTitle(p?.rest ?: t))
        }
        if (t.contains("daromad") || t.startsWith("kirim ")) {
            val p = UzNumbers.extract(t)
            return VoiceIntent.Income(p?.amount, cleanTitle(p?.rest ?: t))
        }

        // Qidiruv: YouTube, Google, xarita (o'zbekcha tartib: "musiqa qidir")
        VoiceSearch.parse(t)?.let { return VoiceIntent.Search(it.site, it.query) }

        if (t == "holat" || t == "holati" || t.contains("tizim holati")) return VoiceIntent.Status

        return null
    }
}
