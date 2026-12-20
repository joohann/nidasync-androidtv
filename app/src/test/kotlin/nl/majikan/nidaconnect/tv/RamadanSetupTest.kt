package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.AlertPlanner
import nl.majikan.nidaconnect.tv.domain.HijriDate
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.RamadanSettings
import nl.majikan.nidaconnect.tv.domain.RamadanSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

class RamadanSetupTest {
    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2027, 2, d, h, m, 0, 0, zone)
    private fun day(d: Int, hijriDay: Int, hijriMonth: Int) = PrayerDay(
        at(d, 0).toLocalDate(),
        Prayer.entries.associateWith { p -> if (p == Prayer.FAJR) at(d, 6, 15) else if (p == Prayer.MAGHRIB) at(d, 17, 40) else at(d, 12) },
        at(d, 6, 5), HijriDate(hijriDay, hijriMonth, 1448, 30, null),
    )
    private val shaban29 = day(7, 29, 8)
    private val ramadan1 = day(8, 1, 9)
    private val ramadan2 = day(9, 2, 9)

    @Test fun `due from Maghrib on the day before Ramadan until the end of the first day, once`() {
        assertFalse(RamadanSetup.isDue(at(7, 15), shaban29, ramadan1, null, 0))
        assertTrue(RamadanSetup.isDue(at(7, 18), shaban29, ramadan1, null, 0))
        assertTrue(RamadanSetup.isDue(at(8, 14), ramadan1, ramadan2, null, 0))
        assertFalse(RamadanSetup.isDue(at(9, 14), ramadan2, null, null, 0))
        assertFalse(RamadanSetup.isDue(at(7, 18), shaban29, ramadan1, null, 1448))
        // With Home Assistant tomorrow is only estimated (no hijri date): the Ramadan start date decides.
        assertTrue(RamadanSetup.isDue(at(7, 18), shaban29, null, at(8, 0).toLocalDate(), 0))
    }

    @Test fun `tarhim before Fajr in Ramadan only, when chosen`() {
        val planner = AlertPlanner(Duration.ofMinutes(2))
        val pre = PreAdhan(0, false, 0, emptySet())
        val chosen = RamadanSettings(suhoorMinutes = 0, tarhimMinutes = 15)
        val tarhim = planner.plan(ramadan1, null, pre, chosen).filter { it.kind == AlertKind.TARHIM }
        assertEquals(listOf(at(8, 6, 0)), tarhim.map { it.at })
        assertTrue(planner.plan(shaban29, null, pre, chosen).none { it.kind == AlertKind.TARHIM })
        assertTrue(planner.plan(ramadan1, null, pre, RamadanSettings()).none { it.kind == AlertKind.TARHIM })
    }
}
