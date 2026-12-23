package nl.majikan.nidaconnect.tv.alerts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * A see-through screen with only a card on it, for TVs where the app cannot get "Display over other apps".
 * It has to take the remote's keys (Android would otherwise call the app underneath frozen), so a key the
 * card does not use itself closes it. Volume and media keys keep doing what they always do.
 */
class CardActivity : Activity() {

    /** One card to show; handed over in memory, because the service that makes it runs in the same process. */
    class Card(val view: View, val params: WindowManager.LayoutParams, val onDismissed: () -> Unit)

    private var card: Card? = null
    private val pressed = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        display()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        display()
    }

    private fun display() {
        val next = offered ?: run { close(); return }
        offered = null
        showing = this
        card = next
        val p = next.params
        val place = FrameLayout.LayoutParams(p.width, p.height, p.gravity).apply { setMargins(p.x, p.y, p.x, p.y) }
        (next.view.parent as? ViewGroup)?.removeView(next.view)
        setContentView(FrameLayout(this).apply { addView(next.view, place) })
        next.view.requestFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (super.dispatchKeyEvent(event)) return true
        if (event.isSystem) return false
        // On release, and only for a key also pressed here: the app underneath must not get half a key press.
        if (event.action == KeyEvent.ACTION_DOWN) pressed += event.keyCode
        else if (event.action == KeyEvent.ACTION_UP && pressed.remove(event.keyCode)) dismiss()
        return true
    }

    /** Home, or another app coming forward: the card is gone, so its sound and pause end too. */
    override fun onStop() {
        super.onStop()
        dismiss()
    }

    override fun onDestroy() {
        if (showing === this) showing = null
        super.onDestroy()
    }

    private fun dismiss() {
        val open = card
        close()
        open?.onDismissed?.invoke()
    }

    private fun close() {
        card = null
        if (!isFinishing) {
            finishAndRemoveTask()
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        private var offered: Card? = null
        private var showing: CardActivity? = null

        fun intent(context: Context): Intent = Intent(context, CardActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        fun offer(card: Card) { offered = card }

        /** Takes the card with [view] away, also when its screen has not come up yet. */
        fun withdraw(view: View) {
            if (offered?.view === view) offered = null
            showing?.takeIf { it.card?.view === view }?.close()
        }
    }
}
