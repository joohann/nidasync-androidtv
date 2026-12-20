package nl.majikan.nidaconnect.tv.domain

import java.time.Duration
import java.time.ZonedDateTime

/** How close the next prayer is; the screen colours follow it, like the menu bar on the Mac. */
enum class Phase { NORMAL, PRE_ADHAN_1, PRE_ADHAN_2, AT_PRAYER }

/** The next prayer, or the one that has just begun. Value object. */
data class Upcoming(val prayer: Prayer, val at: ZonedDateTime, val remaining: Duration, val phase: Phase, val current: Prayer?)

/**
 * Ramadan for today: which day, and the next of Fajr or iftar. The fast runs from Fajr to Maghrib; imsak is only the
 * warning before Fajr (its own notification and the suhoor reminder), so the countdown and the bar use Fajr. Value object.
 */
data class RamadanStatus(
    val day: Int,
    val monthDays: Int?,
    val fajr: ZonedDateTime?,
    val iftar: ZonedDateTime?,
    /** True when the next moment is iftar (fasting now), false when it is Fajr. */
    val nextIsIftar: Boolean,
    val untilNext: Duration?,
    /** Start of the span now running: Fajr while fasting, iftar during the night. */
    val from: ZonedDateTime? = null,
    /** End of that span: the moment [untilNext] counts down to. */
    val next: ZonedDateTime? = null,
) {
    /** How far the span from [from] to [next] has run, 0 to 1; null when either end is unknown. */
    fun progress(now: ZonedDateTime): Float? {
        val start = from ?: return null
        val end = next ?: return null
        val total = Duration.between(start, end).seconds.takeIf { it > 0 } ?: return null
        return (Duration.between(start, now).seconds.toFloat() / total).coerceIn(0f, 1f)
    }
}

/** Pure logic on prayer days. No clock, no I/O: the caller passes "now". */
class PrayerSchedule(private val prayerLabelMinutes: Int, private val daylightAfterFajrMinutes: Int = 60) {
    /** Daytime for the light dashboard: from [daylightAfterFajrMinutes] after Fajr until Maghrib. */
    fun isDaylight(now: ZonedDateTime, today: PrayerDay): Boolean {
        val (from, until) = daylight(today) ?: return false
        return !now.isBefore(from) && now.isBefore(until)
    }

    /** When the light scene shows: from a while after Fajr until Maghrib. */
    fun daylight(today: PrayerDay): Pair<ZonedDateTime, ZonedDateTime>? {
        val fajr = today.times[Prayer.FAJR] ?: return null
        val maghrib = today.times[Prayer.MAGHRIB] ?: return null
        return fajr.plusMinutes(daylightAfterFajrMinutes.toLong()) to maghrib
    }

    fun upcoming(now: ZonedDateTime, today: PrayerDay, tomorrow: PrayerDay?, preAdhan: PreAdhan): Upcoming? {
        val all = (today.times.entries + (tomorrow?.times?.entries ?: emptySet()))
            .map { it.key to it.value }
            .sortedBy { it.second }
        val justBegun = all.lastOrNull { (_, at) ->
            !at.isAfter(now) && Duration.between(at, now).toMinutes() < prayerLabelMinutes
        }
        val (prayer, at) = all.firstOrNull { it.second.isAfter(now) } ?: return null
        val remaining = Duration.between(now, at)
        val phase = when {
            justBegun != null -> Phase.AT_PRAYER
            !preAdhan.appliesTo(prayer) -> Phase.NORMAL
            preAdhan.secondEffective > 0 && remaining.toMinutes() < preAdhan.secondEffective -> Phase.PRE_ADHAN_2
            preAdhan.firstMinutes > 0 && remaining.toMinutes() < preAdhan.firstMinutes -> Phase.PRE_ADHAN_1
            else -> Phase.NORMAL
        }
        return Upcoming(prayer, at, remaining, phase, justBegun?.first)
    }

    /** Null outside Ramadan. [RamadanStatus.monthDays] is null when the source does not say. */
    fun ramadan(now: ZonedDateTime, today: PrayerDay, tomorrow: PrayerDay?): RamadanStatus? {
        val hijri = today.hijri ?: return null
        if (!hijri.isRamadan) return null
        val iftar = today.times[Prayer.MAGHRIB]
        val fajr = today.times[Prayer.FAJR]
        val fasting = fajr?.let { !now.isBefore(it) } == true && iftar?.isAfter(now) == true
        val beforeFajr = fajr?.isAfter(now) == true
        val next = when {
            fasting -> iftar
            beforeFajr -> fajr
            // Tomorrow without a hijri date (estimated from Nida) still counts, unless it is known to be after Ramadan.
            else -> tomorrow?.takeIf { it.hijri?.isRamadan != false }?.times?.get(Prayer.FAJR)
        }
        return RamadanStatus(
            day = hijri.day,
            monthDays = hijri.monthDays,
            fajr = fajr,
            iftar = iftar,
            nextIsIftar = fasting,
            untilNext = next?.let { Duration.between(now, it) },
            // Before Fajr the night began at yesterday's iftar; today's Maghrib a day earlier is close enough.
            from = when {
                fasting -> fajr
                beforeFajr -> iftar?.minusDays(1)
                else -> iftar
            },
            next = next,
        )
    }
}
