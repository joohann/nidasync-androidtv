package nl.majikan.nidaconnect.tv.alerts

import nl.majikan.nidaconnect.tv.domain.Alert
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.RamadanCalendar
import nl.majikan.nidaconnect.tv.ui.Translator
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What a card says. Value object. */
data class AlertContent(val title: String, val body: String)

/** Turns an [Alert] into the words on the card, from the language files. */
class AlertTexts(private val tr: Translator) {
    fun content(alert: Alert): AlertContent {
        // A pre-adhan card names the prayer's own time, not the moment the card appears.
        val prayerAt = if (alert.kind == AlertKind.PRE_ADHAN || alert.kind == AlertKind.SUHOOR || alert.kind == AlertKind.TARHIM) alert.at.plusMinutes((alert.minutes ?: 0).toLong()) else alert.at
        val time = prayerAt.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(tr.locale))
        val prayer = alert.prayer?.let { tr.t(it.stringKey) } ?: ""
        return when (alert.kind) {
            AlertKind.PRE_ADHAN -> {
                AlertContent(tr.t("tv.alert.preAdhan", prayer, alert.minutes ?: 0), tr.t("tv.alert.at", time))
            }
            AlertKind.PRAYER -> AlertContent(tr.t("tv.alert.prayer", prayer), time)
            AlertKind.IFTAR -> AlertContent(tr.t("tv.alert.iftar"), "$prayer $time")
            AlertKind.IMSAK -> AlertContent(tr.t("tv.alert.imsak"), time)
            AlertKind.SUHOOR -> AlertContent(tr.t("tv.alert.suhoor", alert.minutes ?: 0), tr.t("tv.alert.imsakAt", time))
            AlertKind.TARHIM -> AlertContent(tr.t("tv.alert.tarhim"), tr.t("tv.alert.fajrAt", time))
        }
    }

    /** The large card at the adhan (a prayer, or iftar in Ramadan). */
    fun adhan(alert: Alert): AdhanContent {
        val time = alert.at.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(tr.locale))
        val prayer = alert.prayer
        return AdhanContent(
            arabic = prayer?.let { tr.t("tv.adhan.arabic." + it.name.lowercase()) } ?: "",
            title = if (alert.kind == AlertKind.IFTAR) tr.t("tv.alert.iftar") else prayer?.let { tr.t(it.stringKey) } ?: "",
            subtitle = tr.t(if (alert.kind == AlertKind.IFTAR) "tv.adhan.iftarTime" else "tv.adhan.prayerTime", time),
            soundLabel = tr.t("tv.adhan.sound"),
            pausedLabel = tr.t("tv.adhan.paused"),
            resumeLine = tr.t("tv.adhan.resume"),
            okPaused = tr.t("tv.adhan.okPaused"),
            backPaused = tr.t("tv.adhan.backPaused"),
            okPlain = tr.t("tv.adhan.ok"),
            // At iftar the dua for breaking the fast, in Arabic and in the TV's language.
            duaArabic = if (alert.kind == AlertKind.IFTAR) tr.t("tv.ramadan.dua.${RamadanCalendar.IFTAR_DUA}.ar") else "",
            duaText = if (alert.kind == AlertKind.IFTAR) tr.t("tv.ramadan.dua.${RamadanCalendar.IFTAR_DUA}") else "",
        )
    }
}
