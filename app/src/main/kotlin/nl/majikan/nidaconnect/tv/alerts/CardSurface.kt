package nl.majikan.nidaconnect.tv.alerts

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import nl.majikan.nidaconnect.tv.domain.CardPermission

/** Puts the view of a card on screen, on top of whatever app is open. */
interface CardSurface {
    fun available(): Boolean

    /** Shows [view] placed as [params] say; [onDismissed] runs when the viewer closes it from outside the card. */
    fun attach(view: View, params: WindowManager.LayoutParams, onDismissed: () -> Unit): Boolean

    fun detach(view: View)
}

/** The normal way: a window over other apps. Needs "Display over other apps". */
class OverlaySurface(private val context: Context) : CardSurface {
    private val windows = context.getSystemService(WindowManager::class.java)

    override fun available(): Boolean = Settings.canDrawOverlays(context)

    override fun attach(view: View, params: WindowManager.LayoutParams, onDismissed: () -> Unit): Boolean =
        runCatching { windows.addView(view, params) }.isSuccess

    override fun detach(view: View) { runCatching { windows.removeView(view) } }
}

/**
 * Without that permission, on Android 8 and 9: a see-through screen of the app itself ([CardActivity]).
 * The app underneath is interrupted for as long as the card shows, so this is only the second choice.
 */
class ScreenSurface(private val context: Context) : CardSurface {
    override fun available(): Boolean = CardPermission.backgroundScreensAllowed(Build.VERSION.SDK_INT)

    override fun attach(view: View, params: WindowManager.LayoutParams, onDismissed: () -> Unit): Boolean {
        CardActivity.offer(CardActivity.Card(view, params, onDismissed))
        return runCatching { context.startActivity(CardActivity.intent(context)) }
            .onFailure { CardActivity.withdraw(view) }.isSuccess
    }

    override fun detach(view: View) = CardActivity.withdraw(view)
}

/** Uses the first of [choices] that is available at the moment a card has to show. */
class FirstAvailableSurface(private val choices: List<CardSurface>) : CardSurface {
    private val used = mutableMapOf<View, CardSurface>()

    override fun available(): Boolean = choices.any { it.available() }

    override fun attach(view: View, params: WindowManager.LayoutParams, onDismissed: () -> Unit): Boolean {
        val surface = choices.firstOrNull { it.available() } ?: return false
        return surface.attach(view, params, onDismissed).also { if (it) used[view] = surface }
    }

    override fun detach(view: View) { used.remove(view)?.detach(view) }
}
