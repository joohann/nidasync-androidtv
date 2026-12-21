package nl.majikan.nidaconnect.tv.ui

import nl.majikan.nidaconnect.tv.data.PreferencesLanguageStore
import android.content.Context
import nl.majikan.nidaconnect.tv.BuildConfig
import nl.majikan.nidaconnect.tv.data.AladhanSource
import nl.majikan.nidaconnect.tv.data.HaAuth
import nl.majikan.nidaconnect.tv.data.HaTokenApi
import nl.majikan.nidaconnect.tv.data.HomeAssistantClient
import nl.majikan.nidaconnect.tv.data.HttpJson
import nl.majikan.nidaconnect.tv.data.KeystoreCredentialStore
import nl.majikan.nidaconnect.tv.data.LocalDns
import nl.majikan.nidaconnect.tv.data.MdnsResolver
import nl.majikan.nidaconnect.tv.data.OpenMeteoPlaceSearch
import nl.majikan.nidaconnect.tv.data.PhoneLogin
import nl.majikan.nidaconnect.tv.data.PreferencesSettingsStore
import nl.majikan.nidaconnect.tv.data.ServerDiscovery
import nl.majikan.nidaconnect.tv.data.PreferencesAlertStore
import nl.majikan.nidaconnect.tv.domain.AlertPlanner
import nl.majikan.nidaconnect.tv.domain.PrayerSchedule
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import java.time.Duration
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.SoundSettings
import nl.majikan.nidaconnect.tv.data.SoundLibrary
import nl.majikan.nidaconnect.tv.alerts.SoundPlayer

