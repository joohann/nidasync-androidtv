package nl.majikan.nidaconnect.tv.ui

import android.view.View
import android.text.TextUtils
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.majikan.nidaconnect.tv.BuildConfig
import nl.majikan.nidaconnect.tv.alerts.AlertService
import nl.majikan.nidaconnect.tv.alerts.OverlayPermission
import nl.majikan.nidaconnect.tv.dream.ScreensaverPreview
import nl.majikan.nidaconnect.tv.domain.TestScene
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {

    private val container by lazy { AppContainer(applicationContext) }

    /**
     * The system clock. Debug builds only: start with `--es demoTime 2027-02-21T17:26:00` to see another moment,
     * for example Ramadan. Release builds ignore it.
     */
    private val overlayPermission by lazy { OverlayPermission(this) }
    private val screensaverSystem by lazy { ScreensaverSystem(this) }

    /** Test mode: Ramadan by day shows the afternoon, night 27 the late evening; otherwise the real clock. */
    private fun sceneClock(scene: TestScene): Clock {
        val hour = when (scene) {
            TestScene.RAMADAN_DAY -> TestScene.DAY_HOUR
            TestScene.RAMADAN_NIGHT -> TestScene.NIGHT_HOUR
            else -> return clock
        }
        val target = LocalDateTime.now(clock).withHour(hour).withMinute(30)
        return Clock.offset(clock, Duration.between(LocalDateTime.now(clock), target))
    }

    private fun sceneDay(scene: TestScene): Int? = when (scene) {
        TestScene.RAMADAN_DAY -> TestScene.RAMADAN_DAY_NUMBER
        TestScene.RAMADAN_NIGHT -> TestScene.RAMADAN_NIGHT_DAY_NUMBER
        else -> null
    }
    private val clock: Clock by lazy {
        val demo = intent.getStringExtra("demoTime")?.takeIf { BuildConfig.DEBUG }
            ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        if (demo == null) Clock.systemDefaultZone()
        else Clock.offset(Clock.systemDefaultZone(), Duration.between(LocalDateTime.now(), demo))
    }

    /** Debug builds only: `--ez demoEid true` shows the dashboard as on 1 Shawwal. */
    private val demoEid: Boolean by lazy { BuildConfig.DEBUG && intent.getBooleanExtra("demoEid", false) }

    /** Debug builds only: `--ei demoRamadan 14` shows the dashboard as on that day of Ramadan. */
    private val demoRamadanDay: Int? by lazy { intent.getIntExtra("demoRamadan", 0).takeIf { BuildConfig.DEBUG && it in 1..30 } }

    private val vm: MainViewModel by lazy {
        ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MainViewModel(
                    container.source, container.placeSearch, container.settings, container.credentials,
                    container.discovery, container.login, container.clients, { container.translator.language },
                    clock, container.standalonePreAdhan, container.alerts, container.languages, container.sounds, container.backgrounds, container.ownPhotos, container.photoReceiver, container::uploadPage, container.player,
                    container.tvWaker, container.live, container.liveCatalog,
                ) as T
        })[MainViewModel::class.java]
    }

    companion object {
        /** Set when the TV's own alarm brings the dashboard up from standby (suhoor, or the self-test). */
        const val EXTRA_WAKE = "wake"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(EXTRA_WAKE, false)) turnScreenOn()
        // A dashboard on the wall: keep the screen on while it is in front.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!vm.back()) finish()
            }
        })

        val tr = container.translator
        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            // A new language redraws everything, right to left for Arabic.
            key(state.language) {
            val rtl = TextUtils.getLayoutDirectionFromLocale(tr.locale) == View.LAYOUT_DIRECTION_RTL
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            // Start or stop the background alerts whenever what they depend on changes.
            LaunchedEffect(state.settings, state.signedInTo, state.alertsEnabled) { AlertService.sync(this@MainActivity, container.alertsWanted) }
            // Allowed with adb while this screen is open: there is no way back to the app then that would notice it.
            LaunchedEffect(state.screen, state.cardPermission) {
                while (state.cardPermission.noScreen && (state.screen == Screen.ALERTS || state.screen == Screen.SETTINGS)) {
                    kotlinx.coroutines.delay(PERMISSION_CHECK_MILLIS)
                    vm.setCardPermission(overlayPermission.state())
                }
            }
            // Once a year, from Maghrib on the day before Ramadan: the Ramadan setup over the dashboard.
            LaunchedEffect(state.screen, state.today, state.ramadanStart) {
                while (state.screen == Screen.DASHBOARD) {
                    vm.checkRamadanSetup(java.time.ZonedDateTime.now(clock))
                    kotlinx.coroutines.delay(RAMADAN_SETUP_CHECK_MILLIS)
                }
            }
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            when (state.screen) {
                Screen.WELCOME -> WelcomeScreen(state, tr, vm)
                Screen.SOURCE -> SourceScreen(state, tr, vm)
                Screen.ALERTS -> AlertsScreen(state, tr, vm, overlayPermission.adbCommand, onOpenPermission = overlayPermission::openScreen)
                Screen.SOUND -> SoundScreen(state, tr, vm)
                Screen.DONE -> DoneScreen(state, tr, vm)
                Screen.BACKGROUNDS -> BackgroundsScreen(state, tr, vm, BuildConfig.CONTACT_URL)
                Screen.OWN_PHOTO -> OwnPhotoScreen(state, tr, vm)
                Screen.SCREENSAVER_PREVIEW -> ScreensaverPreview(state, container, clock, tr, vm::closeScreensaverPreview)
                Screen.TEST_MENU -> TestMenuScreen(state, tr, vm) { AlertService.preview(this@MainActivity, it) }
                Screen.RAMADAN_SETUP -> RamadanSetupScreen(state, tr, vm) { AlertService.preview(this@MainActivity, it) }
                Screen.LIVE_STATIONS -> LiveStationsScreen(state, tr, vm)
                Screen.PLACE -> PlaceScreen(state, tr, vm)
                Screen.CONNECT -> ConnectScreen(state, tr, vm)
                Screen.LOGIN -> LoginScreen(state, tr, vm)
                Screen.SETTINGS -> SettingsScreen(state, tr, vm, onForget = { vm.forget(container.tokenApi::revokeCredential) }, permissionCommand = overlayPermission.adbCommand, onOpenPermission = overlayPermission::openScreen,
                    onTestAlert = { nl.majikan.nidaconnect.tv.alerts.AlertService.preview(this@MainActivity, it) },
                    screensaver = screensaverSystem)
                Screen.DASHBOARD -> DashboardScreen(state, container.schedule, vm.preAdhan, sceneClock(state.settings.testScene), tr, container.scenes, vm::backgroundFile, vm::backgroundInfo,
                    demoRamadanDay ?: RAMADAN_PREVIEW_DAY.takeIf { state.ramadanPreview } ?: sceneDay(state.settings.testScene),
                    preview = state.ramadanPreview, demoEid = demoEid || state.settings.testScene == TestScene.EID,
                    testMode = state.settings.testScene != TestScene.OFF, onToggleLive = vm::toggleLivePause, onStepLive = vm::stepLiveStation) { vm.show(Screen.SETTINGS) }
            }
            if (state.wakeTestDialog) WakeTestDialog(state, tr, vm)
            }
            }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_WAKE, false)) turnScreenOn()
    }

    /** Woken as an alarm clock: turn the screen on and show over the lock screen. */
    private fun turnScreenOn() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) { setTurnScreenOn(true); setShowWhenLocked(true) }
        else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
    }

    // The live recitation plays while the app is in front (when it is switched on).
    override fun onStart() {
        super.onStart()
        container.live.hold(nl.majikan.nidaconnect.tv.live.LivePlayer.Holder.APP, true)
    }

    override fun onStop() {
        container.live.hold(nl.majikan.nidaconnect.tv.live.LivePlayer.Holder.APP, false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        vm.refreshWakeTest()
        vm.setCardPermission(overlayPermission.state())
    }
}

/** "View Ramadan" in the settings shows this day: one of the odd nights of the last ten, to see everything. */
private const val RAMADAN_PREVIEW_DAY = 27

/** How often an open settings screen looks whether the permission came in through adb. */
private const val PERMISSION_CHECK_MILLIS = 2_000L

/** How often the dashboard checks whether the Ramadan setup is due (it starts at Maghrib). */
private const val RAMADAN_SETUP_CHECK_MILLIS = 60_000L
