package nl.majikan.nidaconnect.tv.data

import nl.majikan.nidaconnect.tv.domain.Coordinate
import nl.majikan.nidaconnect.tv.domain.NamedPlace
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.AppSettings
import java.time.LocalDate

/** Where a day's prayer times come from. Fragment 1: Aladhan; later also Nida in Home Assistant. */
interface PrayerTimesSource {
    suspend fun day(date: LocalDate, place: Coordinate, method: Int): PrayerDay

    /** The first of Ramadan in [hijriYear], in the Gregorian calendar. */
    suspend fun ramadanStart(hijriYear: Int): LocalDate
}

/** The language the app uses; null means the TV's system language. */
interface LanguageStore {
    var active: String?
}

/** Finds places by name. */
interface PlaceSearch {
    suspend fun search(name: String, language: String): List<NamedPlace>
}

/** Remembers the dashboard's last scene between launches. */
interface SceneStore {
    fun load(): nl.majikan.nidaconnect.tv.domain.LastScene?
    fun save(scene: nl.majikan.nidaconnect.tv.domain.LastScene)
}

/** Keeps the user's choices between launches. */
interface SettingsStore {
    fun load(): AppSettings
    fun save(settings: AppSettings)
}

/** Raised when a server does not answer as expected; worth trying again later. */
class UnreachableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The cards on top of other apps: switched on or off, and which moments were already shown. */
interface AlertStore {
    var enabled: Boolean
    /** Pause the video that is playing while a card shows. */
    var pausePlayback: Boolean
    fun shown(): Set<String>
    fun markShown(key: String)
}
