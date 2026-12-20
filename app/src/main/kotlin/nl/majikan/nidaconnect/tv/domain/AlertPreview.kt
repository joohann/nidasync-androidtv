package nl.majikan.nidaconnect.tv.domain

import java.time.ZonedDateTime

/**
 * Sample notifications for the "test notification" row: what a pre-adhan, the adhan or imsak looks like, for the
 * next prayer when it is known. Pure logic.
 */
object AlertPreview {
    /** Imsak only has a notification in Ramadan, so it is only offered then. */
    fun kinds(inRamadan: Boolean): List<AlertKind> =
        if (inRamadan) listOf(AlertKind.PRE_ADHAN, AlertKind.PRAYER, AlertKind.SUHOOR, AlertKind.TARHIM, AlertKind.IMSAK) else listOf(AlertKind.PRE_ADHAN, AlertKind.PRAYER)

    /** The kind to show: one that is no longer offered (imsak after Ramadan) falls back to the pre-adhan. */
    fun shown(kind: AlertKind, inRamadan: Boolean): AlertKind = if (kind in kinds(inRamadan)) kind else AlertKind.PRE_ADHAN

    /** [prayerAt] is the next prayer's own time, so the sample names the real time; without it, now. */
    fun sample(kind: AlertKind, now: ZonedDateTime, prayer: Prayer?, prayerAt: ZonedDateTime?, minutes: Int, suhoorMinutes: Int = 30): Alert {
        val at = prayerAt ?: now
        return when (kind) {
            AlertKind.PRE_ADHAN -> Alert(at.minusMinutes(minutes.toLong()), kind, prayer ?: Prayer.DHUHR, minutes)
            AlertKind.IMSAK -> Alert(now, kind, null, null)
            AlertKind.SUHOOR -> Alert(now, kind, null, suhoorMinutes.takeIf { it > 0 } ?: 30)
            AlertKind.TARHIM -> Alert(now, kind, Prayer.FAJR, 15)
            else -> Alert(at, AlertKind.PRAYER, prayer ?: Prayer.DHUHR, null)
        }
    }
}
