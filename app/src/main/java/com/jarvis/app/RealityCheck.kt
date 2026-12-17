package com.jarvis.app

object RealityCheck {

    fun formatEstimate(factBasis: String, suggestion: String): String {
        val cleanFact = factBasis.trim().ifEmpty { "Mavjud mahalliy ma'lumotlarga tayangan holda" }
        val cleanSuggestion = suggestion.trim()
        return "Asos (fakt): $cleanFact. Ehtimoliy tavsiya: $cleanSuggestion"
    }

    fun notCompletedMessage(actionName: String): String {
        val clean = actionName.trim().ifEmpty { "Amal" }
        return "$clean hali yakunlanmadi yoki tasdiqlanmadi."
    }

    fun unknownMessage(topic: String): String {
        val clean = topic.trim()
        return if (clean.isEmpty()) {
            "Bu ma'lumot menda mavjud emas yoki tasdiqlanmagan."
        } else {
            "$clean bo'yicha tasdiqlangan ma'lumot menda yo'q."
        }
    }
}
