package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.data.PhoneLogin
import nl.majikan.nidaconnect.tv.domain.NidaEntities
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.estimateNext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HomeAssistantTest {
    private val zone = ZoneId.of("Europe/Amsterdam")

    private fun entry(entity: String, suffix: String, entry: String = "abc", platform: String = "nida") =
        mapOf("platform" to platform, "entity_id" to entity, "unique_id" to "${entry}_$suffix", "config_entry_id" to entry)

    @Test fun `finds renamed sensors through the registry, first nida only`() {
        val registry = Prayer.entries.map { entry("sensor.gebed_${it.name.lowercase()}", it.name.lowercase()) } +
            entry("sensor.my_imsak", "imsak") + entry("sensor.hijri", "hijri_date") +
            entry("sensor.other_fajr", "fajr", entry = "zzz") + entry("sensor.x", "fajr", platform = "other")
        val e = NidaEntities.fromRegistry(registry, "nida")
        assertTrue(e.isComplete)
        assertEquals("abc", e.entryId)
        assertEquals("sensor.gebed_fajr", e.prayers[Prayer.FAJR])
        assertEquals("sensor.my_imsak", e.imsak)
        assertEquals("sensor.hijri", e.hijriDate)
    }

    @Test fun `defaults follow nida's entity ids`() {
        val e = NidaEntities.defaults("nida", null)
        assertEquals("sensor.nida_isha", e.prayers[Prayer.ISHA])
        assertEquals("sensor.nida_imsak", e.imsak)
    }

    @Test fun `builds today from sensor states, and estimates tomorrow`() {
        val e = NidaEntities.defaults("nida", "abc")
        val states = mapOf(
            "sensor.nida_fajr" to "2027-02-21T04:51:00+00:00",
            "sensor.nida_dhuhr" to "2027-02-21T11:54:00+00:00",
            "sensor.nida_asr" to "2027-02-21T14:29:00+00:00",
            "sensor.nida_maghrib" to "2027-02-21T17:04:00+00:00",
            "sensor.nida_isha" to "2027-02-21T18:51:00.000+00:00",
            "sensor.nida_imsak" to "2027-02-21T04:41:00+00:00",
            "sensor.nida_hijri_date" to "14-09-1448",
        )
        val day = e.day(states, zone)!!
        assertEquals(LocalDate.of(2027, 2, 21), day.date)
        assertEquals(18, day.times.getValue(Prayer.MAGHRIB).hour)
        assertEquals(5, day.imsak!!.hour)
        assertTrue(day.hijri!!.isRamadan)
        assertNull(day.hijri!!.monthDays)
        val next = day.estimateNext()
        assertEquals(LocalDate.of(2027, 2, 22), next.date)
        assertNull(next.hijri)
        assertNull(e.day(states - "sensor.nida_asr", zone))
    }

    @Test fun `pre-adhan settings from nida's options`() {
        assertEquals(PreAdhan(15, true, 5),
            PreAdhan.fromNidaOptions(mapOf("pre_adhan_minutes" to 15, "pre_adhan_two_enabled" to true, "pre_adhan_minutes_2" to "5")))
        val defaults = PreAdhan.fromNidaOptions(emptyMap())
        assertEquals(25, defaults.firstMinutes)
        assertFalse(defaults.secondEnabled)
        assertEquals(0, defaults.secondEffective)
    }

    @Test fun `callback query and pkce challenge`() {
        assertEquals(mapOf("code" to "a b", "state" to "x/y"), PhoneLogin.parseQuery("code=a+b&state=x%2Fy"))
        // RFC 7636, appendix B.
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            PhoneLogin.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
    }
}
