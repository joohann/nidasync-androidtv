package nl.majikan.nidaconnect.tv.data

import nl.majikan.nidaconnect.tv.domain.AppLanguage
import nl.majikan.nidaconnect.tv.domain.ScreensaverStyle
import nl.majikan.nidaconnect.tv.domain.RamadanSettings
import nl.majikan.nidaconnect.tv.domain.TestScene
import android.content.SharedPreferences
import nl.majikan.nidaconnect.tv.domain.Coordinate
import nl.majikan.nidaconnect.tv.domain.NamedPlace
import nl.majikan.nidaconnect.tv.domain.AppSettings
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.CatalogSound
import nl.majikan.nidaconnect.tv.domain.SoundSettings
import nl.majikan.nidaconnect.tv.domain.BackgroundChoice
import nl.majikan.nidaconnect.tv.domain.RamadanCountdown
import nl.majikan.nidaconnect.tv.domain.StandaloneSettings
import nl.majikan.nidaconnect.tv.domain.LiveRecitationSettings
import nl.majikan.nidaconnect.tv.domain.LiveStations

/** Keeps the standalone settings in SharedPreferences. Nothing secret is stored here. */
class PreferencesSettingsStore(
    private val prefs: SharedPreferences,
    private val defaultMethod: Int,
    private val defaultPreAdhan: PreAdhan,
    private val defaultSound: SoundSettings,
    private val defaultLiveVolume: Int = LiveRecitationSettings.DEFAULT_VOLUME,
) : SettingsStore {

    override fun load(): AppSettings {
        val name = prefs.getString(PLACE_NAME, null)
        val place = if (name != null && prefs.contains(PLACE_LAT) && prefs.contains(PLACE_LON)) {
            NamedPlace(name, Coordinate(prefs.getFloat(PLACE_LAT, 0f).toDouble(), prefs.getFloat(PLACE_LON, 0f).toDouble()))
        } else {
            null
        }
        val standalone = StandaloneSettings(place, prefs.getInt(METHOD, defaultMethod),
            RamadanCountdown.limit(prefs.getInt(RAMADAN_COUNTDOWN, RamadanCountdown.DEFAULT_DAYS)),
            prefs.getString(LANGUAGE, null)?.takeIf { it == AppLanguage.AUTO || AppLanguage.match(it) == it } ?: AppLanguage.AUTO,
            PreAdhan(
                prefs.getInt(PRE_FIRST, defaultPreAdhan.firstMinutes),
                prefs.getBoolean(PRE_SECOND_ON, defaultPreAdhan.secondEnabled),
                prefs.getInt(PRE_SECOND, defaultPreAdhan.secondMinutes),
                prefs.getString(PRE_PRAYERS, null)?.let { saved ->
                    saved.split(',').mapNotNull { name -> Prayer.entries.firstOrNull { it.name == name } }.toSet()
                } ?: defaultPreAdhan.prayers,
            ),
            SoundSettings(
                prefs.getBoolean(SOUND_PLAY, defaultSound.play),
                prefs.getString(SOUND_ADHAN, null)?.takeIf(CatalogSound::isSafeId) ?: defaultSound.adhan,
                prefs.getString(SOUND_FAJR, null)?.takeIf(CatalogSound::isSafeId) ?: defaultSound.fajrAdhan,
                prefs.getString(SOUND_JINGLE, null)?.takeIf(CatalogSound::isSafeId) ?: defaultSound.jingle,
                prefs.getInt(SOUND_VOLUME, defaultSound.volume).coerceIn(0, 100),
            ))
        // Version 1 (fragment 1) had no source: a saved place means standalone.
        val source = prefs.getString(SOURCE, null)?.let { runCatching { PrayerSource.valueOf(it) }.getOrNull() }
            ?: PrayerSource.STANDALONE.takeIf { place != null }
        val backgrounds = BackgroundChoice(
            prefs.getString(BACKGROUND_DAY, null)?.takeIf(CatalogSound::isSafeId),
            prefs.getString(BACKGROUND_EVENING, null)?.takeIf(CatalogSound::isSafeId),
            prefs.getInt(BACKGROUND_DIM, 0).coerceIn(0, BackgroundChoice.MAX_DIM),
        )
        val ramadan = RamadanSettings(
            prefs.getInt(RAMADAN_SUHOOR, RamadanSettings().suhoorMinutes).takeIf { it in RamadanSettings.SUHOOR_STEPS } ?: RamadanSettings().suhoorMinutes,
            prefs.getBoolean(RAMADAN_DUA, true),
            prefs.getBoolean(RAMADAN_QADR, true),
            prefs.getBoolean(RAMADAN_IMSAK, true),
            prefs.getBoolean(RAMADAN_IFTAR, true),
            prefs.getBoolean(RAMADAN_TIMES, false),
            prefs.getInt(RAMADAN_TV_WAKE, 0).takeIf { it in RamadanSettings.WAKE_STEPS } ?: 0,
            prefs.getInt(RAMADAN_TARHIM, 0).takeIf { it in RamadanSettings.TARHIM_STEPS } ?: 0,
            prefs.getString(RAMADAN_TARHIM_SOUND, null)?.takeIf(CatalogSound::isSafeId),
            suhoorSound = prefs.getString(RAMADAN_SUHOOR_SOUND, null)?.takeIf(CatalogSound::isSafeId),
            prefs.getInt(RAMADAN_SETUP_DONE, 0),
        )
        val live = LiveRecitationSettings(
            prefs.getBoolean(LIVE_ON, false),
            prefs.getString(LIVE_STATION, null)?.takeIf(LiveStations::isSafeId),
            prefs.getInt(LIVE_VOLUME, defaultLiveVolume).takeIf { it in LiveRecitationSettings.VOLUME_STEPS } ?: defaultLiveVolume,
            prefs.getBoolean(LIVE_PAUSE_CARDS, true),
            prefs.getBoolean(LIVE_SCREENSAVER, false),
            prefs.getString(LIVE_SELECTED, null)?.let { saved -> saved.split(',').filter(LiveStations::isSafeId).toSet() },
            prefs.getBoolean(LIVE_AUTO_START, true),
        )
        return AppSettings(source, standalone, backgrounds, ScreensaverStyle.parse(prefs.getString(SCREENSAVER_STYLE, null)), ramadan,
            testScene = TestScene.parse(prefs.getString(TEST_SCENE, null)), live = live)
    }

    override fun save(settings: AppSettings) {
        prefs.edit().apply {
            if (settings.source == null) remove(SOURCE) else putString(SOURCE, settings.source.name)
            settings.backgrounds.day?.let { putString(BACKGROUND_DAY, it) } ?: remove(BACKGROUND_DAY)
            settings.backgrounds.evening?.let { putString(BACKGROUND_EVENING, it) } ?: remove(BACKGROUND_EVENING)
            putInt(BACKGROUND_DIM, settings.backgrounds.dim)
            putString(SCREENSAVER_STYLE, settings.screensaver.name)
            putInt(RAMADAN_SUHOOR, settings.ramadan.suhoorMinutes)
            putBoolean(RAMADAN_DUA, settings.ramadan.dua)
            putBoolean(RAMADAN_QADR, settings.ramadan.qadr)
            putBoolean(RAMADAN_IMSAK, settings.ramadan.imsakAlert)
            putBoolean(RAMADAN_IFTAR, settings.ramadan.iftarCard)
            putBoolean(RAMADAN_TIMES, settings.ramadan.showTimes)
            putInt(RAMADAN_TV_WAKE, settings.ramadan.tvWakeMinutes)
            putInt(RAMADAN_TARHIM, settings.ramadan.tarhimMinutes)
            putString(RAMADAN_TARHIM_SOUND, settings.ramadan.tarhimSound)
            putString(RAMADAN_SUHOOR_SOUND, settings.ramadan.suhoorSound)
            putInt(RAMADAN_SETUP_DONE, settings.ramadan.setupDoneYear)
            putString(TEST_SCENE, settings.testScene.name)
            putBoolean(LIVE_ON, settings.live.enabled)
            settings.live.station?.let { putString(LIVE_STATION, it) } ?: remove(LIVE_STATION)
            putInt(LIVE_VOLUME, settings.live.volume)
            putBoolean(LIVE_PAUSE_CARDS, settings.live.pauseForCards)
            putBoolean(LIVE_SCREENSAVER, settings.live.inScreensaver)
            putBoolean(LIVE_AUTO_START, settings.live.autoStart)
            settings.live.selected?.let { putString(LIVE_SELECTED, it.sorted().joinToString(",")) } ?: remove(LIVE_SELECTED)
            putInt(METHOD, settings.standalone.method)
            putInt(RAMADAN_COUNTDOWN, settings.standalone.ramadanCountdownDays)
            putString(LANGUAGE, settings.standalone.language)
            settings.standalone.preAdhan.let { p ->
                putInt(PRE_FIRST, p.firstMinutes)
                putBoolean(PRE_SECOND_ON, p.secondEnabled)
                putInt(PRE_SECOND, p.secondMinutes)
                putString(PRE_PRAYERS, Prayer.entries.filter(p::appliesTo).joinToString(",") { it.name })
            }
            settings.standalone.sound.let { s ->
                putBoolean(SOUND_PLAY, s.play)
                putString(SOUND_ADHAN, s.adhan)
                putString(SOUND_FAJR, s.fajrAdhan)
                putString(SOUND_JINGLE, s.jingle)
                putInt(SOUND_VOLUME, s.volume)
            }
            val place = settings.standalone.place
            if (place == null) {
                remove(PLACE_NAME); remove(PLACE_LAT); remove(PLACE_LON)
            } else {
                putString(PLACE_NAME, place.name)
                putFloat(PLACE_LAT, place.coordinate.latitude.toFloat())
                putFloat(PLACE_LON, place.coordinate.longitude.toFloat())
            }
        }.apply()
    }

    companion object {
        const val PLACE_NAME = "standalone.place.name"
        const val PLACE_LAT = "standalone.place.latitude"
        const val PLACE_LON = "standalone.place.longitude"
        const val METHOD = "standalone.method"
        const val SOURCE = "source"
        const val RAMADAN_COUNTDOWN = "standalone.ramadanCountdownDays"
        const val LANGUAGE = "standalone.language"
        const val PRE_FIRST = "standalone.preAdhan.first"
        const val PRE_SECOND_ON = "standalone.preAdhan.secondEnabled"
        const val PRE_SECOND = "standalone.preAdhan.second"
        const val PRE_PRAYERS = "standalone.preAdhan.prayers"
        const val SOUND_PLAY = "standalone.sound.play"
        const val BACKGROUND_DAY = "display.background.day"
        const val BACKGROUND_EVENING = "display.background.evening"
        const val BACKGROUND_DIM = "display.background.dim"
        const val SCREENSAVER_STYLE = "display.screensaver.style"
        const val RAMADAN_SUHOOR = "ramadan.suhoorMinutes"
        const val RAMADAN_DUA = "ramadan.dua"
        const val RAMADAN_QADR = "ramadan.qadr"
        const val RAMADAN_IMSAK = "ramadan.imsakAlert"
        const val RAMADAN_IFTAR = "ramadan.iftarCard"
        const val RAMADAN_TIMES = "ramadan.showTimes"
        const val RAMADAN_TV_WAKE = "ramadan.tvWakeMinutes"
        const val RAMADAN_TARHIM = "ramadan.tarhimMinutes"
        const val RAMADAN_TARHIM_SOUND = "ramadan.tarhimSound"
        const val RAMADAN_SUHOOR_SOUND = "ramadan.suhoorSound"
        const val RAMADAN_SETUP_DONE = "ramadan.setupDoneYear"
        const val TEST_SCENE = "debug.testScene"
        const val LIVE_ON = "live.enabled"
        const val LIVE_STATION = "live.station"
        const val LIVE_VOLUME = "live.volume"
        const val LIVE_PAUSE_CARDS = "live.pauseForCards"
        const val LIVE_SCREENSAVER = "live.inScreensaver"
        const val LIVE_SELECTED = "live.selected"
        const val LIVE_AUTO_START = "live.autoStart"
        const val SOUND_ADHAN = "standalone.sound.adhan"
        const val SOUND_FAJR = "standalone.sound.fajrAdhan"
        const val SOUND_JINGLE = "standalone.sound.jingle"
        const val SOUND_VOLUME = "standalone.sound.volume"
    }
}
