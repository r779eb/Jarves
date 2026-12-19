package com.jarvis.app

/**
 * Gap buyruqmi yoki savolmi? Savol so'zi bor gapda tasodifan "vaqt", "uyga", "och" kabi buyruq so'zi
 * uchrasa ham, uni buyruq deb olmaymiz, AI javob beradi.
 * Android'ga bog'liq emas, JVM testlarida tekshiriladi.
 */
object VoiceRouting {

    // Savol so'zlari (so'z boshi bo'yicha: "nechanchi", "qanday", "nimalar", ...)
    private val questionStems = listOf(
        "nima", "kim", "qayer", "qayg", "qaysi", "qachon", "nega", "qanday", "qancha",
        "necha", "nechta", "bormi", "mumkinmi"
    )

    // Maxsus buyruq/so'rovlar: savol so'zi bo'lsa ham, telefonning o'zi bajaradi
    private val localRequests = Regex(
        "soat\\s+nech|vaqt\\s+nech|nechanchi|zaryad|quvvat|batareya|bildirish|xabarnoma|ekran|tizim holati|" +
            "eslab qol|xotira|moliya|xarajat|daromad|favqulodda|" +
            "vazifa\\w*\\s+(qo'sh|qosh)|reja\\w*\\s+(qo'sh|qosh)|yangi\\s+vazifa|vazifalarim|rejalarim|bugungi reja|" +
            "ochiq vazifa|bajarildi|bajardim|" +
            "xabar\\s+(yoz|yubor)|sms|qo'ng'iroq|qongiroq|eslat|budilnik|taymer|" +
            "qidir|izla|yutub|youtube|gugl|google|xarita"
    )

    fun isQuestionForAi(text: String): Boolean {
        val t = text.lowercase().trim()
        if (t.isEmpty()) return false
        if (localRequests.containsMatchIn(t)) return false
        val words = t.split(Regex("[^\\p{L}']+")).filter { it.isNotEmpty() }
        return words.any { w -> questionStems.any { w.startsWith(it) } }
    }
}
