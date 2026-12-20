package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.HijriDate
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.TvWakePlan
import nl.majikan.nidaconnect.tv.domain.WakeTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TvWakeTest {
    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2027, 2, d, h, m, 0, 0, zone)
    private fun day(d: Int, hijriMonth: Int?) = PrayerDay(
        at(d, 0).toLocalDate(), Prayer.entries.associateWith { at(d, 12) }, at(d, 6, 5),
        hijriMonth?.let { HijriDate(d, it, 1448, 30, null) },
    )

    @Test fun `wakes before tomorrow's imsak in Ramadan, before today's when still ahead, never outside`() {
        assertEquals(at(9, 5, 35), TvWakePlan.next(at(8, 22), day(8, 9), day(9, 9), 30))
        assertEquals(at(8, 5, 35), TvWakePlan.next(at(8, 3), day(8, 9), day(9, 9), 30))
        assertNull(TvWakePlan.next(at(8, 22), day(8, 9), day(9, 9), 0))
        assertNull(TvWakePlan.next(at(8, 22), day(8, 7), day(9, 7), 30))
        // The night before the first day: tomorrow is Ramadan, today not.
        assertEquals(at(9, 5, 35), TvWakePlan.next(at(8, 22), day(8, 8), day(9, 9), 30))
        // Tomorrow only estimated (no hijri date): counts as Ramadan when today is.
        assertEquals(at(9, 5, 35), TvWakePlan.next(at(8, 22), day(8, 9), day(9, null), 30))
    }

    @Test fun `a late alarm means the TV slept through it`() {
        assertEquals(WakeTestResult.FAILED, WakeTestResult.judge(180_000, screenWasOn = true, screenOnAfter = true))
        // Seen on a Philips: the alarm came 29 s late, when Wake-on-LAN woke the TV, and the screen was on by then.
        assertEquals(WakeTestResult.FAILED, WakeTestResult.judge(29_000, screenWasOn = true, screenOnAfter = true))
        assertEquals(WakeTestResult.SCREEN_WAS_ON, WakeTestResult.judge(2_000, screenWasOn = true, screenOnAfter = true))
        assertEquals(WakeTestResult.WORKS, WakeTestResult.judge(2_000, screenWasOn = false, screenOnAfter = true))
        assertEquals(WakeTestResult.FAILED, WakeTestResult.judge(2_000, screenWasOn = false, screenOnAfter = false))
    }
}
