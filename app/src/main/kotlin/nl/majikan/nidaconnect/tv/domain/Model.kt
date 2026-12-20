package nl.majikan.nidaconnect.tv.domain

import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.math.roundToLong

/** The five daily prayers, in order. [aladhanKey] is the name in Aladhan's `timings`. */
enum class Prayer(val aladhanKey: String, val stringKey: String) {
    FAJR("Fajr", "prayer.fajr"),
    DHUHR("Dhuhr", "prayer.dhuhr"),
    ASR("Asr", "prayer.asr"),
    MAGHRIB("Maghrib", "prayer.maghrib"),
    ISHA("Isha", "prayer.isha"),
}

/** A point on earth. Value object. */
data class Coordinate(val latitude: Double, val longitude: Double) {
    /** Two decimals (about a kilometre): enough for prayer times, and less precise to send out. */
    val rounded: Coordinate
        get() = Coordinate(round2(latitude), round2(longitude))

    private fun round2(v: Double) = (v * 100).roundToLong() / 100.0
}

/** A place picked by name. Value object. */
data class NamedPlace(val name: String, val coordinate: Coordinate)

/** A date in the hijri calendar. [monthDays] is null when the source does not say. Value object. */
data class HijriDate(val day: Int, val month: Int, val year: Int, val monthDays: Int?, val holiday: String?) {
    val isRamadan: Boolean get() = month == RAMADAN

    companion object {
        const val RAMADAN = 9
    }
}

/** One day's prayer times, with imsak and the hijri date. Value object. */
data class PrayerDay(
    val date: LocalDate,
    val times: Map<Prayer, ZonedDateTime>,
    val imsak: ZonedDateTime?,
    val hijri: HijriDate?,
) {
    val isComplete: Boolean get() = Prayer.entries.all { it in times }
}

/** What the app needs to run on its own, without Home Assistant. Value object. */
data class StandaloneSettings(
    val place: NamedPlace?,
    val method: Int,
    /** From how many days before Ramadan the countdown shows (with Home Assistant, Nida's setting is used). */
    val ramadanCountdownDays: Int = RamadanCountdown.DEFAULT_DAYS,
    /** [AppLanguage.AUTO] (the TV's system language) or a language the TV has (with Home Assistant, Nida's is used). */
    val language: String = AppLanguage.AUTO,
    /** The minutes before the adhan and the prayers they apply to (with Home Assistant, Nida's are used). */
    val preAdhan: PreAdhan,
    /** Whether the TV plays the adhan and the jingle itself, and which (with Home Assistant, Nida plays them). */
    val sound: SoundSettings,
)

/** Which source is in use, and the standalone choices that stay when switching. Value object. */
data class AppSettings(
    val source: PrayerSource?,
    val standalone: StandaloneSettings,
    /** The dashboard's own backgrounds, for both sources. */
    val backgrounds: BackgroundChoice = BackgroundChoice(),
    val screensaver: ScreensaverStyle = ScreensaverStyle.FULL,
    val ramadan: RamadanSettings = RamadanSettings(),
    /** Live recitation on the dashboard (sound only); off by default. */
    val live: LiveRecitationSettings = LiveRecitationSettings(),
    /** The hidden test mode; OFF is the real date and time. */
    val testScene: TestScene = TestScene.OFF,
)
