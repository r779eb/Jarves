package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSearchTest {

    private fun search(text: String) = VoiceSearch.parse(text)

    @Test
    fun userExampleAsksForQuery() {
        // Foydalanuvchi aytgan gap: so'z yo'q, shuning uchun Jarvis "nimani qidiray?" deb so'raydi
        assertEquals(SearchRequest(SearchSite.YOUTUBE, ""), search("yutubdan video qidir"))
        assertEquals(SearchRequest(SearchSite.YOUTUBE, ""), search("youtube'dan video qidir"))
    }

    @Test
    fun youtubeWithQueryUzbekWordOrder() {
        assertEquals(
            SearchRequest(SearchSite.YOUTUBE, "alisher navoiy qo'shiqlari"),
            search("youtube'dan alisher navoiy qo'shiqlari qidir")
        )
        assertEquals(SearchRequest(SearchSite.YOUTUBE, "kuchukcha"), search("youtubeda kuchukcha videolarini qidirib ber"))
        assertEquals(SearchRequest(SearchSite.YOUTUBE, "musiqa"), search("youtube dan musiqa qidir"))
        assertEquals(SearchRequest(SearchSite.YOUTUBE, "musiqa"), search("you tube dan musiqa qidir"))
        assertEquals(SearchRequest(SearchSite.YOUTUBE, "musiqa"), search("qidir yutubda musiqa"))
    }

    @Test
    fun webSearchIsDefault() {
        assertEquals(SearchRequest(SearchSite.WEB, "musiqa"), search("musiqa qidir"))
        assertEquals(SearchRequest(SearchSite.WEB, "ob-havo"), search("qidir ob-havo"))
        assertEquals(SearchRequest(SearchSite.WEB, "toshkent ob-havosini"), search("googledan toshkent ob-havosini izla"))
        assertEquals(SearchRequest(SearchSite.WEB, "dollar kursi"), search("internetdan dollar kursi topib ber"))
    }

    @Test
    fun videoWordWithoutSiteMeansYoutube() {
        assertEquals(SearchRequest(SearchSite.YOUTUBE, "oshpazlik"), search("oshpazlik videosini qidir"))
    }

    @Test
    fun mapsSearch() {
        assertEquals(
            SearchRequest(SearchSite.MAPS, "eng yaqin dorixonani"),
            search("xaritadan eng yaqin dorixonani qidir")
        )
        assertEquals(SearchRequest(SearchSite.MAPS, "chilonzor"), search("google maps da chilonzor ni qidir"))
    }

    @Test
    fun wakeWordIsNotPartOfQuery() {
        assertEquals(SearchRequest(SearchSite.WEB, "musiqa"), search("jarvis musiqa qidir"))
    }

    @Test
    fun nonSearchCommandsAreNotSearches() {
        assertNull(search("youtube och"))
        assertNull(search("telegramni och"))
        assertNull(search("vazifalarim"))
        assertNull(search("top 10 qo'shiq"))
    }

    @Test
    fun voiceIntentSearchComesAfterOtherModules() {
        // "qidirish" so'zi vazifa/xotira matnida bo'lsa, qidiruv emas
        assertEquals(VoiceIntent.TaskAdd("dori qidirish"), VoiceIntents.parse("vazifa qo'sh dori qidirish", false))
        assertEquals(
            VoiceIntent.MemoryAdd("alining telefonini qidirish"),
            VoiceIntents.parse("eslab qol alining telefonini qidirish", false)
        )
        assertEquals(
            VoiceIntent.Search(SearchSite.YOUTUBE, ""),
            VoiceIntents.parse("yutubdan video qidir", false)
        )
    }

    @Test
    fun followUpAnswerBecomesQuery() {
        assertEquals("kuchukcha", VoiceSearch.cleanQuery("kuchukcha videosi", SearchSite.YOUTUBE))
        assertEquals("kuchukcha", VoiceSearch.cleanQuery("kuchukcha", SearchSite.YOUTUBE))
        assertEquals("", VoiceSearch.cleanQuery("video", SearchSite.YOUTUBE))
        assertEquals("kuchukcha", VoiceSearch.cleanQuery("jarvis kuchukcha", SearchSite.WEB))
    }

    @Test
    fun cancelWords() {
        assertTrue(VoiceSearch.isCancel("bekor"))
        assertTrue(VoiceSearch.isCancel("bekor qil"))
        assertTrue(VoiceSearch.isCancel("kerak emas"))
        assertTrue(VoiceSearch.isCancel("to'xta"))
        assertTrue(VoiceSearch.isCancel("jarvis to'xta"))
        assertFalse(VoiceSearch.isCancel("kuchukcha"))
    }

    @Test
    fun aiActionLines() {
        assertEquals(AiAction.Search(SearchSite.YOUTUBE, "kuchukcha"), AiActions.parse("AMAL youtube: kuchukcha"))
        assertEquals(AiAction.Search(SearchSite.WEB, "ob-havo"), AiActions.parse("AMAL: google | ob-havo"))
        assertEquals(AiAction.Search(SearchSite.MAPS, "Chilonzor"), AiActions.parse("**AMAL xarita: Chilonzor**"))
        assertEquals(AiAction.OpenApp("Telegram"), AiActions.parse("AMAL ilova: Telegram"))
        assertEquals(AiAction.Search(SearchSite.YOUTUBE, "musiqa"), AiActions.parse("amal youtube - \"musiqa\""))
    }

    @Test
    fun aiActionDetection() {
        assertTrue(AiActions.looksLikeAction("AMAL youtube: kuchukcha"))
        assertTrue(AiActions.looksLikeAction("AMAL youtube:"))
        assertNull(AiActions.parse("AMAL youtube:"))
        // Oddiy javoblar amal emas
        assertFalse(AiActions.looksLikeAction("Toshkent O'zbekiston poytaxti"))
        assertFalse(AiActions.looksLikeAction("Amalga oshirish uchun vaqt kerak"))
        assertFalse(AiActions.looksLikeAction("Amal qilish kerak"))
        assertFalse(AiActions.looksLikeAction("Yana bir marta aniqroq ayting"))
        assertNull(AiActions.parse("Salom, yaxshimisiz"))
    }
}
