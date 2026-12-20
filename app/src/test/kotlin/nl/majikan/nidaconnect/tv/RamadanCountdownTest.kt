package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.HijriDate
import nl.majikan.nidaconnect.tv.domain.RamadanCountdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RamadanCountdownTest {
    private val start = LocalDate.of(2027, 2, 8)

    @Test fun `shows from the limit until the day before Ramadan`() {
        assertEquals(50, RamadanCountdown.daysLeft(LocalDate.of(2026, 12, 20), start, 90))
        assertEquals(90, RamadanCountdown.daysLeft(start.minusDays(90), start, 90))
        assertNull(RamadanCountdown.daysLeft(start.minusDays(91), start, 90))
        assertEquals(1, RamadanCountdown.daysLeft(start.minusDays(1), start, 90))
        assertNull(RamadanCountdown.daysLeft(start, start, 90))
        assertNull(RamadanCountdown.daysLeft(LocalDate.of(2026, 12, 20), null, 90))
    }

    @Test fun `the next Ramadan is this hijri year before it, next year after it`() {
        assertEquals(1448, RamadanCountdown.targetYear(HijriDate(11, 7, 1448, null, null)))
        assertEquals(1449, RamadanCountdown.targetYear(HijriDate(2, 10, 1448, null, null)))
        assertNull(RamadanCountdown.targetYear(HijriDate(14, 9, 1448, null, null)))
    }

    @Test fun `settings out of range fall back to 90`() {
        assertEquals(60, RamadanCountdown.limit(60))
        assertEquals(60, RamadanCountdown.limit("60"))
        assertEquals(90, RamadanCountdown.limit(null))
        assertEquals(90, RamadanCountdown.limit(400))
    }
}
