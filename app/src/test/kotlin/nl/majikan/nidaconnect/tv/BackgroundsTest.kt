package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.BackgroundCatalogParser
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundsTest {
    private val sha = "b".repeat(64)
    private fun item(id: String, type: String, url: String = "https://nida.majikan.nl/backgrounds/$id.jpg", thumb: String = "https://nida.majikan.nl/backgrounds/${id}_thumb.jpg", credit: String = "") =
        """{"id":"$id","label":"L $id","type":"$type","url":"$url","thumbUrl":"$thumb","sha256":"$sha","credit":"$credit"}"""

    @Test fun `only safe pictures on the library's host are taken, a foreign thumbnail is dropped`() {
        val json = """{"items":[${item("a", "always", credit = "Al-Jabbar")},${item("b", "night", url = "https://evil.example/b.jpg")},
            ${item("c", "day", thumb = "https://evil.example/c.jpg")},${item("d", "weird")}]}"""
        val list = BackgroundCatalogParser.parse(json, "nida.majikan.nl")
        assertEquals(listOf("a", "c"), list.map { it.id })
        assertEquals("Al-Jabbar", list[0].credit)
        assertNull(list[1].thumbUrl)
    }

    @Test fun `always fits both slots, night only the evening`() {
        val list = BackgroundCatalogParser.parse("""{"items":[${item("a", "always")},${item("n", "night")},${item("d", "day")}]}""", "nida.majikan.nl")
        assertTrue(list[0].fits(BackgroundSlot.DAY) && list[0].fits(BackgroundSlot.EVENING))
        assertFalse(list[1].fits(BackgroundSlot.DAY))
        assertTrue(list[2].fits(BackgroundSlot.DAY))
    }
}
