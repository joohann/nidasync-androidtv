package nl.majikan.nidaconnect.tv.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The "N days until Ramadan" countdown, as in the Nida panel in Home Assistant: shown from [days] days before
 * the first of Ramadan. With Home Assistant the number comes from Nida's settings (`ramadan_countdown_days`);
 * standalone it is set on the TV. Pure logic.
 */
object RamadanCountdown {
    const val DEFAULT_DAYS = 90
    const val MIN_DAYS = 7
    const val MAX_DAYS = 180
    /** The choices on the TV's settings screen, standalone. */
    val CHOICES = listOf(7, 14, 30, 60, 90, 120, 180)

    /** A setting from Nida or the TV, or the default when missing or out of range (the same rule as the panel). */
    fun limit(value: Any?): Int {
        val n = (value as? Number)?.toInt() ?: (value as? String)?.toIntOrNull()
        return n?.takeIf { it in MIN_DAYS..MAX_DAYS } ?: DEFAULT_DAYS
    }

    /** Which hijri year's Ramadan comes next; null during Ramadan itself. */
    fun targetYear(today: HijriDate): Int? = when {
        today.isRamadan -> null
        today.month < HijriDate.RAMADAN -> today.year
        else -> today.year + 1
    }

    /** Days left, when the countdown should show: from [limit] days before until the day before Ramadan. */
    fun daysLeft(today: LocalDate, start: LocalDate?, limit: Int): Int? =
        start?.let { ChronoUnit.DAYS.between(today, it).toInt() }?.takeIf { it in 1..limit }
}
