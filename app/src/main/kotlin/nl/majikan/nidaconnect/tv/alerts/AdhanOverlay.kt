package nl.majikan.nidaconnect.tv.alerts

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import nl.majikan.nidaconnect.tv.R

/** What the large card says. Value object; the key and resume texts depend on whether playback was paused. */
data class AdhanContent(
    val arabic: String,
    val title: String,
    val subtitle: String,
    val soundLabel: String,
    val pausedLabel: String,
    val resumeLine: String,
    val okPaused: String,
    val backPaused: String,
    val okPlain: String,
    /** At iftar: the dua for breaking the fast; empty otherwise. */
    val duaArabic: String = "",
    val duaText: String = "",
)

/**
 * The large card in the middle of the screen at the adhan. It takes the remote while it shows:
 * OK closes it and lets the video play on, Back closes it and keeps the video paused. Without a key it
 * closes by itself after [seconds], and the video plays on. A video that was already paused stays paused.
 */
class AdhanOverlay(
    private val context: Context,
    private val seconds: Int,
    private val pauser: PlaybackPauser,
    private val pausePlayback: () -> Boolean,
) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var current: View? = null
    private var startedAt = 0L
    private var soundLabel = ""
    private var shownSeconds = seconds

    /** Runs whenever the card closes, by a key or by itself; the service stops the adhan sound there. */
    var onClosed: () -> Unit = {}

    fun canShow(): Boolean = Settings.canDrawOverlays(context)

    /** Shows the card; [forSeconds] is shorter for a test. */
    fun show(content: AdhanContent, forSeconds: Int = seconds) = main.post {
        shownSeconds = forSeconds
        if (!canShow()) return@post
        close(keepPaused = false)
        val paused = pausePlayback() && pauser.hold()
        val view = LayoutInflater.from(context).inflate(R.layout.adhan_card, null)
        fun text(id: Int, value: String) = view.findViewById<TextView>(id).apply { this.text = value; visibility = if (value.isEmpty()) View.GONE else View.VISIBLE }
        text(R.id.adhan_arabic, content.arabic)
        text(R.id.adhan_title, content.title)
        text(R.id.adhan_subtitle, content.subtitle)
        text(R.id.adhan_dua_arabic, content.duaArabic)
        text(R.id.adhan_dua_text, content.duaText)
        text(R.id.adhan_paused, if (paused) content.pausedLabel else "")
        text(R.id.adhan_resume, if (paused) content.resumeLine else "")
        text(R.id.adhan_key_ok, if (paused) content.okPaused else content.okPlain)
        text(R.id.adhan_key_back, if (paused) content.backPaused else "")
        soundLabel = content.soundLabel
        view.findViewById<TextView>(R.id.adhan_total).text = clock(shownSeconds)
        view.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_UP) return@setOnKeyListener keyCode in KEYS
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A -> { close(keepPaused = false); true }
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> { close(keepPaused = true); true }
                else -> keyCode in KEYS
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { windowAnimations = android.R.style.Animation_Dialog }
        runCatching { windows.addView(view, params); current = view; view.requestFocus() }
            .onFailure { pauser.release(); return@post }
        nl.majikan.nidaconnect.tv.live.QuietSignals.set(nl.majikan.nidaconnect.tv.live.Quiet.ADHAN, true)
        startedAt = SystemClock.elapsedRealtime()
        tick()
    }

    /** Closes the card; with [keepPaused] the video stays paused, otherwise it plays on. */
    fun close(keepPaused: Boolean) {
        main.removeCallbacksAndMessages(null)
        current?.let { runCatching { windows.removeView(it) } }
        val wasOpen = current != null
        current = null
        if (keepPaused) pauser.releaseKeepingPaused() else pauser.release()
        nl.majikan.nidaconnect.tv.live.QuietSignals.set(nl.majikan.nidaconnect.tv.live.Quiet.ADHAN, false)
        if (wasOpen) onClosed()
    }

    private fun tick() {
        val view = current ?: return
        val elapsed = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
        if (elapsed >= shownSeconds) { close(keepPaused = false); return }
        view.findViewById<ProgressBar>(R.id.adhan_progress).progress = elapsed * 1000 / shownSeconds.coerceAtLeast(1)
        view.findViewById<TextView>(R.id.adhan_elapsed).text = "$soundLabel · ${clock(elapsed)}"
        main.postDelayed(::tick, 1000)
    }

    private fun clock(totalSeconds: Int) = "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)

    private companion object {
        /** Keys the card keeps for itself, so they never reach the app underneath. */
        val KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        )
    }
}
