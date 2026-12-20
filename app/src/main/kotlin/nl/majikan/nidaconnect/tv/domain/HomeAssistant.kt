package nl.majikan.nidaconnect.tv.domain

import java.time.OffsetDateTime
import java.time.ZoneId

/** Where the prayer times come from: Nida in Home Assistant, or the app on its own. */
enum class PrayerSource { HOME_ASSISTANT, STANDALONE }

/**
 * How the app signs in to Home Assistant. Only Home Assistant's own login page (OAuth with PKCE) is offered
 * on the TV: a long-lived token would have to travel over the network in plain text to get here.
 */
data class HaCredential(val server: String, val refreshToken: String, val clientId: String)

/** The minutes before the adhan, as set in Nida (or the app's defaults when standalone). Value object. */
data class PreAdhan(
    val firstMinutes: Int,
    val secondEnabled: Boolean,
    val secondMinutes: Int,
    /** The prayers that get a pre-adhan (standalone; Nida in Home Assistant keeps its own list). */
    val prayers: Set<Prayer> = Prayer.entries.toSet(),
) {
    val secondEffective: Int get() = if (secondEnabled) secondMinutes else 0

    fun appliesTo(prayer: Prayer): Boolean = prayer in prayers

    companion object {
        /** From `nida/get_settings`; the same keys and defaults as the Mac app. */
        fun fromNidaOptions(o: Map<String, Any?>): PreAdhan {
            fun int(key: String, fallback: Int) = (o[key] as? Number)?.toInt() ?: (o[key] as? String)?.toIntOrNull() ?: fallback
            return PreAdhan(int("pre_adhan_minutes", 25), o["pre_adhan_two_enabled"] as? Boolean ?: false, int("pre_adhan_minutes_2", 10))
        }
    }
}

/** A Home Assistant found on the network. Value object. */
data class DiscoveredServer(val name: String, val url: String)

/** Entity ids of Nida's sensors in one Home Assistant, and its config entry. Value object. */
data class NidaEntities(
    val prayers: Map<Prayer, String> = emptyMap(),
    val imsak: String? = null,
    val hijriDate: String? = null,
    val entryId: String? = null,
) {
    val isComplete: Boolean get() = prayers.size == Prayer.entries.size
    val all: List<String> get() = prayers.values + listOfNotNull(imsak, hijriDate)

    /** Today's prayer day from the sensor states (ISO timestamps; hijri date as "DD-MM-YYYY"). */
    fun day(states: Map<String, String>, zone: ZoneId): PrayerDay? {
        fun time(id: String?) = id?.let(states::get)?.let(::parseTimestamp)?.atZoneSameInstant(zone)
        val times = prayers.mapNotNull { (p, id) -> time(id)?.let { p to it } }.toMap()
        if (times.size != Prayer.entries.size) return null
        val hijri = hijriDate?.let(states::get)?.split('-')?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 3 }?.let { (d, m, y) -> HijriDate(d, m, y, monthDays = null, holiday = null) }
        val date = times.getValue(Prayer.DHUHR).toLocalDate()
        return PrayerDay(date, times, time(imsak), hijri)
    }

    companion object {
        private val SUFFIXES = Prayer.entries.associateBy { it.name.lowercase() }

        /** From `config/entity_registry/list`: Nida's unique ids are "<entry_id>_<suffix>". First Nida only. */
        fun fromRegistry(registry: List<Map<String, Any?>>, domain: String): NidaEntities {
            var entry: String? = null
            val prayers = mutableMapOf<Prayer, String>()
            var imsak: String? = null
            var hijri: String? = null
            for (e in registry) {
                if (e["platform"] != domain) continue
                val id = e["entity_id"] as? String ?: continue
                val unique = e["unique_id"] as? String ?: continue
                val entryId = e["config_entry_id"] as? String ?: continue
                if (!id.startsWith("sensor.") || !unique.startsWith(entryId + "_")) continue
                if (entry == null) entry = entryId
                if (entryId != entry) continue
                when (val suffix = unique.removePrefix(entryId + "_")) {
                    "imsak" -> imsak = id
                    "hijri_date" -> hijri = id
                    else -> SUFFIXES[suffix]?.let { prayers[it] = id }
                }
            }
            return NidaEntities(prayers, imsak, hijri, entry)
        }

        /** Nida's default entity ids, for users who may not read the entity registry. */
        fun defaults(domain: String, entryId: String?) = NidaEntities(
            Prayer.entries.associateWith { "sensor.${domain}_${it.name.lowercase()}" },
            "sensor.${domain}_imsak", "sensor.${domain}_hijri_date", entryId,
        )

        fun parseTimestamp(s: String): OffsetDateTime? = runCatching { OffsetDateTime.parse(s) }.getOrNull()
    }
}

/** Nida only knows today; until it updates after midnight, tomorrow is estimated as today plus a day. */
fun PrayerDay.estimateNext(): PrayerDay = copy(
    date = date.plusDays(1),
    times = times.mapValues { it.value.plusDays(1) },
    imsak = imsak?.plusDays(1),
    hijri = null,
)
