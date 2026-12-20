package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.SoundCatalogParser
import nl.majikan.nidaconnect.tv.domain.SoundKind
import nl.majikan.nidaconnect.tv.domain.SoundSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class SoundsTest {
    private val sha = "a".repeat(64)

    @Test fun `only https sounds on the library's host with a checksum are taken`() {
        val json = """{"items":[
            {"id":"adhan_day_x","label":"X","type":"day","url":"https://nida.majikan.nl/sounds/adhan/x.mp3","sha256":"$sha"},
            {"id":"adhan_day_y","label":"Y","type":"day","url":"http://nida.majikan.nl/sounds/adhan/y.mp3","sha256":"$sha"},
            {"id":"adhan_day_z","label":"Z","type":"day","url":"https://elsewhere.example/z.mp3","sha256":"$sha"},
            {"id":"../evil","label":"E","type":"jingle","url":"https://nida.majikan.nl/e.mp3","sha256":"$sha"},
            {"id":"jingle_a","label":"A","type":"jingle","url":"https://nida.majikan.nl/a.mp3","sha256":"short"}
        ]}"""
        val sounds = SoundCatalogParser.parse(json, "nida.majikan.nl")
        assertEquals(listOf("adhan_day_x"), sounds.map { it.id })
        assertEquals(SoundKind.DAY, sounds.single().kind)
    }

    @Test fun `the voiced jingle follows the language, english when it has no voice`() {
        val s = SoundSettings(true, "a", "f", SoundSettings.LANGUAGE_JINGLE, 60)
        assertEquals("jingle_nida_nl", s.idFor(SoundKind.JINGLE, "nl"))
        assertEquals("jingle_nida_en", s.idFor(SoundKind.JINGLE, "ja"))
        assertEquals("f", s.idFor(SoundKind.FAJR, "nl"))
    }
}
