package nl.majikan.nidaconnect.tv.domain

import java.time.ZonedDateTime

/**
 * Whether this TV turned itself on from standby in the self-test. Many TVs (Philips among them) suspend Android
 * completely in standby, so an alarm only fires once something else wakes them; others (Sony with Remote start,
 * TCL with Network standby) keep enough awake. Only a test on the TV itself tells.
 */
enum class WakeTestResult {
    NOT_TESTED, RUNNING, WORKS, FAILED, SCREEN_WAS_ON;

    companion object {
        fun parse(s: String?): WakeTestResult = entries.firstOrNull { it.name == s } ?: NOT_TESTED

        /**
         * The outcome of a test alarm: [lateMillis] after the time it was set for, the screen on or off when it fired,
         * and on or not a moment after the app tried to turn it on. A late alarm means Android slept through it.
         */
        fun judge(lateMillis: Long, screenWasOn: Boolean, screenOnAfter: Boolean): WakeTestResult = when {
            lateMillis > MAX_LATE_MILLIS -> FAILED
            screenWasOn -> SCREEN_WAS_ON
            screenOnAfter -> WORKS
            else -> FAILED
        }

        const val MAX_LATE_MILLIS = 10_000L
        /** The test alarm goes off this long after starting it: time to turn the TV off with the remote. */
        const val TEST_DELAY_SECONDS = 120L
    }
}

/** When the TV wakes itself for suhoor: [minutes] before imsak on a Ramadan night; null when off or not Ramadan. */
object TvWakePlan {
    fun next(now: ZonedDateTime, today: PrayerDay, tomorrow: PrayerDay?, minutes: Int): ZonedDateTime? {
        if (minutes <= 0) return null
        val todayRamadan = today.hijri?.isRamadan == true
        // Tomorrow's hijri date is unknown when it is only estimated; then it counts as Ramadan when today is.
        val tomorrowRamadan = tomorrow?.hijri?.isRamadan ?: todayRamadan
        return listOfNotNull(today.imsak.takeIf { todayRamadan }, tomorrow?.imsak?.takeIf { tomorrowRamadan })
            .map { it.minusMinutes(minutes.toLong()) }
            .firstOrNull { it.isAfter(now) }
    }
}
