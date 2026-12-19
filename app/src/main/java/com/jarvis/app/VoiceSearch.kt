package com.jarvis.app

/**
 * Qidiruv buyruqlari (YouTube, Google, xarita) va AI qaytargan "AMAL ..." qatorlari.
 * Android'ga bog'liq emas, shuning uchun JVM testlarida tekshiriladi.
 */
enum class SearchSite { YOUTUBE, WEB, MAPS }

data class SearchRequest(val site: SearchSite, val query: String)

object VoiceSearch {

    private val youtubeStems = listOf("youtub", "yutub", "yutuv", "utub", "ютуб", "ютюб")
    private val webStems = listOf("googl", "gugl", "gogl", "internet", "brauzer", "гугл")
    private val mapsStems = listOf("xarita", "karta", "maps", "харита")

    // Qidiruv matniga kirmaydigan so'zlar: qo'shimchalar, "menga", "ber" va hokazo
    private val fillerWords = setOf(
        "haqida", "haqidagi", "bo'yicha", "boyicha", "menga", "iltimos", "mening",
        "dan", "da", "ni", "ga", "ber", "bering", "berin"
    )
    private val wakeRegex = Regex("^(jarvis|jarves|jarviz|djarvis|жарвис)\\w*$")
    private val cancelPhrases = setOf(
        "kerak emas", "kerakmas", "yo'q", "yoq", "to'xta", "toxta", "bas", "stop", "jim"
    )

    private fun norm(input: String): String {
        var t = input.lowercase().replace(Regex("[,.!?;:\"«»()]"), " ")
        // Ovoz "you tube" deb ikkiga bo'lib yuborishi mumkin
        t = t.replace(Regex("(^|\\s)you\\s+tube"), "$1youtube").replace(Regex("(^|\\s)yu\\s+tub"), "$1yutub")
        return t.replace(Regex("\\s+"), " ").trim()
    }

    private fun tokens(input: String): List<String> =
        norm(input).split(" ").filter { it.isNotEmpty() }

    private fun siteOf(token: String): SearchSite? {
        val k = token.replace("'", "")
        return when {
            mapsStems.any { k.startsWith(it) } -> SearchSite.MAPS
            youtubeStems.any { k.startsWith(it) } -> SearchSite.YOUTUBE
            webStems.any { k.startsWith(it) } -> SearchSite.WEB
            else -> null
        }
    }

    // "qidir", "qidirib", "izla", "izlab", "topib ber"
    private fun verbIndexes(tokens: List<String>): Set<Int> {
        val found = mutableSetOf<Int>()
        tokens.forEachIndexed { i, t ->
            if (t.startsWith("qidir") || t.startsWith("izla")) found.add(i)
            if ((t == "topib" || t == "top") && i + 1 < tokens.size && tokens[i + 1].startsWith("ber")) {
                found.add(i)
                found.add(i + 1)
            }
        }
        return found
    }

    private fun buildQuery(tokens: List<String>, skip: Set<Int>, site: SearchSite): String =
        tokens.filterIndexed { i, t ->
            i !in skip &&
                siteOf(t) == null &&
                t !in fillerWords &&
                !wakeRegex.matches(t) &&
                !(site == SearchSite.YOUTUBE && t.startsWith("video"))
        }.joinToString(" ")

    /** Qidiruv buyrug'i bo'lmasa null. So'z aytilmagan bo'lsa `query` bo'sh bo'ladi. */
    fun parse(input: String): SearchRequest? {
        val toks = tokens(input)
        if (toks.isEmpty()) return null
        val verbs = verbIndexes(toks)
        if (verbs.isEmpty()) return null
        val sites = toks.mapNotNull { siteOf(it) }.toSet()
        val hasVideo = toks.any { it.startsWith("video") }
        val site = when {
            SearchSite.MAPS in sites -> SearchSite.MAPS
            SearchSite.YOUTUBE in sites -> SearchSite.YOUTUBE
            SearchSite.WEB in sites -> SearchSite.WEB
            hasVideo -> SearchSite.YOUTUBE
            else -> SearchSite.WEB
        }
        return SearchRequest(site, buildQuery(toks, verbs, site))
    }

    /** "Nimani qidiray?" savoliga berilgan javobdan qidiruv matnini ajratadi. */
    fun cleanQuery(input: String, site: SearchSite): String {
        val toks = tokens(input)
        return buildQuery(toks, verbIndexes(toks), site)
    }

    fun isCancel(input: String): Boolean {
        val t = tokens(input).filterNot { wakeRegex.matches(it) }.joinToString(" ")
        return t.startsWith("bekor") || t in cancelPhrases
    }
}

sealed class AiAction {
    data class Search(val site: SearchSite, val query: String) : AiAction()
    data class OpenApp(val name: String) : AiAction()
    data class PlayVideo(val index: Int) : AiAction()
    data class Command(val text: String) : AiAction()
}

/**
 * AI telefonni boshqara olmaydi, lekin amal so'ralsa "AMAL youtube: kuchukcha" kabi bitta qator qaytaradi.
 * Shu qatorni haqiqiy amalga aylantiramiz.
 */
object AiActions {

    private const val KINDS = "youtube|yutub\\w*|google|gugl\\w*|internet|xarita|maps|karta|ilova|video|buyruq"

    private val startRegex = Regex("(?im)^[\\s*_>\\-]*amal\\s*[:\\-]?\\s*(?:$KINDS)")
    private val lineRegex = Regex("(?im)^[\\s*_>\\-]*amal\\s*[:\\-]?\\s*($KINDS)\\s*[:|\\-]?\\s*(.*)$")

    fun looksLikeAction(answer: String): Boolean = startRegex.containsMatchIn(answer)

    /**
     * AI'ga ketadigan gap: asosiy variant va ovoz tanigichning boshqa variantlari.
     * O'zbekchada to'g'ri variant ko'pincha birinchi emas, ikkinchi yoki uchinchi bo'ladi.
     */
    fun userMessage(question: String, alternatives: List<String>): String {
        val main = question.trim()
        val others = alternatives
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(main, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(3)
        if (others.isEmpty()) return main
        return main + "\nBoshqa eshitilgan variantlar: " + others.joinToString(" | ")
    }

    fun parse(answer: String): AiAction? {
        val m = lineRegex.find(answer) ?: return null
        val kind = m.groupValues[1].lowercase()
        val query = m.groupValues[2].trim().trim('*', '_', '"', '\'', '«', '»', ' ').take(100)
        if (query.isBlank()) return null
        return when {
            kind.startsWith("yutub") || kind == "youtube" -> AiAction.Search(SearchSite.YOUTUBE, query)
            kind.startsWith("gugl") || kind == "google" || kind == "internet" -> AiAction.Search(SearchSite.WEB, query)
            kind == "xarita" || kind == "maps" || kind == "karta" -> AiAction.Search(SearchSite.MAPS, query)
            kind == "ilova" -> AiAction.OpenApp(query)
            kind == "video" -> AiAction.PlayVideo(Regex("\\d+").find(query)?.value?.toIntOrNull()?.coerceIn(1, 10) ?: 1)
            kind == "buyruq" -> if (query.contains("amal", ignoreCase = true)) null else AiAction.Command(query.take(80))
            else -> null
        }
    }
}
