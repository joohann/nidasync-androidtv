package nl.majikan.nidaconnect.tv.ui

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import nl.majikan.nidaconnect.tv.domain.SuhoorSound
import nl.majikan.nidaconnect.tv.domain.AppLanguage
import nl.majikan.nidaconnect.tv.data.LanguageStore
import nl.majikan.nidaconnect.tv.domain.RamadanCountdown
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.majikan.nidaconnect.tv.data.Connection
import nl.majikan.nidaconnect.tv.data.AlertStore
import nl.majikan.nidaconnect.tv.data.CredentialStore
import nl.majikan.nidaconnect.tv.data.HaSnapshot
import nl.majikan.nidaconnect.tv.data.HomeAssistantClient
import nl.majikan.nidaconnect.tv.data.LoginFailedException
import nl.majikan.nidaconnect.tv.data.PhoneLogin
import nl.majikan.nidaconnect.tv.data.PlaceSearch
import nl.majikan.nidaconnect.tv.data.PrayerTimesSource
import nl.majikan.nidaconnect.tv.data.RejectedException
import nl.majikan.nidaconnect.tv.data.ServerDiscovery
import nl.majikan.nidaconnect.tv.data.SettingsStore
import nl.majikan.nidaconnect.tv.domain.AppSettings
import nl.majikan.nidaconnect.tv.domain.CardPermission
import nl.majikan.nidaconnect.tv.domain.DiscoveredServer
import nl.majikan.nidaconnect.tv.domain.HaCredential
import nl.majikan.nidaconnect.tv.domain.NamedPlace
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.StandaloneSettings
import nl.majikan.nidaconnect.tv.domain.CatalogSound
import nl.majikan.nidaconnect.tv.domain.SoundKind
import nl.majikan.nidaconnect.tv.domain.SoundSettings
import nl.majikan.nidaconnect.tv.data.LibraryState
import nl.majikan.nidaconnect.tv.data.BackgroundLibrary
import nl.majikan.nidaconnect.tv.data.BackgroundLibraryState
import nl.majikan.nidaconnect.tv.data.OwnPhotos
import nl.majikan.nidaconnect.tv.data.PhotoReceiver
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot
import nl.majikan.nidaconnect.tv.domain.BackgroundChoice
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.AlertPreview
import nl.majikan.nidaconnect.tv.domain.ScreensaverStyle
import nl.majikan.nidaconnect.tv.domain.RamadanSettings
import nl.majikan.nidaconnect.tv.domain.TestScene
import nl.majikan.nidaconnect.tv.data.SoundLibrary
import nl.majikan.nidaconnect.tv.alerts.SoundPlayer
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.estimateNext
import kotlinx.coroutines.TimeoutCancellationException
import java.time.Clock
import java.time.LocalDate

/** Calculation methods offered, Nida's default first; the same list as the Mac and Windows apps. */
val METHODS = listOf(3, 2, 4, 5, 1, 0, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23)

/** Minutes for the first pre-adhan (0 is off) and the second, as on the Mac and Windows. */
val FIRST_PRE_ADHAN_CHOICES = listOf(0, 5, 10, 15, 20, 25, 30, 45, 60)
val SECOND_PRE_ADHAN_CHOICES = listOf(5, 10, 15, 20, 30)

/** The element [direction] places after [current], going round; the first when [current] is not in the list. */
fun <T> List<T>.step(current: T, direction: Int): T {
    val i = indexOf(current)
    return if (i < 0) first() else this[Math.floorMod(i + direction, size)]
}

/** The "own photo" screen. Value object. */
data class OwnPhotoState(
    val slot: BackgroundSlot = BackgroundSlot.DAY,
    val url: String? = null,
    val received: String? = null,
    val failed: Boolean = false,
)

enum class Screen { WELCOME, SOURCE, PLACE, CONNECT, LOGIN, ALERTS, SOUND, DONE, DASHBOARD, SETTINGS, BACKGROUNDS, OWN_PHOTO, SCREENSAVER_PREVIEW, TEST_MENU, RAMADAN_SETUP, LIVE_STATIONS }

data class PlaceSearchState(
    val query: String = "",
    val results: List<NamedPlace> = emptyList(),
    val searching: Boolean = false,
    val failed: Boolean = false,
    val searched: Boolean = false,
)

data class ConnectState(
    val servers: List<DiscoveredServer> = emptyList(),
    val manualAddress: String = "",
    val invalidAddress: Boolean = false,
)

/** The QR sign-in: the URL to show, or the reason it failed (a string key). */
data class LoginState(val server: String = "", val url: String? = null, val errorKey: String? = null)

