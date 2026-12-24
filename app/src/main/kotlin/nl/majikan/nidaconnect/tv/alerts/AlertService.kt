package nl.majikan.nidaconnect.tv.alerts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import nl.majikan.nidaconnect.tv.BuildConfig
import nl.majikan.nidaconnect.tv.R
import nl.majikan.nidaconnect.tv.domain.SuhoorSound
import nl.majikan.nidaconnect.tv.domain.Alert
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.RamadanSettings
import nl.majikan.nidaconnect.tv.domain.ResumeWait
import nl.majikan.nidaconnect.tv.domain.soundKind
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.AlertPreview
import nl.majikan.nidaconnect.tv.ui.AppContainer
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime

/**
 * Runs in the background while the TV is on: follows the prayer times and shows a card on top of other apps
 * at each pre-adhan, prayer, and in Ramadan imsak and iftar. Started at boot and when the app opens; stops
 * itself when alerts are switched off or no source is set up. Follows changes to the settings.
 */
class AlertService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val clock = Clock.systemDefaultZone()
    private lateinit var container: AppContainer
    private lateinit var feed: PrayerFeed
    private lateinit var overlay: AlertOverlay
    private lateinit var adhan: AdhanOverlay
    private lateinit var texts: AlertTexts
    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null && key in WATCHED) reload()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        feed = PrayerFeed(container.settings, container.credentials, container.source, container.clients,
            container.standalonePreAdhan, clock, scope)
        val pauser = PlaybackPauser(this)
        val surface = FirstAvailableSurface(listOf(OverlaySurface(this), ScreenSurface(this)))
        overlay = AlertOverlay(this, surface, container.alertDisplaySeconds, pauser, { container.player.isPlaying }) { container.alerts.pausePlayback }
        adhan = AdhanOverlay(this, surface, container.adhanCardSeconds, pauser) { true }   // the adhan itself always pauses; the setting is for the pre-adhan
        texts = AlertTexts(container.translator)
        adhan.onClosed = { container.player.stop() }
        goForeground()
        container.prefs.registerOnSharedPreferenceChangeListener(settingsListener)
        reload()
        scope.launch { watch() }
        registerReceiver(screenOn, android.content.IntentFilter(Intent.ACTION_SCREEN_ON))
    }

    /**
     * Woken for suhoor (Home Assistant sends the Wake-on-LAN before imsak): the TV comes back on whatever app was in
     * front, so in that window of a Ramadan night the dashboard is brought forward.
     */
    private val screenOn = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            val today = feed.state.value.today ?: return
            val imsak = today.imsak ?: return
            if (today.hijri?.isRamadan != true) return
            val now = ZonedDateTime.now(clock)
            val from = imsak.minusMinutes(SUHOOR_WAKE_WINDOW_MINUTES)
            if (now.isBefore(from) || now.isAfter(imsak)) return
            startActivity(Intent(context, nl.majikan.nidaconnect.tv.ui.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Debug builds only: `am start-foreground-service -a <package>.TEST_ALERT -n <package>/.alerts.AlertService`
        // shows the next card now, to check how it looks over another app.
        if (BuildConfig.DEBUG && intent?.action == "$packageName.TEST_ALERT") showTestCard(intent.getIntExtra("minutes", -1), intent.getStringExtra("kind"))
        if (intent?.action == ACTION_PREVIEW) preview(intent.getStringExtra(EXTRA_KIND)?.let { k -> AlertKind.entries.firstOrNull { it.name == k } })
        return START_STICKY
    }

    /** [minutes] > 0 shows the pre-adhan card that many minutes before the next prayer, whatever Nida's setting. */
    private fun showTestCard(minutes: Int, kind: String?) {
        val s = feed.state.value
        val today = s.today ?: return
        val preAdhan = s.preAdhan ?: container.standalonePreAdhan
        val cards = container.alertPlanner.plan(today, s.tomorrow, preAdhan, ramadanChoices())
        val now = ZonedDateTime.now(clock)
        val pick = cards.firstOrNull { it.at.isAfter(now) } ?: cards.lastOrNull() ?: return
        val shown = if (minutes > 0 && pick.prayer != null) {
            val prayerAt = cards.first { it.prayer == pick.prayer && it.kind != AlertKind.PRE_ADHAN && !it.at.isBefore(pick.at) }.at
            Alert(prayerAt.minusMinutes(minutes.toLong()), AlertKind.PRE_ADHAN, pick.prayer, minutes)
        } else if (kind == "iftar") {
            // The iftar card with its dua, at today's Maghrib, also outside Ramadan.
            Alert(today.times[Prayer.MAGHRIB] ?: now, AlertKind.IFTAR, Prayer.MAGHRIB, null)
        } else if (kind == "suhoor") {
            Alert(now, AlertKind.SUHOOR, null, suhoorMinutes().takeIf { it > 0 } ?: 30)
        } else if (kind == "imsak") {
            Alert(now, AlertKind.IMSAK, null, null)
        } else if (kind == "prayer" && pick.prayer != null) {
            cards.first { it.prayer == pick.prayer && it.kind != AlertKind.PRE_ADHAN && !it.at.isBefore(pick.at) }
        } else pick
        show(shown)
    }

    /** "Test notification" from the settings: a sample of [kind] for the next prayer, the adhan card for a short while. */
    private fun preview(kind: AlertKind?) {
        val s = feed.state.value
        val now = ZonedDateTime.now(clock)
        val preAdhan = s.preAdhan ?: container.standalonePreAdhan
        val next = s.today?.let { container.alertPlanner.plan(it, s.tomorrow, preAdhan, ramadanChoices()) }
            ?.firstOrNull { it.at.isAfter(now) && it.prayer != null && it.kind != AlertKind.PRE_ADHAN }
        val alert = if (kind == AlertKind.IFTAR) {
            // The iftar card with its dua, at today's Maghrib, also outside Ramadan (test menu).
            Alert(s.today?.times?.get(Prayer.MAGHRIB) ?: now, AlertKind.IFTAR, Prayer.MAGHRIB, null)
        } else {
            AlertPreview.sample(kind ?: AlertKind.PRE_ADHAN, now, next?.prayer, next?.at, preAdhan.firstMinutes.takeIf { it > 0 } ?: preAdhan.secondMinutes.coerceAtLeast(1), suhoorMinutes())
        }
        if (alert.kind == AlertKind.PRAYER || alert.kind == AlertKind.IFTAR) {
            overlay.hide()
            adhan.show(texts.adhan(alert), PREVIEW_ADHAN_SECONDS)
        } else {
            overlay.show(texts.content(alert), ResumeWait.appliesTo(alert.kind))
        }
        playSound(alert)
    }

    /**
     * The TV's own suhoor alarm, where the TV can turn itself on. With Home Assistant set up for it, HA sends a
     * Wake-on-LAN instead (it works on every TV with Wake-on-LAN), so the app leaves it to HA.
     */
    private fun scheduleTvWake(today: nl.majikan.nidaconnect.tv.domain.PrayerDay, tomorrow: nl.majikan.nidaconnect.tv.domain.PrayerDay?) {
        val at = nl.majikan.nidaconnect.tv.domain.TvWakePlan.next(ZonedDateTime.now(clock), today, tomorrow, ramadanChoices().tvWakeMinutes)
        container.tvWaker.schedule(at?.toInstant()?.toEpochMilli())
    }

    private fun ramadanChoices(): RamadanSettings = container.settings.load().ramadan
    private fun suhoorMinutes(): Int = ramadanChoices().suhoorMinutes

    /** The adhan itself gets the large card; reminders, imsak and the rest the small one in the corner. */
    private fun show(alert: Alert) {
        if (alert.kind == AlertKind.PRAYER || alert.kind == AlertKind.IFTAR) {
            overlay.hide()
            adhan.show(texts.adhan(alert))
        } else {
            overlay.show(texts.content(alert), ResumeWait.appliesTo(alert.kind))
        }
        playSound(alert)
    }

    /** Standalone only: with Home Assistant, Nida plays the adhan on the speakers it is set up for. */
    private fun playSound(alert: Alert) {
        val settings = container.settings.load()
        // The tarhim is the TV's own Ramadan choice: it plays on the TV also with Home Assistant (Nida has no tarhim).
        if (alert.kind == AlertKind.TARHIM) {
            scope.launch {
                val id = container.sounds.tarhimId(settings.ramadan.tarhimSound) ?: return@launch
                container.sounds.fetch(id)?.let { container.player.play(it, settings.standalone.sound.volume) }
            }
            return
        }
        // Suhoor too: its own Ramadan choice, on the TV in both modes (the choice can be no sound).
        if (alert.kind == AlertKind.SUHOOR) {
            scope.launch {
                val s = settings.standalone.sound
                val id = SuhoorSound.idToPlay(settings.ramadan.suhoorSound, container.sounds.catalog()) ?: return@launch
                container.sounds.fetch(id)?.let { container.player.play(it, s.volume) }
            }
            return
        }
        val sound = settings.standalone.sound
        if (settings.source != PrayerSource.STANDALONE || !sound.play) return
        val kind = alert.soundKind() ?: return
        val id = sound.idFor(kind, container.translator.language)
        scope.launch {
            val file = container.sounds.fetch(id) ?: return@launch
            container.player.play(file, sound.volume)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOn) }
        container.prefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
        feed.stop()
        overlay.hide()
        adhan.close(keepPaused = false)
        container.player.stop()
        scope.cancel()
        super.onDestroy()
    }

    private fun reload() {
        if (!container.alertsWanted) { stopSelf(); return }
        feed.restart()
    }

    /** Waits for the next card, at most a minute at a time, so a changed clock or a new day is picked up. */
    private suspend fun watch() {
        feed.state.collectLatest { s ->
            val today = s.today ?: return@collectLatest
            val preAdhan = s.preAdhan ?: container.standalonePreAdhan
            val cards = container.alertPlanner.plan(today, s.tomorrow, preAdhan, ramadanChoices())
            scheduleTvWake(today, s.tomorrow)
            while (true) {
                val now = ZonedDateTime.now(clock)
                val next = container.alertPlanner.next(now, cards, container.alerts.shown()) ?: break
                val wait = Duration.between(now, next.at)
                if (wait.isNegative || wait.isZero) {
                    container.alerts.markShown(next.key)
                    // A TV in standby gets no card; it would only be seen later, out of date.
                    if (getSystemService(PowerManager::class.java).isInteractive) show(next)
                } else {
                    delay(wait.toMillis().coerceAtMost(MAX_WAIT_MILLIS))
                }
            }
        }
    }

    private fun goForeground() {
        val channel = NotificationChannel(CHANNEL, container.translator.t("tv.alert.channel"), NotificationManager.IMPORTANCE_MIN)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(container.translator.t("tv.alert.running"))
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL = "alerts"
        private const val NOTIFICATION_ID = 1
        private const val MAX_WAIT_MILLIS = 60_000L
        private const val PREVIEW_ADHAN_SECONDS = 10
        /** Woken this long before imsak (at most the 60 minutes HA can wake, with room) brings the dashboard forward. */
        private const val SUHOOR_WAKE_WINDOW_MINUTES = 75L
        private const val ACTION_PREVIEW = "nl.majikan.nidaconnect.tv.PREVIEW_ALERT"
        private const val EXTRA_KIND = "kind"

        /** Shows a sample notification now, over whatever is on screen. */
        fun preview(context: Context, kind: AlertKind) {
            val intent = Intent(context, AlertService::class.java).setAction(ACTION_PREVIEW).putExtra(EXTRA_KIND, kind.name)
            runCatching { context.startForegroundService(intent) }
        }
        private val WATCHED = setOf("source", "standalone.place.name", "standalone.method", "ha.credential", "alerts.enabled",
            "standalone.preAdhan.first", "standalone.preAdhan.secondEnabled", "standalone.preAdhan.second", "standalone.preAdhan.prayers",
            "ramadan.suhoorMinutes", "ramadan.imsakAlert", "ramadan.iftarCard", "ramadan.tvWakeMinutes", "ramadan.tarhimMinutes")

        /** Starts the service when alerts are on and a source is set up, otherwise stops it. */
        fun sync(context: Context, wanted: Boolean) {
            val intent = Intent(context, AlertService::class.java)
            if (wanted) runCatching { context.startForegroundService(intent) } else context.stopService(intent)
        }
    }
}
