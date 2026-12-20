package nl.majikan.nidaconnect.tv.domain

import java.time.Duration
import java.time.ZonedDateTime

/** What a card on top of other apps announces. */
enum class AlertKind { PRE_ADHAN, PRAYER, IMSAK, IFTAR, SUHOOR, TARHIM }

/**
 * One moment to show a card. [prayer] is null for imsak and suhoor; [minutes] is set for a pre-adhan and suhoor.
 * [key] is stable for the same moment, so a card is never shown twice. Value object.
 */
data class Alert(val at: ZonedDateTime, val kind: AlertKind, val prayer: Prayer?, val minutes: Int?) {
    val key: String get() = "${kind.name}:${prayer?.name ?: "-"}:${at.toInstant()}"
}

/**
 * Which cards to show and when, from the same prayer days and pre-adhan settings as the dashboard.
 * Pure logic: the caller passes "now". In Ramadan, Maghrib is announced as iftar and imsak gets its own card.
 */
class AlertPlanner(private val lateTolerance: Duration) {

    /** All cards of today and tomorrow, in time order. */
    fun plan(today: PrayerDay, tomorrow: PrayerDay?, preAdhan: PreAdhan, ramadan: RamadanSettings = NO_SUHOOR): List<Alert> =
        (forDay(today, preAdhan, ramadan) + (tomorrow?.let { forDay(it, preAdhan, ramadan) } ?: emptyList()))
            .distinctBy { it.key }
            .sortedBy { it.at }

    /**
     * The first card not yet shown that is due now or later. A card that is at most [lateTolerance] late
     * still counts (the TV was busy or just woke up); older ones are skipped.
     */
    fun next(now: ZonedDateTime, alerts: List<Alert>, shown: Set<String>): Alert? =
        alerts.firstOrNull { it.key !in shown && !it.at.isBefore(now.minus(lateTolerance)) }

    private fun forDay(day: PrayerDay, preAdhan: PreAdhan, choices: RamadanSettings): List<Alert> {
        val suhoorMinutes = choices.suhoorMinutes
        val ramadan = day.hijri?.isRamadan == true
        val cards = mutableListOf<Alert>()
        for ((prayer, at) in day.times) {
            val minutesBefore = if (preAdhan.appliesTo(prayer)) listOf(preAdhan.firstMinutes, preAdhan.secondEffective) else emptyList()
            for (minutes in minutesBefore.filter { it > 0 }.distinct()) {
                cards += Alert(at.minusMinutes(minutes.toLong()), AlertKind.PRE_ADHAN, prayer, minutes)
            }
            val kind = if (ramadan && choices.iftarCard && prayer == Prayer.MAGHRIB) AlertKind.IFTAR else AlertKind.PRAYER
            cards += Alert(at, kind, prayer, null)
        }
        if (ramadan) day.imsak?.let {
            if (choices.imsakAlert) cards += Alert(it, AlertKind.IMSAK, null, null)
            // In Ramadan a reminder to eat before imsak, as many minutes before as the user chose.
            if (suhoorMinutes > 0) cards += Alert(it.minusMinutes(suhoorMinutes.toLong()), AlertKind.SUHOOR, null, suhoorMinutes)
        }
        // Tarhim: the chant before the Fajr adhan, in the countries that know it; off unless chosen.
        if (ramadan && choices.tarhimMinutes > 0) day.times[Prayer.FAJR]?.let {
            cards += Alert(it.minusMinutes(choices.tarhimMinutes.toLong()), AlertKind.TARHIM, Prayer.FAJR, choices.tarhimMinutes)
        }
        return cards
    }

    private companion object {
        /** Without the user's Ramadan choices: imsak and the iftar card, no suhoor reminder. */
        val NO_SUHOOR = RamadanSettings(suhoorMinutes = 0)
    }
}
