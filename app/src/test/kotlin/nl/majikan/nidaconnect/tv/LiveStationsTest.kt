package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.LiveGroup
import nl.majikan.nidaconnect.tv.domain.LiveRecitationSettings
import nl.majikan.nidaconnect.tv.domain.LiveStation
import nl.majikan.nidaconnect.tv.domain.LiveStations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveStationsTest {
    private val liveTv = """{"livetv":[{"id":3,"name":"Quran channel","url":"https://win.holol.com/live/quran/playlist.m3u8"},
        {"id":4,"name":"Sunna channel","url":"https://win.holol.com/live/sunnah/playlist.m3u8"},
        {"id":9,"name":"Other","url":"https://example.org/x.m3u8"}]}"""
    /** The real English list from mp3quran.net (December 2026). */
    private val real = javaClass.getResource("/mp3quran-radios-eng.json")!!.readText()
    private val radios = LiveStations.parseRadios(real)
    private val all = LiveStations.parseBroadcasts(liveTv, 3, 4) + radios
    private fun byId(id: Int) = radios.first { it.id == "radio:$id" }
    private val defaults = setOf("mishary_alafasi", "abdulbasit_abdulsamad_mojawwad", "abdulrahman_alsudaes")

    @Test fun `Makkah and Madinah come from their channel numbers`() {
        val b = LiveStations.parseBroadcasts(liveTv, 3, 4)
        assertEquals(listOf(LiveStations.MAKKAH, LiveStations.MADINAH), b.map { it.id })
        assertTrue(b.all { it.isBroadcast && it.name == null })
    }

    @Test fun `names lose Radio and dashes`() {
        assertEquals("Mishary Alafasi", LiveStations.shortName("Radio Mishary Alafasi"))
        assertEquals("Main Radio", LiveStations.shortName("-Main Radio-"))
        assertEquals("Abdullah Al-Mousa", LiveStations.shortName("Abdullah Al-Mousa - Radio"))
        assertEquals("Mahmoud Ali Albanna", LiveStations.shortName("Radio Mahmoud Ali  Albanna"))
    }

    @Test fun `every radio of the real list lands in a group`() {
        assertEquals(178, radios.size)
        val count = radios.groupingBy { it.group }.eachCount()
        assertEquals(7, count[LiveGroup.MIX])   // with "Verses of serenity"
        assertTrue(count.getValue(LiveGroup.RECITER) > 120)
        assertTrue(count.getValue(LiveGroup.TRANSLATION) >= 20)
        assertTrue(count.getValue(LiveGroup.OTHER) in 15..25)
    }

    @Test fun `translations know their language and reciter`() {
        val german = byId(109042)
        assertEquals(LiveGroup.TRANSLATION, german.group)
        assertEquals("German", german.translation)
        assertNull(german.name)
        val basfar = byId(109047)
        assertEquals("English", basfar.translation)
        assertEquals("Abdullah Basfar", basfar.name)
        assertEquals("Hausa", byId(109062).translation)
    }

    @Test fun `talks and hadith are other, mixes are mixes`() {
        assertEquals(LiveGroup.OTHER, byId(113).group)      // General Fatwa Radio
        assertEquals(LiveGroup.OTHER, byId(109067).group)   // Sahih al-Bukhari
        assertEquals(LiveGroup.OTHER, byId(109073).group)   // Arabic-only title
        assertEquals(LiveGroup.MIX, byId(108).group)        // -Main Radio-
        assertEquals(LiveGroup.RECITER, byId(21).group)     // Sayeed Ramadan: a reciter
    }

    @Test fun `a reciter's radios with the same name get their variant`() {
        assertEquals(null, byId(32).variant)
        assertEquals("mujawwad", byId(30).variant)
        assertEquals("warsh", byId(31).variant)
        assertEquals("qalun", byId(47).variant)
        assertNull(byId(79).variant)                        // Mishary Alafasi: one radio
    }

    @Test fun `by default Makkah, Madinah, the chosen reciters and translations in the app's language`() {
        val de = LiveStations.defaultSelection(all, "de", defaults)
        assertTrue(LiveStations.MAKKAH in de && LiveStations.MADINAH in de)
        assertTrue("radio:79" in de && "radio:30" in de && "radio:33" in de)
        assertFalse("radio:32" in de)
        assertTrue("radio:109042" in de)
        val nl = LiveStations.defaultSelection(all, "nl", defaults)
        assertTrue(nl.none { id -> all.first { it.id == id }.group == LiveGroup.TRANSLATION })
    }

    @Test fun `left and right go through the chosen ones only, Makkah and Madinah when none`() {
        val rotation = LiveStations.rotation(all, setOf("radio:79", LiveStations.MADINAH))
        assertEquals(listOf(LiveStations.MADINAH, "radio:79"), rotation.map { it.id })
        assertEquals(listOf(LiveStations.MAKKAH, LiveStations.MADINAH), LiveStations.rotation(all, emptySet()).map { it.id })
        assertEquals("radio:79", LiveStations.current("radio:79", rotation))
        assertEquals(LiveStations.MADINAH, LiveStations.current("radio:5", rotation))
    }

    @Test fun `offline the chosen station stays`() {
        assertEquals("radio:5", LiveStations.current("radio:5", emptyList<LiveStation>()))
        assertEquals(LiveStations.MAKKAH, LiveStations.current(null, emptyList<LiveStation>()))
    }

    @Test fun `only known id shapes are kept`() {
        assertTrue(LiveStations.isSafeId("makkah"))
        assertTrue(LiveStations.isSafeId("radio:123"))
        assertFalse(LiveStations.isSafeId("radio:abc"))
        assertFalse(LiveStations.isSafeId("../x"))
    }

    @Test fun `in Arabic the reciters keep their Arabic name`() {
        val ar = """{"radios":[{"id":79,"name":"إذاعة مشاري العفاسي","url":"https://backup.qurango.net/radio/mishary_alafasi"}]}"""
        val list = LiveStations.parseRadios(real, LiveStations.names(ar))
        assertEquals("إذاعة مشاري العفاسي", list.first { it.id == "radio:79" }.name)
        assertEquals(LiveGroup.RECITER, list.first { it.id == "radio:79" }.group)
    }

    @Test fun `off by default, quiet under cards, nothing chosen yet`() {
        val s = LiveRecitationSettings()
        assertFalse(s.enabled)
        assertTrue(s.pauseForCards)
        assertFalse(s.inScreensaver)
        assertNull(s.selected)
        assertTrue(s.autoStart)
        assertTrue(s.volume in LiveRecitationSettings.VOLUME_STEPS)
    }
}
