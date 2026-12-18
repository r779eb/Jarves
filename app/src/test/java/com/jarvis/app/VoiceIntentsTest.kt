package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceIntentsTest {

    private fun amount(text: String): Long? = UzNumbers.extract(text)?.amount

    @Test
    fun amountsFromDigitsAndWords() {
        assertEquals(50000L, amount("50 ming"))
        assertEquals(50000L, amount("50000"))
        assertEquals(50000L, amount("50 000"))
        assertEquals(50000L, amount("50.000 so'm"))
        assertEquals(100000L, amount("yuz ming"))
        assertEquals(250000L, amount("ikki yuz ellik ming"))
        assertEquals(15000L, amount("o'n besh ming"))
        assertEquals(1000000L, amount("bir million"))
        assertEquals(5200000L, amount("5 million 200 ming"))
        assertEquals(300L, amount("uch yuz"))
        assertEquals(20000L, amount("bir kilo non 20 ming"))
        assertNull(amount("non va sut"))
    }

    @Test
    fun restOfTextWithoutAmountAndCurrency() {
        assertEquals("non", UzNumbers.extract("50 ming so'm non")?.rest)
    }

    @Test
    fun confirmAndCancel() {
        assertEquals(VoiceIntent.Confirm, VoiceIntents.parse("tasdiqlayman", false))
        assertEquals(VoiceIntent.Cancel, VoiceIntents.parse("bekor qil", true))
        // kutilayotgan amal bo'lmasa "bekor" boshqa buyruqlarga (masalan budilnik) tegmaydi
        assertNull(VoiceIntents.parse("budilnikni bekor qil", false))
    }

    @Test
    fun memoryCommands() {
        assertEquals(VoiceIntent.MemoryAdd("onamning tug'ilgan kuni 5 mart"),
            VoiceIntents.parse("eslab qol onamning tug'ilgan kuni 5 mart", false))
        assertEquals(VoiceIntent.MemoryAdd("kalit shkafda"), VoiceIntents.parse("eslab qol: kalit shkafda", false))
        assertEquals(VoiceIntent.MemoryAdd(""), VoiceIntents.parse("eslab qol", false))
        assertEquals(VoiceIntent.MemoryList, VoiceIntents.parse("nimalarni eslab qolding", false))
        assertEquals(VoiceIntent.MemoryList, VoiceIntents.parse("xotirada nima bor", false))
        assertEquals(VoiceIntent.MemoryClear, VoiceIntents.parse("xotirani tozala", false))
        assertEquals(VoiceIntent.Incognito(true), VoiceIntents.parse("eslab qolma", false))
        assertEquals(VoiceIntent.Incognito(false), VoiceIntents.parse("eslab qolishni yoq", false))
    }

    @Test
    fun taskCommands() {
        assertEquals(VoiceIntent.TaskAdd("kechqurun dori olish"),
            VoiceIntents.parse("vazifa qo'sh kechqurun dori olish", false))
        assertEquals(VoiceIntent.TaskAdd("uchrashuv soat 5 da"),
            VoiceIntents.parse("yangi vazifa uchrashuv soat 5 da", false))
        assertEquals(VoiceIntent.TaskDone("dori"), VoiceIntents.parse("vazifa dori bajarildi", false))
        assertEquals(VoiceIntent.TaskList, VoiceIntents.parse("vazifalarim", false))
        assertEquals(VoiceIntent.TaskList, VoiceIntents.parse("bugungi rejalar", false))
        assertEquals(VoiceIntent.Predictions, VoiceIntents.parse("nima muhim", false))
        // "zaryad tugadi" vazifa emas
        assertNull(VoiceIntents.parse("zaryad tugadi", false))
    }

    @Test
    fun emergencyCommands() {
        assertEquals(VoiceIntent.EmergencyInfo, VoiceIntents.parse("favqulodda", false))
        assertEquals(VoiceIntent.EmergencyCall, VoiceIntents.parse("favqulodda kontaktga qo'ng'iroq qil", false))
    }

    @Test
    fun financeCommands() {
        assertEquals(VoiceIntent.Expense(50000L, "non"), VoiceIntents.parse("xarajat 50 ming non", false))
        assertEquals(VoiceIntent.Expense(null, "non"), VoiceIntents.parse("xarajat non", false))
        assertEquals(VoiceIntent.Income(2000000L, "maosh"), VoiceIntents.parse("daromad 2 million maosh", false))
        assertEquals(VoiceIntent.FinanceReport, VoiceIntents.parse("moliya hisoboti", false))
        assertEquals(VoiceIntent.FinanceReport, VoiceIntents.parse("xarajatlarim", false))
    }

    @Test
    fun screenAndStatus() {
        assertEquals(VoiceIntent.ScreenRead, VoiceIntents.parse("ekrandagi matnni o'qi", false))
        assertEquals(VoiceIntent.ScreenRead, VoiceIntents.parse("ekranni o'qib ber", false))
        assertEquals(VoiceIntent.Status, VoiceIntents.parse("tizim holati", false))
        // mavjud buyruqlarga tegmaydi
        assertNull(VoiceIntents.parse("bosh ekranga qayt", false))
        assertNull(VoiceIntents.parse("ekranni qaytar", false))
        assertNull(VoiceIntents.parse("youtube och", false))
        assertNull(VoiceIntents.parse("soat nechi", false))
        assertNull(VoiceIntents.parse("orqaga", false))
    }
}
