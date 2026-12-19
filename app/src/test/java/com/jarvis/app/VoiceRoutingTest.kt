package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceRoutingTest {

    @Test
    fun generalQuestionsGoToAi() {
        assertTrue(VoiceRouting.isQuestionForAi("5x5 necha"))
        assertTrue(VoiceRouting.isQuestionForAi("besh karra besh necha bo'ladi"))
        // "vaqt" soatni aytib yubormasligi kerak
        assertTrue(VoiceRouting.isQuestionForAi("toshkentdan samarqandga qancha vaqt ketadi"))
        // "uyga" bosh ekranga qaytarmasligi kerak
        assertTrue(VoiceRouting.isQuestionForAi("uyga vazifa qanday qilaman"))
        assertTrue(VoiceRouting.isQuestionForAi("o'zbekiston poytaxti qayer"))
        assertTrue(VoiceRouting.isQuestionForAi("alisher navoiy kim bo'lgan"))
    }

    @Test
    fun phoneRequestsStayLocal() {
        assertFalse(VoiceRouting.isQuestionForAi("soat necha"))
        assertFalse(VoiceRouting.isQuestionForAi("soat nechi bo'ldi"))
        assertFalse(VoiceRouting.isQuestionForAi("bugun nechanchi sana"))
        assertFalse(VoiceRouting.isQuestionForAi("zaryad qancha qoldi"))
        assertFalse(VoiceRouting.isQuestionForAi("bildirishnomalarda nima bor"))
        assertFalse(VoiceRouting.isQuestionForAi("ekranda nima yozilgan"))
        assertFalse(VoiceRouting.isQuestionForAi("nimalarni eslab qolding"))
        assertFalse(VoiceRouting.isQuestionForAi("yutubdan qancha pul topish videosini qidir"))
        assertFalse(VoiceRouting.isQuestionForAi("ali ga qo'ng'iroq qil"))
        assertFalse(VoiceRouting.isQuestionForAi("telegramni och"))
        assertFalse(VoiceRouting.isQuestionForAi("orqaga qayt"))
        assertFalse(VoiceRouting.isQuestionForAi("vazifa qo'sh kechqurun nima olish kerak"))
        assertFalse(VoiceRouting.isQuestionForAi("vazifalarim nima"))
        assertFalse(VoiceRouting.isQuestionForAi(""))
    }

    @Test
    fun aiActionVideoAndCommand() {
        assertEquals(AiAction.PlayVideo(1), AiActions.parse("AMAL video: 1"))
        assertEquals(AiAction.PlayVideo(3), AiActions.parse("AMAL video: 3"))
        assertEquals(AiAction.PlayVideo(1), AiActions.parse("AMAL video: birinchi"))
        assertEquals(AiAction.Command("ovozni pasaytir"), AiActions.parse("AMAL buyruq: ovozni pasaytir"))
        assertEquals(AiAction.Command("ali ga qo'ng'iroq qil"), AiActions.parse("**AMAL buyruq: ali ga qo'ng'iroq qil**"))
        // AI javobi ichida boshqa matn bo'lsa ham amal qatori topiladi
        assertEquals(AiAction.PlayVideo(2), AiActions.parse("Mayli.\nAMAL video: 2"))
        assertTrue(AiActions.looksLikeAction("AMAL video: 1"))
        assertTrue(AiActions.looksLikeAction("AMAL buyruq: orqaga qayt"))
        assertNull(AiActions.parse("AMAL buyruq: amal buyruq: qaytadan"))
    }

    @Test
    fun userMessageIncludesAlternatives() {
        assertEquals("5x5 necha", AiActions.userMessage("5x5 necha", emptyList()))
        assertEquals(
            "5x5 necha\nBoshqa eshitilgan variantlar: besh karra besh necha | 5 5 necha",
            AiActions.userMessage("5x5 necha", listOf("besh karra besh necha", "5 5 necha"))
        )
        // asosiy variantning o'zi va takrorlar qo'shilmaydi, ko'pi bilan 3 ta
        assertEquals(
            "a\nBoshqa eshitilgan variantlar: b | c | d",
            AiActions.userMessage("a", listOf("A", "b", "B", "c", "", "d", "e"))
        )
    }
}
