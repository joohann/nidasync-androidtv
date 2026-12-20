package nl.majikan.nidaconnect.tv.dream

import android.service.dreams.DreamService
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import nl.majikan.nidaconnect.tv.alerts.PrayerFeed
import nl.majikan.nidaconnect.tv.ui.AppContainer
import java.time.Clock

/**
 * The screensaver: the next prayer when the TV has been idle for a while, whatever app was open.
 * Android only starts it when nothing is playing. Any key closes it.
 */
class PrayerDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val clock = Clock.systemDefaultZone()
    private lateinit var container: AppContainer
    private lateinit var feed: PrayerFeed

    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
        container = AppContainer(applicationContext)
        feed = PrayerFeed(container.settings, container.credentials, container.source, container.clients,
            container.standalonePreAdhan, clock, scope)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        val settings = container.settings.load()
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PrayerDream)
            setViewTreeSavedStateRegistryOwner(this@PrayerDream)
            setContent {
                ScreensaverScreen(feed.state, container.schedule, clock, container.translator, settings.screensaver,
                    settings.backgrounds) { id -> id?.let(container.backgrounds::file) }
            }
        }
        window.decorView.setViewTreeLifecycleOwner(this)
        window.decorView.setViewTreeSavedStateRegistryOwner(this)
        setContentView(view)
        registry.currentState = Lifecycle.State.STARTED
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        registry.currentState = Lifecycle.State.RESUMED
        feed.restart()
        // Plays only when "also in the screensaver" is chosen.
        container.live.hold(nl.majikan.nidaconnect.tv.live.LivePlayer.Holder.SCREENSAVER, true)
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        container.live.hold(nl.majikan.nidaconnect.tv.live.LivePlayer.Holder.SCREENSAVER, false)
        registry.currentState = Lifecycle.State.STARTED
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        feed.stop()
        registry.currentState = Lifecycle.State.DESTROYED
        scope.cancel()
    }
}
