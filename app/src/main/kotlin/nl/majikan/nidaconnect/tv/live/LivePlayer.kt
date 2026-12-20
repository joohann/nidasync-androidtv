package nl.majikan.nidaconnect.tv.live

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nl.majikan.nidaconnect.tv.domain.LiveRecitationSettings
import nl.majikan.nidaconnect.tv.domain.LiveStation
import nl.majikan.nidaconnect.tv.domain.LiveStations

/**
 * Plays the chosen live recitation, sound only, while something holds it (the app in front, or the screensaver when
 * chosen) and the setting is on. Quiet while Nida's own sounds, the adhan card or (when chosen) a small card are on
 * ([QuietSignals]); after that it starts again at the live moment. One per process; everything runs on the main thread.
 */
class LivePlayer(
    context: Context,
    private val catalog: LiveCatalog,
    private val prefs: SharedPreferences,
    private val settings: () -> LiveRecitationSettings,
    private val language: () -> String,
) {
    enum class Holder { APP, SCREENSAVER }
    enum class Phase { OFF, CONNECTING, PLAYING, QUIET, PAUSED, OFFLINE }

    /** What the dashboard label shows. [station] is the chosen station's id. Value object. */
    data class State(val phase: Phase = Phase.OFF, val station: String? = null)

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private val holders = mutableSetOf<Holder>()
    private var userPaused = false
    private var player: ExoPlayer? = null
    private var playingUrl: String? = null
    private var loadJob: Job? = null
    private var retryJob: Job? = null

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || !key.startsWith("live.")) return@OnSharedPreferenceChangeListener
        // Another station, or switching it on in the settings, plays straight away, also after the Play/Pause key.
        if (key == "live.station" || key == "live.selected" || key == "live.enabled") userPaused = false
        update()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        scope.launch { QuietSignals.active.collect { update() } }
    }

    fun hold(holder: Holder, on: Boolean): Unit = onMain {
        // Opening the app: without "play straight away" it waits, paused, for the Play/Pause key.
        if (on && holder == Holder.APP && holder !in holders && !settings().autoStart) userPaused = true
        if (on) holders += holder else holders -= holder
        update()
    }

    /** The Play/Pause key on the dashboard: quiet for now, until pressed again (or the app is left). */
    fun togglePause(): Unit = onMain {
        if (_state.value.phase == Phase.OFF) return@onMain
        userPaused = !userPaused
        update()
    }

    private fun update(): Unit = onMain {
        val s = settings()
        val wanted = s.enabled && (Holder.APP in holders || (Holder.SCREENSAVER in holders && s.inScreensaver))
        if (!wanted) {
            // Left or switched off: next time it starts as chosen again (playing, or paused without "play straight away").
            if (Holder.APP !in holders) userPaused = false
            stopPlayback()
            set(Phase.OFF, null)
            return@onMain
        }
        val stationId = LiveStations.current(s.station, catalog.rotation(s.selected, language()))
        val quiet = QuietSignals.active.value.let { q -> Quiet.SOUND in q || Quiet.ADHAN in q || (Quiet.CARD in q && s.pauseForCards) }
        if (quiet || userPaused) {
            stopPlayback()
            set(if (quiet) Phase.QUIET else Phase.PAUSED, stationId)
            return@onMain
        }
        val station = catalog.find(stationId)
        if (station == null) {
            set(Phase.CONNECTING, stationId)
            if (loadJob?.isActive != true) loadJob = scope.launch {
                catalog.load(language())
                if (catalog.stations.value.isEmpty()) offline(stationId) else update()
            }
            return@onMain
        }
        play(station, s.volume)
    }

    private fun play(station: LiveStation, volume: Int) {
        val p = player ?: ExoPlayer.Builder(appContext).build().also { p ->
            player = p
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), false)
            // Sound only: the broadcasts carry a picture too, which is never decoded.
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
            p.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) = phaseFromPlayer()
                override fun onIsPlayingChanged(isPlaying: Boolean) = phaseFromPlayer()
                override fun onPlayerError(error: PlaybackException) { offline(_state.value.station) }
            })
        }
        p.volume = volume.coerceIn(0, 100) / 100f
        if (playingUrl == station.url && p.playbackState != Player.STATE_IDLE) { phaseFromPlayer(); return }
        playingUrl = station.url
        val item = MediaItem.Builder().setUri(station.url)
            .apply { if (station.url.substringBefore('?').endsWith(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()
        p.setMediaItem(item)
        p.prepare()
        p.playWhenReady = true
        set(Phase.CONNECTING, station.id)
    }

    private fun phaseFromPlayer() {
        val p = player ?: return
        val id = _state.value.station
        set(if (p.isPlaying) Phase.PLAYING else Phase.CONNECTING, id)
    }

    /** No stream: says so, and tries again in a while. */
    private fun offline(stationId: String?) {
        stopPlayback()
        set(Phase.OFFLINE, stationId)
        retryJob?.cancel()
        retryJob = scope.launch { delay(RETRY_MILLIS); update() }
    }

    private fun stopPlayback() {
        retryJob?.cancel()
        player?.release()
        player = null
        playingUrl = null
    }

    private fun set(phase: Phase, station: String?) {
        _state.value = State(phase, station)
        QuietSignals.livePlaying = player != null
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private companion object {
        const val RETRY_MILLIS = 30_000L
    }
}

/** Why the live recitation is quiet for a moment. */
enum class Quiet { SOUND, ADHAN, CARD }

/** Set by the alert cards and Nida's own sound player; [LivePlayer] listens. One per process. */
object QuietSignals {
    /** The live recitation has a stream open: what is "playing" is nidāsync itself, not a video to pause. */
    @Volatile var livePlaying = false
    private val _active = MutableStateFlow<Set<Quiet>>(emptySet())
    val active: StateFlow<Set<Quiet>> = _active

    @Synchronized
    fun set(reason: Quiet, on: Boolean) {
        _active.value = if (on) _active.value + reason else _active.value - reason
    }
}
