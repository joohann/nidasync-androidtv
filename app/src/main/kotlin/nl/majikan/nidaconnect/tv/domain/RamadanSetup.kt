package nl.majikan.nidaconnect.tv.domain

import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * The Ramadan setup: once a year, walking through the Ramadan choices. Due from Maghrib on the day before Ramadan
 * until the end of its first day, unless it was finished or skipped with the defaults for that Ramadan already.
 * Pure logic.
 */
object RamadanSetup {
    /** The pages, in order: welcome, suhoor, tarhim, TV wake, imsak and iftar, the screen, done. */
    const val STEPS = 7
    const val LAST = STEPS - 1

    fun isDue(now: ZonedDateTime, today: PrayerDay?, tomorrow: PrayerDay?, ramadanStart: LocalDate?, doneYear: Int): Boolean {
        val hijri = today?.hijri ?: return false
        val year = ramadanYear(today, tomorrow) ?: return false
        if (doneYear == year) return false
        if (hijri.isRamadan && hijri.day == 1) return true
        val tomorrowIsFirst = tomorrow?.hijri?.let { it.isRamadan && it.day == 1 } ?: (ramadanStart == now.toLocalDate().plusDays(1))
        val maghrib = today.times[Prayer.MAGHRIB] ?: return false
        return tomorrowIsFirst && !now.isBefore(maghrib)
    }

    /** The hijri year of the Ramadan the setup is for: this one, or the one that starts tomorrow. */
    fun ramadanYear(today: PrayerDay?, tomorrow: PrayerDay?): Int? =
        tomorrow?.hijri?.takeIf { it.isRamadan }?.year ?: today?.hijri?.year
}
