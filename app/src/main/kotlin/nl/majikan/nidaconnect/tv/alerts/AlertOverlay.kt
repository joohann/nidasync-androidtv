package nl.majikan.nidaconnect.tv.alerts

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import nl.majikan.nidaconnect.tv.R

/**
 * Shows a card in the top corner, on top of whatever app is open. It never takes focus or keys, so the
 * remote keeps controlling the app underneath; the card goes away by itself after [displaySeconds].
 * [surface] puts it on screen; without "Display over other apps" that can be a see-through screen, which a key closes. While a card shows, playback pauses when [pausePlayback] says so.
 */
class AlertOverlay(
    private val context: Context,
    private val surface: CardSurface,
    private val displaySeconds: Int,
    private val pauser: PlaybackPauser,
    private val pausePlayback: () -> Boolean,
) {
    private val main = Handler(Looper.getMainLooper())
    private var current: View? = null

    fun show(content: AlertContent) = main.post {
        if (!surface.available()) return@post
        hide()
        val view = LayoutInflater.from(context).inflate(R.layout.alert_card, null)
        view.findViewById<TextView>(R.id.alert_title).text = content.title
        view.findViewById<TextView>(R.id.alert_body).text = content.body
        val margin = context.resources.getDimensionPixelSize(R.dimen.alert_margin)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = margin; y = margin
            windowAnimations = android.R.style.Animation_Toast
        }
        // Before the card shows: on a see-through screen the video may stop by itself, and then there is nothing to hold.
        val holds = pausePlayback() && pauser.hold()   // leaves an already paused video alone
        if (surface.attach(view, params, ::hide)) current = view else if (holds) pauser.release()
        if (current != null) nl.majikan.nidaconnect.tv.live.QuietSignals.set(nl.majikan.nidaconnect.tv.live.Quiet.CARD, true)
        main.postDelayed(::hide, displaySeconds * 1000L)
    }

    fun hide() {
        main.removeCallbacksAndMessages(null)
        current?.let { surface.detach(it) }
        current = null
        pauser.release()
        nl.majikan.nidaconnect.tv.live.QuietSignals.set(nl.majikan.nidaconnect.tv.live.Quiet.CARD, false)
    }

}