/** Wires the app together once; values come from config.json through BuildConfig. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private companion object {
        @Volatile var sharedLibrary: SoundLibrary? = null
        @Volatile var sharedPlayer: SoundPlayer? = null
        @Volatile var sharedLive: nl.majikan.nidaconnect.tv.live.LivePlayer? = null
        @Volatile var sharedLiveCatalog: nl.majikan.nidaconnect.tv.live.LiveCatalog? = null
    }

    private val http = HttpJson()
    val prefs: android.content.SharedPreferences = context.getSharedPreferences("nida-connect", Context.MODE_PRIVATE)
    val languages = PreferencesLanguageStore(prefs)
    val translator = Translator(context, languages)
    private val mdns = MdnsResolver()
    private val haHttp = LocalDns.client(mdns)
    val tokenApi = HaTokenApi(haHttp)

    val source = AladhanSource(BuildConfig.ALADHAN_URL, http)
    val placeSearch = OpenMeteoPlaceSearch(BuildConfig.PLACE_SEARCH_URL, http)
    val standalonePreAdhan = PreAdhan(BuildConfig.FIRST_PRE_ADHAN_MINUTES, true, BuildConfig.SECOND_PRE_ADHAN_MINUTES)
    val standaloneSound = SoundSettings(BuildConfig.SOUND_PLAY_BY_DEFAULT, BuildConfig.SOUND_ADHAN, BuildConfig.SOUND_FAJR_ADHAN,
        BuildConfig.SOUND_JINGLE, BuildConfig.SOUND_VOLUME)
    val settings = PreferencesSettingsStore(prefs, BuildConfig.DEFAULT_METHOD, standalonePreAdhan, standaloneSound, BuildConfig.LIVE_VOLUME)
    /** One library and one player per process: the settings preview and the alerts share the downloads. */
    private val downloads = nl.majikan.nidaconnect.tv.data.Downloads()
    val sounds: SoundLibrary get() = sharedLibrary ?: SoundLibrary(BuildConfig.SOUND_LIBRARY_URL, java.io.File(appContext.filesDir, "sounds"), downloads).also { sharedLibrary = it }
    val backgrounds = nl.majikan.nidaconnect.tv.data.BackgroundLibrary(BuildConfig.BACKGROUND_LIBRARY_URL, java.io.File(appContext.filesDir, "backgrounds"), downloads)
    val ownPhotos = nl.majikan.nidaconnect.tv.data.OwnPhotos(java.io.File(appContext.filesDir, "backgrounds"))
    val photoReceiver = nl.majikan.nidaconnect.tv.data.PhotoReceiver(BuildConfig.PHOTO_UPLOAD_PORT)

    /** The page the phone gets to send a photo: the template from the assets, with escaped texts. */
    fun uploadPage(): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
        val app = translator.t("app.name")
        val values = mapOf(
            "lang" to translator.language, "app" to app,
            "body" to translator.t("tv.photo.phone.body"), "choose" to translator.t("tv.photo.phone.choose"),
            "send" to translator.t("tv.photo.phone.send"), "sending" to translator.t("tv.photo.phone.sending"),
            "done" to translator.t("tv.photo.phone.done"), "failed" to translator.t("tv.photo.phone.failed"),
            "hint" to translator.t("tv.photo.phone.hint"),
        )
        var page = appContext.assets.open("upload.html").bufferedReader().use { it.readText() }
        // The heading writes the name with its raised end; the <title> stays plain text.
        page = page.replace("{{appHtml}}", BrandName.app.html(esc(app)))
        values.forEach { (k, v) -> page = page.replace("{{$k}}", esc(v)) }
        return page
    }
    val player: SoundPlayer get() = sharedPlayer ?: SoundPlayer().also { sharedPlayer = it }
    /** Live recitation (sound only): the stations from mp3quran.net, and one player per process. */
    val liveCatalog: nl.majikan.nidaconnect.tv.live.LiveCatalog get() = sharedLiveCatalog ?: nl.majikan.nidaconnect.tv.live.LiveCatalog(
        BuildConfig.LIVE_RADIOS_URL, BuildConfig.LIVE_TV_URL, BuildConfig.LIVE_MAKKAH_CHANNEL, BuildConfig.LIVE_MADINAH_CHANNEL,
        BuildConfig.LIVE_DEFAULT_RADIOS.split(',').filter { it.isNotBlank() }.toSet(), downloads,
    ).also { sharedLiveCatalog = it }
    val live: nl.majikan.nidaconnect.tv.live.LivePlayer get() = sharedLive ?: synchronized(AppContainer::class.java) {
        sharedLive ?: nl.majikan.nidaconnect.tv.live.LivePlayer(appContext, liveCatalog, prefs, { settings.load().live }, { translator.language })
            .also { sharedLive = it }
    }
    val credentials = KeystoreCredentialStore(prefs)
    val scenes = nl.majikan.nidaconnect.tv.data.PreferencesSceneStore(prefs)
    val discovery = ServerDiscovery(context, mdns)
    val schedule = PrayerSchedule(BuildConfig.PRAYER_LABEL_MINUTES, BuildConfig.DAYLIGHT_AFTER_FAJR_MINUTES)
    val alerts = PreferencesAlertStore(prefs, BuildConfig.ALERTS_ENABLED_BY_DEFAULT, BuildConfig.ALERTS_PAUSE_PLAYBACK_BY_DEFAULT)
    val adhanCardSeconds = BuildConfig.ALERT_ADHAN_SECONDS
    val alertPlanner = AlertPlanner(Duration.ofSeconds(BuildConfig.ALERT_LATE_TOLERANCE_SECONDS.toLong()))
    val alertDisplaySeconds = BuildConfig.ALERT_DISPLAY_SECONDS

    /** Alerts are on and there is a source to follow. */
    val tvWaker = nl.majikan.nidaconnect.tv.wake.TvWaker(context, prefs)

    val alertsWanted: Boolean
        get() {
            val s = settings.load()
            val configured = when (s.source) {
                PrayerSource.HOME_ASSISTANT -> credentials.load() != null
                PrayerSource.STANDALONE -> s.standalone.place != null
                null -> false
            }
            return alerts.enabled && configured
        }

    val login = PhoneLogin(BuildConfig.HA_LOGIN_PORT, tokenApi, object : PhoneLogin.CallbackPages {
        override fun success() = page(translator.t("login.done.title"), translator.t("login.done.body", translator.t("app.name")))
        override fun failure() = page(translator.t("login.failed.title"), translator.t("login.failed.body", translator.t("app.name")))
    })

    val clients = ClientFactory { credential, scope ->
        HomeAssistantClient(
            credential, HaAuth(credential, tokenApi), BuildConfig.HA_DOMAIN,
            BuildConfig.HA_RECONNECT_SECONDS, BuildConfig.HA_MAX_RECONNECT_SECONDS, scope, haHttp,
            tvWakeEntity = BuildConfig.HA_TV_WAKE_ENTITY,
        )
    }

    /** The small page the phone shows after signing in. Texts are escaped; the layout is fixed. */
    private fun page(title: String, body: String): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        return """<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">""" +
            """<title>${esc(title)}</title><style>body{font-family:system-ui,sans-serif;background:#0e120c;color:#f3ead7;""" +
            """display:flex;align-items:center;justify-content:center;min-height:90vh;margin:0;text-align:center;padding:24px}""" +
            """h1{color:#d9b25f}</style></head><body><div><h1>${BrandName.app.html(esc(title))}</h1>""" +
            """<p>${BrandName.app.html(esc(body))}</p></div></body></html>"""
    }
}