data class UiState(
    val screen: Screen,
    val settings: AppSettings,
    val signedInTo: String? = null,
    val standaloneToday: PrayerDay? = null,
    val standaloneTomorrow: PrayerDay? = null,
    val standaloneFailed: Boolean = false,
    val standaloneRamadanStart: LocalDate? = null,
    /** The language in use; null is the TV's system language. */
    val language: String? = null,
    /** Just changed the language on the settings screen: keep the focus on that button. */
    val focusLanguage: Boolean = false,
    /** Back from the background picker: the focus returns to the background row. */
    val focusBackground: Boolean = false,
    /** Back from the screensaver preview: focus returns to its row. */
    val focusScreensaver: Boolean = false,
    /** Back from "choose stations": focus returns to its row. */
    val focusLive: Boolean = false,
    /** The dashboard as in Ramadan, opened from the settings to see it outside Ramadan. */
    val ramadanPreview: Boolean = false,
    /** The page of the Ramadan setup while it is open (also while its dashboard preview shows); -1: closed. */
    val ramadanSetupStep: Int = -1,
    /** Which kind of notification the "test notification" row shows. */
    val previewAlert: AlertKind = AlertKind.PRE_ADHAN,
    /** The background library (pictures for the dashboard). */
    val backgroundLibrary: BackgroundLibraryState = BackgroundLibraryState(),
    /** Photos sent from a phone, newest first. */
    val ownPhotos: List<String> = emptyList(),
    /** The "own photo" screen: the address for the QR code, the photo that came in, or that it could not start. */
    val ownPhoto: OwnPhotoState = OwnPhotoState(),
    val ha: HaSnapshot = HaSnapshot(),
    /** The self-test "can this TV turn itself on". */
    val wakeTest: nl.majikan.nidaconnect.tv.domain.WakeTestResult = nl.majikan.nidaconnect.tv.domain.WakeTestResult.NOT_TESTED,
    /** When the running self-test's alarm goes off (epoch millis), for the countdown. */
    val wakeTestDue: Long = 0,
    /** The self-test's message is on screen: "turn the TV off now" while it runs, then the result once. */
    val wakeTestDialog: Boolean = false,
    val search: PlaceSearchState = PlaceSearchState(),
    val connect: ConnectState = ConnectState(),
    val login: LoginState = LoginState(),
    val alertsEnabled: Boolean = false,
    val cardPermission: CardPermission = CardPermission.ASK,
    val alertsPausePlayback: Boolean = true,
    /** Going through the setup steps (first launch, or "run setup again"): pages show dots, Back and Next. */
    val setup: Boolean = false,
    /** The source picked during setup, before it is saved. */
    val setupSource: PrayerSource? = null,
    /** The Nida sound library (standalone sound). */
    val library: LibraryState = LibraryState(),
    /** The sound being previewed from the settings, if any. */
    val previewing: SoundKind? = null,
    /** The live recitation as it plays now (the dashboard label), and the stations to choose from. */
    val live: nl.majikan.nidaconnect.tv.live.LivePlayer.State = nl.majikan.nidaconnect.tv.live.LivePlayer.State(),
    val liveStations: List<nl.majikan.nidaconnect.tv.domain.LiveStation> = emptyList(),
) {
    /** The steps of the setup for the source being set up, as on the Mac and Windows; the dots under each page. */
    val setupSteps: List<Screen> get() =
        if ((setupSource ?: settings.source) == PrayerSource.STANDALONE) SETUP_STANDALONE else SETUP_HOME_ASSISTANT

    /** The first of the next Ramadan and from how many days before the countdown shows, from the source in use. */
    val ramadanStart: LocalDate? get() = if (settings.source == PrayerSource.HOME_ASSISTANT) ha.ramadanStart else standaloneRamadanStart
    val ramadanCountdownDays: Int get() =
        if (settings.source == PrayerSource.HOME_ASSISTANT) ha.ramadanCountdownDays else settings.standalone.ramadanCountdownDays
    val today: PrayerDay? get() = if (settings.source == PrayerSource.HOME_ASSISTANT) ha.today else standaloneToday
    val tomorrow: PrayerDay? get() = if (settings.source == PrayerSource.HOME_ASSISTANT) ha.today?.estimateNext() else standaloneTomorrow
    val loadFailed: Boolean get() = if (settings.source == PrayerSource.HOME_ASSISTANT) ha.connection != Connection.CONNECTING && ha.connection != Connection.CONNECTED else standaloneFailed
}

private val SETUP_HOME_ASSISTANT = listOf(Screen.WELCOME, Screen.SOURCE, Screen.CONNECT, Screen.LOGIN, Screen.ALERTS, Screen.DONE)
private val SETUP_STANDALONE = listOf(Screen.WELCOME, Screen.SOURCE, Screen.PLACE, Screen.ALERTS, Screen.SOUND, Screen.DONE)

/** Factory for a Home Assistant connection, so the view model does not build network objects itself. */
fun interface ClientFactory {
    fun create(credential: HaCredential, scope: kotlinx.coroutines.CoroutineScope): HomeAssistantClient
}

