package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.data.AladhanSource
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.AlertPlanner
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.RamadanSettings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AlertPlannerTest {
    private val planner = AlertPlanner(lateTolerance = Duration.ofMinutes(2))
    private val pre = PreAdhan(firstMinutes = 25, secondEnabled = true, secondMinutes = 10)
    private val date = LocalDate.of(2027, 2, 21)
    private val zone = ZoneId.of("Europe/Amsterdam")

    /** Amsterdam, 14 Ramadan 1448: imsak 05:41, Maghrib 18:04. */
    private val ramadanDay: PrayerDay = AladhanSource.parse(
        JSONObject(javaClass.classLoader!!.getResource("aladhan-ramadan.json")!!.readText()), date,
    )
    private val ordinaryDay = ramadanDay.copy(hijri = ramadanDay.hijri!!.copy(month = 8))

    private fun at(h: Int, m: Int) = ZonedDateTime.of(date.atTime(h, m), zone)

    @Test fun `every prayer gets two pre-adhan cards and one at the time`() {
        val cards = planner.plan(ordinaryDay, null, pre)
        assertEquals(15, cards.size)
        val maghrib = cards.filter { it.prayer == Prayer.MAGHRIB }
        assertEquals(listOf(at(17, 39), at(17, 54), at(18, 4)), maghrib.map { it.at })
        assertEquals(listOf(25, 10, null), maghrib.map { it.minutes })
        assertTrue(cards.none { it.kind == AlertKind.IFTAR || it.kind == AlertKind.IMSAK })
    }

    @Test fun `in Ramadan maghrib is iftar and imsak has its own card`() {
        val cards = planner.plan(ramadanDay, null, pre)
        assertEquals(AlertKind.IFTAR, cards.single { it.at == at(18, 4) }.kind)
        assertEquals(at(5, 41), cards.single { it.kind == AlertKind.IMSAK }.at)
    }

    @Test fun `second pre-adhan off means one card before the prayer`() {
        val cards = planner.plan(ordinaryDay, null, pre.copy(secondEnabled = false))
        assertEquals(1, cards.count { it.prayer == Prayer.ISHA && it.kind == AlertKind.PRE_ADHAN })
    }

    @Test fun `next skips shown and stale cards but allows a short delay`() {
        val cards = planner.plan(ordinaryDay, null, pre)
        val maghrib = cards.single { it.prayer == Prayer.MAGHRIB && it.kind == AlertKind.PRAYER }
        // One minute late: still shown.
        assertEquals(maghrib, planner.next(at(18, 5), cards, setOf(cards.first { it.at == at(17, 54) }.key)))
        // Already shown: the next one is Isha's first pre-adhan.
        assertEquals(Prayer.ISHA, planner.next(at(18, 5), cards, setOf(maghrib.key))?.prayer)
        // Ten minutes late: skipped.
        assertEquals(Prayer.ISHA, planner.next(at(18, 14), cards, emptySet())?.prayer)
        assertNull(planner.next(at(23, 59), cards, emptySet()))
    }

    @Test fun `tomorrow's cards follow today's`() {
        val tomorrow = ordinaryDay.copy(date = date.plusDays(1), times = ordinaryDay.times.mapValues { it.value.plusDays(1) })
        val cards = planner.plan(ordinaryDay, tomorrow, pre)
        assertEquals(30, cards.size)
        assertEquals(cards.sortedBy { it.at }, cards)
    }

    @Test fun `no pre-adhan for a prayer that is turned off`() {
        val onlyFajr = pre.copy(prayers = setOf(Prayer.FAJR))
        val cards = planner.plan(ramadanDay, null, onlyFajr).filter { it.kind == AlertKind.PRE_ADHAN }
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.all { it.prayer == Prayer.FAJR })
    }

    @Test fun `in Ramadan a suhoor reminder comes before imsak, and none when it is off or outside Ramadan`() {
        val suhoor = planner.plan(ramadanDay, null, pre, RamadanSettings(suhoorMinutes = 30)).filter { it.kind == AlertKind.SUHOOR }
        assertEquals(listOf(at(5, 11)), suhoor.map { it.at })
        assertEquals(30, suhoor.single().minutes)
        assertTrue(planner.plan(ramadanDay, null, pre, RamadanSettings(suhoorMinutes = 0)).none { it.kind == AlertKind.SUHOOR })
        assertTrue(planner.plan(ordinaryDay, null, pre, RamadanSettings(suhoorMinutes = 30)).none { it.kind == AlertKind.SUHOOR })
    }

    @Test fun `imsak and the iftar card follow the Ramadan choices`() {
        val off = planner.plan(ramadanDay, null, pre, RamadanSettings(imsakAlert = false, iftarCard = false))
        assertTrue(off.none { it.kind == AlertKind.IMSAK || it.kind == AlertKind.IFTAR })
        assertEquals(AlertKind.PRAYER, off.single { it.prayer == Prayer.MAGHRIB && it.kind != AlertKind.PRE_ADHAN }.kind)
    }
}
