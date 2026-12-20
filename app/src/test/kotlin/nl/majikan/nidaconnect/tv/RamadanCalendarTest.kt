package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.HijriDate
import nl.majikan.nidaconnect.tv.domain.RamadanCalendar
import nl.majikan.nidaconnect.tv.domain.RamadanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class RamadanCalendarTest {
    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun at(h: Int) = ZonedDateTime.of(2027, 3, 4, h, 0, 0, 0, zone)
    private fun status(day: Int, fasting: Boolean) =
        RamadanStatus(day, 30, fajr = at(5), iftar = at(18), nextIsIftar = fasting, untilNext = null)

    @Test fun `the night after iftar belongs to the next day, before imsak to the same day, none while fasting`() {
        assertEquals(27, RamadanCalendar.night(status(26, fasting = false), at(22)))
        assertEquals(26, RamadanCalendar.night(status(26, fasting = false), at(3)))
        assertNull(RamadanCalendar.night(status(26, fasting = true), at(12)))
        assertNull(RamadanCalendar.night(status(30, fasting = false), at(22)))
    }

    @Test fun `odd nights of the last ten, how many are left, duas in turn and Eid`() {
        assertTrue(RamadanCalendar.isQadrNight(21))
        assertTrue(RamadanCalendar.isQadrNight(27))
        assertFalse(RamadanCalendar.isQadrNight(19))
        assertFalse(RamadanCalendar.isQadrNight(22))
        assertEquals(1, RamadanCalendar.qadrNightsLeft(27, 30))
        assertEquals(0, RamadanCalendar.qadrNightsLeft(29, 30))
        assertEquals(listOf(1, 2, 3, 1), (1..4).map(RamadanCalendar::duaOfDay))
        assertTrue(RamadanCalendar.isEid(HijriDate(1, 10, 1448, 29, null)))
        assertFalse(RamadanCalendar.isEid(HijriDate(2, 10, 1448, 29, null)))
    }
}