/** Holds what the screens show, loads prayer times and runs the sign-in; the screens only draw and forward keys. */
class MainViewModel(
    private val source: PrayerTimesSource,
    private val placeSearch: PlaceSearch,
    private val store: SettingsStore,
    private val credentials: CredentialStore,
    private val discovery: ServerDiscovery,
    private val login: PhoneLogin,
    private val clients: ClientFactory,
    private val language: () -> String,
    private val clock: Clock,
    val standalonePreAdhan: PreAdhan,
    private val alerts: AlertStore,
    private val languages: LanguageStore,
    private val sounds: SoundLibrary,
    private val backgrounds: BackgroundLibrary,
    private val ownPhotos: OwnPhotos,
    private val photoReceiver: PhotoReceiver,
    private val uploadPage: () -> String,
    private val player: SoundPlayer,
    private val waker: nl.majikan.nidaconnect.tv.wake.TvWaker,
    private val live: nl.majikan.nidaconnect.tv.live.LivePlayer,
    private val liveCatalog: nl.majikan.nidaconnect.tv.live.LiveCatalog,
) : ViewModel() {

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<UiState> = _state

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var discoveryJob: Job? = null
    private var loginJob: Job? = null
    private var client: HomeAssistantClient? = null
    private var clientJob: Job? = null

    private fun initialState(): UiState {
        val settings = store.load()
        val credential = credentials.load()
        val screen = when {
            settings.source == PrayerSource.HOME_ASSISTANT && credential != null -> Screen.DASHBOARD
            settings.source == PrayerSource.STANDALONE && settings.standalone.place != null -> Screen.DASHBOARD
            else -> Screen.SOURCE
        }
        return UiState(if (screen == Screen.SOURCE) Screen.WELCOME else screen, settings, signedInTo = credential?.server,
            alertsEnabled = alerts.enabled, alertsPausePlayback = alerts.pausePlayback, setup = screen == Screen.SOURCE)
    }

    init {
        startSource()
        viewModelScope.launch { sounds.state.collect { lib -> _state.update { it.copy(library = lib) } } }
        viewModelScope.launch { backgrounds.state.collect { lib -> _state.update { it.copy(backgroundLibrary = lib) } } }
        viewModelScope.launch { live.state.collect { l -> _state.update { it.copy(live = l) } } }
        viewModelScope.launch { liveCatalog.stations.collect { l -> _state.update { it.copy(liveStations = l) } } }
        // The chosen pictures come along on every start, so the dashboard has them even after an update.
        viewModelScope.launch {
            val b = _state.value.settings.backgrounds
            listOfNotNull(b.day, b.evening).forEach { backgrounds.fetch(it) }
        }
        // The language follows Nida (with Home Assistant) or the standalone choice; the screens and the alerts read it.
        viewModelScope.launch {
            _state.map(::wantedLanguage).distinctUntilChanged().collect { wanted ->
                val tag = wanted.getOrElse { languages.active }
                languages.active = tag
                _state.update { it.copy(language = tag) }
            }
        }
    }

    /** The language to use, or a failure meaning "keep the current one" (Nida's settings have not arrived yet). */
    private fun wantedLanguage(s: UiState): Result<String?> = when {
        s.settings.source == PrayerSource.HOME_ASSISTANT && s.ha.settingsLoaded ->
            Result.success(AppLanguage.fromNida(s.ha.nidaLanguage))
        s.settings.source == PrayerSource.HOME_ASSISTANT -> Result.failure(IllegalStateException("not loaded"))
        else -> Result.success(AppLanguage.standalone(s.settings.standalone.language))
    }

    /** Standalone: the next (+1) or previous (-1) language: automatic, then each language the TV has. */
    fun stepLanguage(direction: Int) {
        val choices = listOf(AppLanguage.AUTO) + AppLanguage.SUPPORTED
        updateStandalone(focusLanguage = true) { it.copy(language = choices.step(it.language, direction)) }
    }

    /** Standalone: the next or previous calculation method, in the order of the Mac and Windows apps. */
    fun stepMethod(direction: Int) {
        val s = _state.value.settings
        apply(s.copy(standalone = s.standalone.copy(method = METHODS.step(s.standalone.method, direction))), screen = Screen.SETTINGS)
    }

    /** Standalone: the next or previous choice of days before Ramadan for the countdown (7, 14, 30 … 180). */
    fun stepRamadanCountdown(direction: Int) =
        updateStandalone { it.copy(ramadanCountdownDays = RamadanCountdown.CHOICES.step(it.ramadanCountdownDays, direction)) }

    /** Saves a standalone change that needs no reload of the times. */
    private fun updateStandalone(focusLanguage: Boolean = false, change: (StandaloneSettings) -> StandaloneSettings) {
        val s = _state.value.settings
        val updated = s.copy(standalone = change(s.standalone))
        store.save(updated)
        _state.update { it.copy(settings = updated, focusLanguage = focusLanguage) }
    }

    /** Goes through the setup steps again, from the welcome. */
    fun runSetup() {
        _state.update { it.copy(setup = true, setupSource = null) }
        show(Screen.WELCOME)
    }

    /** Next in the setup: the step after this one, the dashboard after the last. */
    fun setupNext() {
        val s = _state.value
        val steps = s.setupSteps
        val next = steps.getOrNull(steps.indexOf(s.screen) + 1)
        if (next == null) finishSetup() else show(next)
    }

    fun finishSetup() {
        _state.update { it.copy(setup = false, setupSource = null) }
        show(Screen.DASHBOARD)
    }

    /** Where a step that completes the source (place chosen, signed in) goes: on in the setup, else the dashboard. */
    private fun afterSource(): Screen = if (_state.value.setup) Screen.ALERTS else Screen.DASHBOARD

    val preAdhan: PreAdhan get() = _state.value.ha.preAdhan.takeIf { _state.value.settings.source == PrayerSource.HOME_ASSISTANT }
        ?: _state.value.settings.standalone.preAdhan

    // Backgrounds of the dashboard, from the nidāsync library

    fun loadBackgrounds() {
        _state.update { it.copy(ownPhotos = ownPhotos.ids()) }
        viewModelScope.launch { backgrounds.load() }
    }

    private var photoSession: PhotoReceiver.Session? = null

    /** Opens the "own photo" screen for a slot and starts listening for the phone. */
    fun openOwnPhoto(slot: BackgroundSlot) {
        show(Screen.OWN_PHOTO)
        _state.update { it.copy(ownPhoto = OwnPhotoState(slot = slot)) }
        viewModelScope.launch {
            val session = runCatching {
                photoReceiver.open(viewModelScope, uploadPage) { bytes ->
                    val b = _state.value.settings.backgrounds
                    val id = ownPhotos.save(bytes, setOfNotNull(b.day, b.evening)) ?: return@open false
                    _state.update { it.copy(ownPhotos = ownPhotos.ids(), ownPhoto = it.ownPhoto.copy(received = id)) }
                    true
                }
            }.getOrNull()
            if (_state.value.screen != Screen.OWN_PHOTO) { session?.close(); return@launch }
            photoSession = session
            _state.update { it.copy(ownPhoto = it.ownPhoto.copy(url = session?.url, failed = session == null)) }
        }
    }

    /** Uses the photo that came in for a slot, and returns to the picker. */
    fun useOwnPhoto(slot: BackgroundSlot) {
        val id = _state.value.ownPhoto.received ?: return
        chooseBackground(slot, id)
        show(Screen.BACKGROUNDS)
    }

    /** Saves the order of the own photos, as arranged in the picker. */
    fun reorderOwnPhotos(ids: List<String>) {
        ownPhotos.reorder(ids)
        _state.update { it.copy(ownPhotos = ownPhotos.ids()) }
    }

    /** Deletes an own photo; where it was in use the standard background takes its place. */
    fun deleteOwnPhoto(id: String) {
        ownPhotos.delete(id)
        val s = _state.value.settings
        var b = s.backgrounds
        if (b.day == id) b = b.with(BackgroundSlot.DAY, null)
        if (b.evening == id) b = b.with(BackgroundSlot.EVENING, null)
        val updated = s.copy(backgrounds = b)
        if (updated != s) store.save(updated)
        _state.update { it.copy(settings = updated, ownPhotos = ownPhotos.ids()) }
    }

    /** Waits for another photo from the phone. */
    fun anotherOwnPhoto() = _state.update { it.copy(ownPhoto = it.ownPhoto.copy(received = null)) }

    private fun closeOwnPhoto() {
        photoSession?.close()
        photoSession = null
    }

    fun backgroundFile(id: String?): java.io.File? = id?.let { backgrounds.file(it) }
    fun backgroundThumb(id: String?): java.io.File? = id?.let { backgrounds.thumb(it) ?: backgrounds.file(it) }
    fun backgroundInfo(id: String?) = id?.let { backgrounds.find(it) }

    fun stepPreviewAlert(direction: Int) = _state.update {
        val inRamadan = it.today?.hijri?.isRamadan == true
        it.copy(previewAlert = AlertPreview.kinds(inRamadan).step(AlertPreview.shown(it.previewAlert, inRamadan), direction))
    }

    // Live recitation (sound only); the player follows the saved settings by itself.

    private fun updateLive(change: (nl.majikan.nidaconnect.tv.domain.LiveRecitationSettings) -> nl.majikan.nidaconnect.tv.domain.LiveRecitationSettings) {
        val s = _state.value.settings
        val updated = s.copy(live = change(s.live))
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun loadLiveStations() {
        viewModelScope.launch { liveCatalog.load(language()) }
    }

    fun toggleLive() = updateLive { it.copy(enabled = !it.enabled) }
    fun toggleLiveAutoStart() = updateLive { it.copy(autoStart = !it.autoStart) }
    fun toggleLivePauseForCards() = updateLive { it.copy(pauseForCards = !it.pauseForCards) }
    fun toggleLiveInScreensaver() = updateLive { it.copy(inScreensaver = !it.inScreensaver) }
    fun stepLiveVolume(direction: Int) = updateLive {
        it.copy(volume = nl.majikan.nidaconnect.tv.domain.LiveRecitationSettings.VOLUME_STEPS.step(it.volume, direction))
    }

    /** The stations to switch between: the chosen ones (until chosen, the defaults). */
    fun liveRotation(): List<nl.majikan.nidaconnect.tv.domain.LiveStation> =
        liveCatalog.rotation(_state.value.settings.live.selected, language())

    fun liveSelection(): Set<String> = liveCatalog.selection(_state.value.settings.live.selected, language())

    fun stepLiveStation(direction: Int) {
        val rotation = liveRotation().map { it.id }.ifEmpty { return }
        val now = nl.majikan.nidaconnect.tv.domain.LiveStations.current(_state.value.settings.live.station, liveRotation())
        updateLive { it.copy(station = rotation.step(now, direction)) }
    }

    /** "Choose stations": a station on or off. */
    fun toggleLiveStation(id: String) {
        val now = liveSelection()
        updateLive { it.copy(selected = if (id in now) now - id else now + id) }
    }

    /** "Choose stations": all of a group on, or all off. */
    fun setLiveGroup(group: nl.majikan.nidaconnect.tv.domain.LiveGroup, on: Boolean) {
        val ids = _state.value.liveStations.filter { it.group == group }.map { it.id }.toSet()
        val now = liveSelection()
        updateLive { it.copy(selected = if (on) now + ids else now - ids) }
    }

    /** The Play/Pause key on the dashboard. */
    fun toggleLivePause() = live.togglePause()

    private fun updateRamadan(change: (RamadanSettings) -> RamadanSettings) {
        val s = _state.value.settings
        val updated = s.copy(ramadan = change(s.ramadan))
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun stepSuhoor(direction: Int) = updateRamadan { it.copy(suhoorMinutes = RamadanSettings.SUHOOR_STEPS.step(it.suhoorMinutes, direction)) }
    fun toggleDua() = updateRamadan { it.copy(dua = !it.dua) }
    fun toggleQadr() = updateRamadan { it.copy(qadr = !it.qadr) }
    fun toggleImsakAlert() = updateRamadan { it.copy(imsakAlert = !it.imsakAlert) }
    fun toggleIftarCard() = updateRamadan { it.copy(iftarCard = !it.iftarCard) }
    fun toggleRamadanTimes() = updateRamadan { it.copy(showTimes = !it.showTimes) }
    fun stepTarhim(direction: Int) = updateRamadan { it.copy(tarhimMinutes = RamadanSettings.TARHIM_STEPS.step(it.tarhimMinutes, direction)) }

    /** The library's tarhim sounds (type "tarhim"); empty until the library has any. */
    fun tarhimChoices(): List<String> = _state.value.library.sounds.filter { it.isTarhim }.map { it.id }

    /** The suhoor sound choices ([SuhoorSound]). */
    fun suhoorChoices(): List<String> = SuhoorSound.choices(_state.value.library.sounds)

    fun stepSuhoorSound(direction: Int) {
        val now = SuhoorSound.current(_state.value.settings.ramadan.suhoorSound, _state.value.library.sounds)
        stopPreview()
        updateRamadan { it.copy(suhoorSound = suhoorChoices().step(now, direction)) }
    }

    fun stepTarhimSound(direction: Int) {
        val choices = tarhimChoices().ifEmpty { return }
        val now = _state.value.settings.ramadan.tarhimSound?.takeIf { it in choices } ?: choices.first()
        stopPreview()
        updateRamadan { it.copy(tarhimSound = choices.step(now, direction)) }
    }

    fun stepOwnTvWake(direction: Int) = updateRamadan { it.copy(tvWakeMinutes = RamadanSettings.WAKE_STEPS.step(it.tvWakeMinutes, direction)) }

    fun refreshWakeTest() {
        val result = waker.result()
        // A failed test switched the TV's own alarm off in the preferences; keep the settings here in step.
        if (result == nl.majikan.nidaconnect.tv.domain.WakeTestResult.FAILED && _state.value.settings.ramadan.tvWakeMinutes != 0) {
            updateRamadan { it.copy(tvWakeMinutes = 0) }
        }
        val dialog = result == nl.majikan.nidaconnect.tv.domain.WakeTestResult.RUNNING ||
            (result != nl.majikan.nidaconnect.tv.domain.WakeTestResult.NOT_TESTED && !waker.resultSeen())
        _state.update { it.copy(wakeTest = result, wakeTestDue = waker.testDue(), wakeTestDialog = dialog) }
    }

    /** Starts the self-test; a message asks to turn the TV off and counts down to the moment it should come back on. */
    fun startWakeTest() {
        waker.startTest()
        refreshWakeTest()
    }

    /** Closes the self-test message: stops a running test, or marks the result as read. */
    fun closeWakeTest() {
        if (_state.value.wakeTest == nl.majikan.nidaconnect.tv.domain.WakeTestResult.RUNNING) waker.cancelTest() else waker.markSeen()
        refreshWakeTest()
    }

    /** The TV-wake minutes live in Home Assistant (it sends the Wake-on-LAN); this steps them there. */
    fun stepTvWake(direction: Int) {
        val current = _state.value.ha.tvWakeMinutes ?: return
        client?.setTvWakeMinutes(RamadanSettings.WAKE_STEPS.step(current, direction))
    }

    /** Shows the dashboard as on a day of Ramadan; Back returns to the settings. */
    // The Ramadan setup, once a year from Maghrib on the day before Ramadan; also from the settings and the test menu.

    /** "Later" closes it for now; it comes back the next time the app opens, until the end of the first day. */
    private var ramadanSetupLater = false
    /** Opened from the test menu: finishing it does not count for the real Ramadan. */
    private var ramadanSetupTest = false

    /** Opens the setup when it is due; called while the dashboard shows. */
    fun checkRamadanSetup(now: java.time.ZonedDateTime) {
        val s = _state.value
        if (ramadanSetupLater || s.screen != Screen.DASHBOARD || s.ramadanPreview || s.setup) return
        if (nl.majikan.nidaconnect.tv.domain.RamadanSetup.isDue(now, s.today, s.tomorrow, s.ramadanStart, s.settings.ramadan.setupDoneYear)) openRamadanSetup()
    }

    fun openRamadanSetup() = openRamadanSetup(test = false)
    fun openRamadanSetupTest() = openRamadanSetup(test = true)

    private fun openRamadanSetup(test: Boolean) {
        ramadanSetupTest = test
        loadLibrary()
        refreshWakeTest()
        _state.update { it.copy(ramadanSetupStep = 0) }
        show(Screen.RAMADAN_SETUP)
    }

    fun ramadanSetupNext() {
        val step = _state.value.ramadanSetupStep
        if (step >= nl.majikan.nidaconnect.tv.domain.RamadanSetup.LAST) return finishRamadanSetup()
        stopPreview()
        _state.update { it.copy(ramadanSetupStep = step + 1) }
    }

    fun ramadanSetupBack() {
        val step = _state.value.ramadanSetupStep
        if (step <= 0) return ramadanSetupLaterClose()
        stopPreview()
        _state.update { it.copy(ramadanSetupStep = step - 1) }
    }

    fun ramadanSetupLaterClose() {
        ramadanSetupLater = true
        closeRamadanSetup()
    }

    /** "Use the defaults" and "Done": the choices stay as they are, and the setup is done for this Ramadan. */
    fun finishRamadanSetup() {
        val s = _state.value
        val year = nl.majikan.nidaconnect.tv.domain.RamadanSetup.ramadanYear(s.today, s.tomorrow)
        if (year != null && !ramadanSetupTest) updateRamadan { it.copy(setupDoneYear = year) }
        closeRamadanSetup()
    }

    private fun closeRamadanSetup() {
        stopPreview()
        _state.update { it.copy(ramadanSetupStep = -1) }
        show(Screen.DASHBOARD)
    }

    /** The dashboard as on a Ramadan day, from the setup; Back returns to the setup. */
    fun previewRamadanFromSetup() {
        show(Screen.DASHBOARD)
        _state.update { it.copy(ramadanPreview = true) }
    }

    /** Sets the minutes HA wakes the TVs for suhoor (Wake-on-LAN). */
    fun setTvWake(minutes: Int) { client?.setTvWakeMinutes(minutes) }
    fun setSuhoor(minutes: Int) = updateRamadan { it.copy(suhoorMinutes = minutes) }
    fun setTarhim(minutes: Int) = updateRamadan { it.copy(tarhimMinutes = minutes) }
    fun setOwnTvWake(minutes: Int) = updateRamadan { it.copy(tvWakeMinutes = minutes) }

    fun previewRamadan() {
        show(Screen.DASHBOARD)
        _state.update { it.copy(ramadanPreview = true) }
    }

    private var versionTaps = 0
    private var lastVersionTap = 0L

    /** OK on the version: the 7th within a few seconds opens the hidden test menu. */
    fun tapVersion() {
        val now = System.currentTimeMillis()
        versionTaps = if (now - lastVersionTap < VERSION_TAP_WINDOW_MILLIS) versionTaps + 1 else 1
        lastVersionTap = now
        if (versionTaps >= VERSION_TAPS) { versionTaps = 0; show(Screen.TEST_MENU) }
    }

    fun stepTestScene(direction: Int) {
        val s = _state.value.settings
        val updated = s.copy(testScene = TestScene.ALL.step(s.testScene, direction))
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun closeScreensaverPreview() {
        show(Screen.SETTINGS)
        _state.update { it.copy(focusScreensaver = true) }
    }

    fun stepScreensaver(direction: Int) {
        val s = _state.value.settings
        val updated = s.copy(screensaver = ScreensaverStyle.ALL.step(s.screensaver, direction))
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun stepBackgroundDim(direction: Int) {
        val s = _state.value.settings
        val updated = s.copy(backgrounds = s.backgrounds.copy(dim = BackgroundChoice.DIM_STEPS.step(s.backgrounds.dim, direction)))
        store.save(updated)
        _state.update { it.copy(settings = updated) }
    }

    /** Chooses a picture for a slot (null: the standard scene); it is downloaded first, the choice follows once it is here. */
    fun chooseBackground(slot: BackgroundSlot, id: String?) {
        viewModelScope.launch {
            if (id != null && backgrounds.fetch(id) == null) return@launch
            val s = _state.value.settings
            val updated = s.copy(backgrounds = s.backgrounds.with(slot, id))
            store.save(updated)
            _state.update { it.copy(settings = updated) }
        }
    }

    // Standalone: sound from the Nida library, as on the Mac and Windows

    /** Loads the library for the sound choices; cheap when it is already there. */
    fun loadLibrary() {
        viewModelScope.launch { sounds.load() }
    }

    fun toggleSound() {
        updateStandalone { it.copy(sound = it.sound.copy(play = !it.sound.play)) }
        if (!_state.value.settings.standalone.sound.play) stopPreview()
    }

    /** The adhan of the day; the Fajr adhan follows the same voice when the library has it, as on Windows. */
    fun stepAdhan(direction: Int) = chooseSound(SoundKind.DAY, direction) { s, id ->
        val fajr = CatalogSound(id, "", SoundKind.DAY, "", "").fajrId
        s.copy(adhan = id, fajrAdhan = if (_state.value.library.sounds.any { it.id == fajr && it.kind == SoundKind.FAJR }) fajr else s.fajrAdhan)
    }

    fun stepFajrAdhan(direction: Int) = chooseSound(SoundKind.FAJR, direction) { s, id -> s.copy(fajrAdhan = id) }

    fun stepJingle(direction: Int) = chooseSound(SoundKind.JINGLE, direction) { s, id -> s.copy(jingle = id) }

    fun stepVolume(direction: Int) = updateStandalone { it.copy(sound = it.sound.copy(volume = SoundSettings.VOLUMES.step(it.sound.volume, direction))) }

    /** The choices for a kind: the library's sounds, and for the jingle first the Nida voice in the app's language. */
    fun soundChoices(kind: SoundKind): List<String> {
        val library = _state.value.library.sounds.filter { it.kind == kind }.map { it.id }
        return if (kind == SoundKind.JINGLE) {
            listOf(SoundSettings.LANGUAGE_JINGLE) + library.filterNot { it.startsWith(SoundSettings.LANGUAGE_JINGLE + "_") }
        } else library
    }

    private fun chooseSound(kind: SoundKind, direction: Int, change: (SoundSettings, String) -> SoundSettings) {
        val current = _state.value.settings.standalone.sound
        val choices = soundChoices(kind).ifEmpty { return }
        val now = when (kind) { SoundKind.DAY -> current.adhan; SoundKind.FAJR -> current.fajrAdhan; SoundKind.JINGLE -> current.jingle; SoundKind.TARHIM, SoundKind.SUHOOR, SoundKind.RAMADAN -> return }
        val chosen = choices.step(now, direction)
        stopPreview()
        updateStandalone { it.copy(sound = change(it.sound, chosen)) }
    }

    /** Plays the chosen sound of a kind at the chosen volume; pressing again stops it. */
    fun preview(kind: SoundKind) {
        if (_state.value.previewing == kind) return stopPreview()
        val sound = _state.value.settings.standalone.sound
        val id = if (kind == SoundKind.SUHOOR) {
            SuhoorSound.idToPlay(_state.value.settings.ramadan.suhoorSound, _state.value.library.sounds) ?: return
        } else if (kind == SoundKind.TARHIM) {
            val choices = tarhimChoices()
            _state.value.settings.ramadan.tarhimSound?.takeIf { it in choices } ?: choices.firstOrNull() ?: return
        } else sound.idFor(kind, language())
        _state.update { it.copy(previewing = kind) }
        viewModelScope.launch {
            val file = sounds.fetch(id)
            if (file == null || _state.value.previewing != kind) { if (_state.value.previewing == kind) _state.update { it.copy(previewing = null) }; return@launch }
            player.play(file, sound.volume) { _state.update { s -> if (s.previewing == kind) s.copy(previewing = null) else s } }
        }
    }

    fun stopPreview() {
        player.stop()
        _state.update { it.copy(previewing = null) }
    }

    // Standalone: the pre-adhan, as on the Mac and Windows

    fun stepFirstPreAdhan(direction: Int) =
        updateStandalone { it.copy(preAdhan = it.preAdhan.copy(firstMinutes = FIRST_PRE_ADHAN_CHOICES.step(it.preAdhan.firstMinutes, direction))) }

    fun stepSecondPreAdhan(direction: Int) =
        updateStandalone { it.copy(preAdhan = it.preAdhan.copy(secondMinutes = SECOND_PRE_ADHAN_CHOICES.step(it.preAdhan.secondMinutes, direction))) }

    fun toggleSecondPreAdhan() = updateStandalone { it.copy(preAdhan = it.preAdhan.copy(secondEnabled = !it.preAdhan.secondEnabled)) }

    fun togglePreAdhanPrayer(prayer: Prayer) = updateStandalone {
        val prayers = it.preAdhan.prayers
        it.copy(preAdhan = it.preAdhan.copy(prayers = if (prayer in prayers) prayers - prayer else prayers + prayer))
    }

    fun show(screen: Screen) {
        if (screen != _state.value.screen) stopPreview()
        if (screen != Screen.OWN_PHOTO) closeOwnPhoto()
        _state.update { it.copy(screen = screen, focusLanguage = false, focusBackground = false, focusScreensaver = false, focusLive = false,
            ramadanPreview = it.ramadanPreview && screen == Screen.DASHBOARD) }
        if (screen == Screen.CONNECT) startDiscovery() else stopDiscovery()
        if (screen != Screen.LOGIN) loginJob?.cancel()
    }

    /** Back: one step up; false when the app should close. */
    fun back(): Boolean {
        if (_state.value.wakeTestDialog) { closeWakeTest(); return true }
        val s = _state.value
        val configured = isConfigured(s)
        if (s.setup) {
            val steps = s.setupSteps
            val previous = when (s.screen) {
                Screen.LOGIN -> Screen.CONNECT
                Screen.ALERTS -> if (steps.contains(Screen.PLACE)) Screen.PLACE else Screen.CONNECT
                else -> steps.getOrNull(steps.indexOf(s.screen) - 1)
            }
            return when {
                previous != null -> { show(previous); true }
                configured -> { _state.update { it.copy(setup = false) }; show(Screen.SETTINGS); true }
                else -> false
            }
        }
        return when (s.screen) {
            Screen.WELCOME, Screen.ALERTS, Screen.SOUND, Screen.DONE -> { show(Screen.DASHBOARD); true }
            Screen.DASHBOARD -> if (s.ramadanPreview) { show(if (s.ramadanSetupStep >= 0) Screen.RAMADAN_SETUP else Screen.SETTINGS); true } else false
            Screen.RAMADAN_SETUP -> { ramadanSetupBack(); true }
            Screen.SETTINGS -> { show(Screen.DASHBOARD); true }
            Screen.BACKGROUNDS -> { show(Screen.SETTINGS); _state.update { it.copy(focusBackground = true) }; true }
            Screen.OWN_PHOTO -> { show(Screen.BACKGROUNDS); true }
            Screen.SCREENSAVER_PREVIEW -> { closeScreensaverPreview(); true }
            Screen.TEST_MENU -> { show(Screen.SETTINGS); true }
            Screen.LIVE_STATIONS -> { show(Screen.SETTINGS); _state.update { it.copy(focusLive = true) }; true }
            Screen.LOGIN -> { show(Screen.CONNECT); true }
            Screen.PLACE, Screen.CONNECT -> { show(if (configured) Screen.SETTINGS else Screen.SOURCE); true }
            Screen.SOURCE -> if (configured) { show(Screen.SETTINGS); true } else false
        }
    }

    private fun isConfigured(s: UiState) = when (s.settings.source) {
        PrayerSource.HOME_ASSISTANT -> s.signedInTo != null
        PrayerSource.STANDALONE -> s.settings.standalone.place != null
        null -> false
    }

    // Cards on top of other apps

    fun toggleAlerts() {
        alerts.enabled = !alerts.enabled
        _state.update { it.copy(alertsEnabled = alerts.enabled) }
    }

    /** The system decides about "Display over other apps"; the screen checks it whenever the app comes back. */
    fun togglePausePlayback() {
        alerts.pausePlayback = !alerts.pausePlayback
        _state.update { it.copy(alertsPausePlayback = alerts.pausePlayback) }
    }

    fun setCardPermission(permission: CardPermission) = _state.update { it.copy(cardPermission = permission) }

    /**
     * Switching source keeps what the other source needs: the Home Assistant sign-in stays saved while standalone,
     * and the chosen place stays while on Home Assistant. Back to one of them needs no new sign-in or search.
     */
    fun chooseSource(source: PrayerSource) {
        val s = _state.value.settings
        if (_state.value.setup) _state.update { it.copy(setupSource = source) }
        when {
            source == PrayerSource.HOME_ASSISTANT && credentials.load() != null -> apply(s.copy(source = source), afterSource())
            source == PrayerSource.STANDALONE && s.standalone.place != null && !_state.value.setup -> apply(s.copy(source = source))
            else -> show(if (source == PrayerSource.STANDALONE) Screen.PLACE else Screen.CONNECT)
        }
    }

    // Standalone: place and method

    fun setQuery(query: String) = _state.update { it.copy(search = it.search.copy(query = query)) }

    fun search() {
        val query = _state.value.search.query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update { it.copy(search = it.search.copy(searching = true, failed = false)) }
            val result = runCatching { placeSearch.search(query, language()) }
            _state.update {
                it.copy(search = it.search.copy(searching = false, searched = true,
                    results = result.getOrDefault(emptyList()), failed = result.isFailure))
            }
        }
    }

    fun choosePlace(place: NamedPlace) {
        val s = _state.value.settings
        // Only the source and the place change: backgrounds, Ramadan and the other choices stay.
        apply(s.copy(source = PrayerSource.STANDALONE, standalone = s.standalone.copy(place = place)), afterSource())
    }

    fun chooseMethod(method: Int) {
        val s = _state.value.settings
        apply(s.copy(standalone = s.standalone.copy(method = method)))
    }

    // Home Assistant: find, sign in, forget

    fun setAddress(address: String) = _state.update { it.copy(connect = it.connect.copy(manualAddress = address, invalidAddress = false)) }

    fun connectManual() {
        val raw = _state.value.connect.manualAddress.trim().trimEnd('/')
        val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "http://$raw"
        val valid = runCatching { java.net.URI(url).host?.isNotEmpty() == true }.getOrDefault(false) && raw.isNotEmpty()
        if (!valid) return _state.update { it.copy(connect = it.connect.copy(invalidAddress = true)) }
        signIn(url)
    }

    fun signIn(server: String) {
        loginJob?.cancel()
        _state.update { it.copy(screen = Screen.LOGIN, login = LoginState(server)) }
        stopDiscovery()
        loginJob = viewModelScope.launch {
            val started = runCatching { login.start(server) }.getOrElse {
                _state.update { s -> s.copy(login = s.login.copy(errorKey = "tv.login.noNetwork")) }
                return@launch
            }
            _state.update { it.copy(login = it.login.copy(url = started.authorizeUrl)) }
            runCatching { started.result() }
                .onSuccess { credential ->
                    credentials.save(credential)
                    _state.update { it.copy(signedInTo = credential.server) }
                    apply(_state.value.settings.copy(source = PrayerSource.HOME_ASSISTANT), afterSource())
                }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException && e !is TimeoutCancellationException) throw e
                    val key = when (e) {
                        is TimeoutCancellationException -> "login.error.timedOut"
                        is RejectedException -> "login.error.rejected"
                        is LoginFailedException -> "login.error.denied"
                        else -> "login.error.unreachable"
                    }
                    _state.update { it.copy(login = it.login.copy(url = null, errorKey = key)) }
                }
        }
    }

    /** Signs out of Home Assistant on this TV: revokes the token where possible and forgets it. */
    fun forget(revoke: suspend (HaCredential) -> Unit) {
        val credential = credentials.load()
        credentials.delete()
        stopClient()
        _state.update { it.copy(signedInTo = null, ha = HaSnapshot()) }
        // Standalone keeps running; on Home Assistant there is nothing left to show, so choose a source again.
        val s = _state.value.settings
        if (s.source == PrayerSource.STANDALONE) show(Screen.SETTINGS) else {
            _state.update { it.copy(setup = true, setupSource = null) }
            apply(s.copy(source = null), screen = Screen.WELCOME)
        }
        if (credential != null) viewModelScope.launch { revoke(credential) }
    }

    private fun startDiscovery() {
        if (discoveryJob?.isActive == true) return
        discoveryJob = viewModelScope.launch {
            discovery.servers().collect { list -> _state.update { it.copy(connect = it.connect.copy(servers = list)) } }
        }
    }

    private fun stopDiscovery() {
        discoveryJob?.cancel(); discoveryJob = null
    }

    // Loading

    private fun apply(settings: AppSettings, screen: Screen = Screen.DASHBOARD) {
        store.save(settings)
        _state.update {
            it.copy(settings = settings, standaloneToday = null, standaloneTomorrow = null, standaloneFailed = false,
                screen = screen, search = PlaceSearchState())
        }
        startSource()
    }

    private fun startSource() {
        loadJob?.cancel()
        stopClient()
        when (_state.value.settings.source) {
            PrayerSource.STANDALONE -> startStandalone()
            PrayerSource.HOME_ASSISTANT -> credentials.load()?.let(::startClient)
            null -> Unit
        }
    }

    private fun startClient(credential: HaCredential) {
        val c = clients.create(credential, viewModelScope)
        client = c
        c.start()
        clientJob = viewModelScope.launch { c.snapshot.collect { snap -> _state.update { it.copy(ha = snap) } } }
    }

    private fun stopClient() {
        clientJob?.cancel(); clientJob = null
        client?.stop(); client = null
    }

    /** Loads today and tomorrow, reloads after midnight, and retries a failure after a minute. */
    private fun startStandalone() {
        loadJob = viewModelScope.launch {
            while (isActive) {
                val settings = _state.value.settings.standalone
                val place = settings.place ?: return@launch
                val date = LocalDate.now(clock)
                if (_state.value.standaloneToday?.date != date) {
                    runCatching {
                        val today = source.day(date, place.coordinate, settings.method)
                        val tomorrow = runCatching { source.day(date.plusDays(1), place.coordinate, settings.method) }.getOrNull()
                        today to tomorrow
                    }.onSuccess { (today, tomorrow) ->
                        _state.update { it.copy(standaloneToday = today, standaloneTomorrow = tomorrow, standaloneFailed = false) }
                        // The next Ramadan, for the countdown; once per hijri year, a failure only hides the countdown.
                        today.hijri?.let(RamadanCountdown::targetYear)?.let { year ->
                            val known = _state.value.standaloneRamadanStart
                            if (known == null || known.isBefore(date)) {
                                runCatching { source.ramadanStart(year) }.onSuccess { start -> _state.update { it.copy(standaloneRamadanStart = start) } }
                            }
                        }
                    }.onFailure {
                        _state.update { it.copy(standaloneFailed = true) }
                    }
                }
                delay(if (_state.value.standaloneFailed) RETRY_MILLIS else CHECK_MILLIS)
            }
        }
    }

    override fun onCleared() {
        stopClient()
        closeOwnPhoto()
    }

    private companion object {
        const val RETRY_MILLIS = 60_000L
        const val CHECK_MILLIS = 30_000L
    }
}

/** OK this many times on the version, each within the window after the last, opens the test menu. */
private const val VERSION_TAPS = 7
private const val VERSION_TAP_WINDOW_MILLIS = 1500L
