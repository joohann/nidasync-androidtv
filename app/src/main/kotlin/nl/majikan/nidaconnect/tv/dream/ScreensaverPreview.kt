package nl.majikan.nidaconnect.tv.dream

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.flow.MutableStateFlow
import nl.majikan.nidaconnect.tv.alerts.FeedState
import nl.majikan.nidaconnect.tv.ui.AppContainer
import nl.majikan.nidaconnect.tv.ui.Translator
import nl.majikan.nidaconnect.tv.ui.UiState
import java.time.Clock

/** The screensaver inside the app, from the settings: to see the chosen style. Any key closes it, as the real one. */
@Composable
fun ScreensaverPreview(state: UiState, container: AppContainer, clock: Clock, tr: Translator, onClose: () -> Unit) {
    val feed = remember { MutableStateFlow(FeedState(state.today, state.tomorrow)) }
    LaunchedEffect(state.today, state.tomorrow) { feed.value = FeedState(state.today, state.tomorrow) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(Modifier.fillMaxSize().focusRequester(focus).focusable().onKeyEvent { if (it.type == KeyEventType.KeyUp) onClose(); true }) {
        ScreensaverScreen(feed, container.schedule, clock, tr, state.settings.screensaver, state.settings.backgrounds) { id ->
            id?.let(container.backgrounds::file)
        }
    }
}
