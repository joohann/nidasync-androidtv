package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.data.AladhanSource
import nl.majikan.nidaconnect.tv.domain.Phase
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.PrayerSchedule
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PrayerScheduleTest {
    private val schedule = PrayerSchedule(prayerLabelMinutes = 10)
    private val pre = PreAdhan(firstMinutes = 25, secondEnabled = true, secondMinutes = 10)
    private val date = LocalDate.of(2027, 2, 21)
    private val zone = ZoneId.of("Europe/Amsterdam")

    /** A real Aladhan answer: Amsterdam, 14 Ramadan 1448, Muslim World League. */
    private val ramadanDay: PrayerDay = AladhanSource.parse(
        JSONObject(javaClass.classLoader!!.getResource("aladhan-ramadan.json")!!.readText()), date,
    )

    private fun at(h: Int, m: Int) = ZonedDateTime.of(date.atTime(h, m), zone)

    @Test fun `parses times, imsak and the hijri date`() {
        assertTrue(ramadanDay.isComplete)
        assertEquals(at(5, 41), ramadanDay.imsak)
        assertEquals(at(18, 4), ramadanDay.times[Prayer.MAGHRIB])
        val h = ramadanDay.hijri!!
        assertEquals(listOf(14, 9, 1448, 29), listOf(h.day, h.month, h.year, h.monthDays))
    }

    @Test fun `next prayer and phases`() {
        val maghrib = ramadanDay.times.getValue(Prayer.MAGHRIB)
        assertEquals(Phase.NORMAL, schedule.upcoming(maghrib.minusMinutes(40), ramadanDay, null, pre)!!.phase)
        assertEquals(Phase.PRE_ADHAN_1, schedule.upcoming(maghrib.minusMinutes(20), ramadanDay, null, pre)!!.phase)
        assertEquals(Phase.PRE_ADHAN_2, schedule.upcoming(maghrib.minusMinutes(5), ramadanDay, null, pre)!!.phase)
        val after = schedule.upcoming(maghrib.plusMinutes(2), ramadanDay, null, pre)!!
        assertEquals(Prayer.ISHA, after.prayer)
        assertEquals(Phase.AT_PRAYER, after.phase)
        assertEquals(Prayer.MAGHRIB, after.current)
    }

    @Test fun `after isha the next prayer is tomorrow's fajr`() {
        val tomorrow = ramadanDay.copy(
            date = date.plusDays(1),
            times = ramadanDay.times.mapValues { it.value.plusDays(1) },
            imsak = ramadanDay.imsak!!.plusDays(1),
        )
        val next = schedule.upcoming(at(23, 0), ramadanDay, tomorrow, pre)!!
        assertEquals(Prayer.FAJR, next.prayer)
        assertEquals(date.plusDays(1), next.at.toLocalDate())
        assertNull(schedule.upcoming(at(23, 0), ramadanDay, null, pre))
    }

    @Test fun `ramadan counts down to iftar while fasting, to Fajr otherwise`() {
        val fasting = schedule.ramadan(at(17, 26), ramadanDay, null)!!
        assertTrue(fasting.nextIsIftar)
        assertEquals(Duration.ofMinutes(38), fasting.untilNext)
        assertEquals(14, fasting.day)
        assertEquals(29, fasting.monthDays)
        val night = schedule.ramadan(at(4, 0), ramadanDay, null)!!
        assertFalse(night.nextIsIftar)
        assertNotNull(night.untilNext)
    }

    @Test fun `no ramadan bar outside ramadan`() {
        val rajab = ramadanDay.copy(hijri = ramadanDay.hijri!!.copy(month = 7))
        assertNull(schedule.ramadan(at(12, 0), rajab, null))
    }

    @Test fun `light dashboard from an hour after fajr until maghrib`() {
        val fajr = ramadanDay.times.getValue(Prayer.FAJR)
        val maghrib = ramadanDay.times.getValue(Prayer.MAGHRIB)
        assertFalse(schedule.isDaylight(fajr.plusMinutes(59), ramadanDay))
        assertTrue(schedule.isDaylight(fajr.plusMinutes(60), ramadanDay))
        assertTrue(schedule.isDaylight(maghrib.minusMinutes(1), ramadanDay))
        assertFalse(schedule.isDaylight(maghrib, ramadanDay))
    }

    @Test fun `ramadan bar runs from Fajr to iftar, and through the night to Fajr, not imsak`() {
        val fajrAt = ramadanDay.times.getValue(Prayer.FAJR)
        val iftar = ramadanDay.times.getValue(Prayer.MAGHRIB)
        val half = fajrAt.plusSeconds(java.time.Duration.between(fajrAt, iftar).seconds / 2)
        val fasting = schedule.ramadan(half, ramadanDay, null)!!
        assertEquals(fajrAt, fasting.from)
        assertEquals(iftar, fasting.next)
        assertEquals(0.5f, fasting.progress(half)!!, 0.001f)
        val night = schedule.ramadan(at(4, 0), ramadanDay, null)!!
        assertEquals(iftar.minusDays(1), night.from)
        assertEquals(fajrAt, night.next)
        assertTrue(night.progress(at(4, 0))!! in 0.8f..1f)
    }
}
