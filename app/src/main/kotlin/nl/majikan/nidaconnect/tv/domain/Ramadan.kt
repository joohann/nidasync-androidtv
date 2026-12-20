package nl.majikan.nidaconnect.tv.domain

import java.time.ZonedDateTime

/**
 * The TV's own Ramadan choices: the suhoor reminder before imsak, the imsak notification, the iftar card with its dua
 * (off: the ordinary adhan card), the dua of the day, the Laylat al-Qadr card, and whether the prayer times stay on
 * screen under the countdown.
 */
data class RamadanSettings(
    val suhoorMinutes: Int = 30,
    val dua: Boolean = true,
    val qadr: Boolean = true,
    val imsakAlert: Boolean = true,
    val iftarCard: Boolean = true,
    val showTimes: Boolean = false,
    /** Minutes before imsak that the TV turns itself on (only where the TV allows it; see the self-test). 0 is off. */
    val tvWakeMinutes: Int = 0,
    /** Minutes before Fajr that the TV plays the tarhim; 0 is off (the default: not every country knows it). */
    val tarhimMinutes: Int = 0,
    /** The tarhim sound from the Nida library (type "tarhim"); null: the first the library has. */
    val tarhimSound: String? = null,
    /** The sound of the suhoor reminder ([SuhoorSound]); null: the first choice, a Ramadan jingle. */
    val suhoorSound: String? = null,
    /** The hijri year whose Ramadan setup was finished (or skipped with the defaults); 0: never. */
    val setupDoneYear: Int = 0,
) {
    companion object {
        /** 0 is off. */
        val SUHOOR_STEPS = listOf(0, 15, 30, 45, 60)
        /** Minutes before imsak that Home Assistant wakes the TV; 0 is off. The helper in HA has the same steps. */
        val WAKE_STEPS = listOf(0, 15, 30, 45, 60)
        /** Minutes before Fajr for the tarhim; 0 is off. */
        val TARHIM_STEPS = listOf(0, 10, 15, 20, 30)
    }
}

/** Ramadan's calendar facts for the screen. Pure logic. */
object RamadanCalendar {
    const val SHAWWAL = 10
    /** The duas of the Nida Ramadan Edition, by number; the first is the one for breaking the fast. */
    const val DUA_COUNT = 3
    const val IFTAR_DUA = 1
    private const val LAST_TEN_FROM = 21

    /**
     * Which night of Ramadan it is: an Islamic night begins at Maghrib, so after iftar it is the night before
     * tomorrow's fast. Null during the fast (daytime) and when the night would fall after the month.
     */
    fun night(status: RamadanStatus, now: ZonedDateTime): Int? {
        if (status.nextIsIftar) return null
        val afterIftar = status.iftar?.let { !now.isBefore(it) } == true
        val night = if (afterIftar) status.day + 1 else status.day
        return night.takeIf { it <= (status.monthDays ?: 30) }
    }

    /** The odd nights of the last ten, when Laylat al-Qadr is sought. */
    fun isQadrNight(night: Int?): Boolean = night != null && night >= LAST_TEN_FROM && night % 2 == 1

    /** How many odd nights of the last ten are still to come after [night]. */
    fun qadrNightsLeft(night: Int, monthDays: Int?): Int = ((night + 2)..(monthDays ?: 30) step 2).count()

    /** The dua for a day of Ramadan, 1-based, in turn. */
    fun duaOfDay(day: Int): Int = (day - 1).mod(DUA_COUNT) + 1

    fun isEid(hijri: HijriDate?): Boolean = hijri?.month == SHAWWAL && hijri.day == 1
}
