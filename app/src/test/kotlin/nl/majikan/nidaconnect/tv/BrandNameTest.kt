package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.ui.BrandName
import org.junit.Assert.assertEquals
import org.junit.Test

class BrandNameTest {
    private val brand = BrandName("nidāsync", "sync")

    @Test fun raisesTheEndOfEveryOccurrence() {
        val text = brand.annotate("Welcome to nidāsync. nidāsync · Version 1.7.0")
        assertEquals("Welcome to nidāsync. nidāsync · Version 1.7.0", text.text)
        val raised = text.spanStyles.map { text.text.substring(it.start, it.end) }
        assertEquals(listOf("sync", "sync"), raised)
    }

    @Test fun leavesOtherTextAlone() {
        assertEquals(0, brand.annotate("Prayer times").spanStyles.size)
        assertEquals(0, BrandName("nidāsync", "").annotate("nidāsync").spanStyles.size)
    }

    @Test fun writesSupInHtml() {
        assertEquals("Open nidā<sup>sync</sup> &amp; more", brand.html("Open nidāsync &amp; more"))
    }
}
