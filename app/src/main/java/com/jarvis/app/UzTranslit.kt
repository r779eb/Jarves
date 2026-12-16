package com.jarvis.app

/**
 * Telefonda o'zbekcha ovoz bo'lmasa, o'zbek lotin matnini kirillchaga o'tkazamiz
 * va rus ovozida o'qitamiz. Bu lotincha matnni ingliz ovozida o'qitishdan tushunarliroq.
 */
object UzTranslit {

    private val map = mapOf(
        'a' to "а", 'b' to "б", 'd' to "д", 'e' to "э", 'f' to "ф", 'g' to "г",
        'h' to "х", 'i' to "и", 'j' to "дж", 'k' to "к", 'l' to "л", 'm' to "м",
        'n' to "н", 'o' to "о", 'p' to "п", 'q' to "к", 'r' to "р", 's' to "с",
        't' to "т", 'u' to "у", 'v' to "в", 'x' to "х", 'y' to "й", 'z' to "з",
        'c' to "ц", 'w' to "в"
    )

    fun normalizeApostrophes(s: String): String {
        return s.replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace('\u02BB', '\'')
            .replace('\u02BC', '\'')
            .replace('\u2032', '\'')
            .replace('`', '\'')
    }

    private fun hasCyrillic(s: String): Boolean = s.any { it in '\u0400'..'\u04FF' }

    fun toCyrillic(input: String): String {
        val text = normalizeApostrophes(input).lowercase()
        if (hasCyrillic(text)) return text
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val next = if (i + 1 < text.length) text[i + 1] else ' '
            when {
                c == 'o' && next == '\'' -> { sb.append("о"); i += 2 }
                c == 'g' && next == '\'' -> { sb.append("г"); i += 2 }
                c == 's' && next == 'h' -> { sb.append("ш"); i += 2 }
                c == 'c' && next == 'h' -> { sb.append("ч"); i += 2 }
                c == '\'' -> { i += 1 }
                else -> {
                    val m = map[c]
                    if (m != null) sb.append(m) else sb.append(c)
                    i += 1
                }
            }
        }
        return sb.toString()
    }
}
