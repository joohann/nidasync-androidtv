package nl.majikan.nidaconnect.tv.alerts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.majikan.nidaconnect.tv.data.CredentialStore
import nl.majikan.nidaconnect.tv.data.HomeAssistantClient
import nl.majikan.nidaconnect.tv.data.PrayerTimesSource
import nl.majikan.nidaconnect.tv.data.SettingsStore
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.estimateNext
import nl.majikan.nidaconnect.tv.ui.ClientFactory
import java.time.Clock
import java.time.LocalDate

/** Today, tomorrow and the pre-adhan minutes, from whichever source the user chose. Value object. */
data class FeedState(val today: PrayerDay? = null, val tomorrow: PrayerDay? = null, val preAdhan: PreAdhan? = null)

/**
 * The prayer times for the background service: the same sources as the dashboard (Nida in Home Assistant,
 * or Aladhan on its own), read from the saved settings. [restart] after the settings change.
 */
class PrayerFeed(
    private val settings: SettingsStore,
    private val credentials: CredentialStore,
    private val source: PrayerTimesSource,
    private val clients: ClientFactory,
    private val standalonePreAdhan: PreAdhan,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = _state

    private var job: Job? = null
    private var client: HomeAssistantClient? = null

    fun restart() {
        stop()
        _state.value = FeedState()
        val loaded = settings.load()
        when (loaded.source) {
            PrayerSource.HOME_ASSISTANT -> credentials.load()?.let { credential ->
                val c = clients.create(credential, scope).also { client = it }
                c.start()
                job = scope.launch {
                    c.snapshot.collect { snap ->
                        _state.value = FeedState(snap.today, snap.today?.estimateNext(), snap.preAdhan ?: standalonePreAdhan)
                    }
                }
            }
            PrayerSource.STANDALONE -> job = scope.launch {
                val place = loaded.standalone.place ?: return@launch
                while (isActive) {
                    val date = LocalDate.now(clock)
                    if (_state.value.today?.date != date) {
                        runCatching {
                            val today = source.day(date, place.coordinate, loaded.standalone.method)
                            val tomorrow = runCatching { source.day(date.plusDays(1), place.coordinate, loaded.standalone.method) }.getOrNull()
                            _state.value = FeedState(today, tomorrow, loaded.standalone.preAdhan)
                        }
                    }
                    delay(if (_state.value.today == null) RETRY_MILLIS else CHECK_MILLIS)
                }
            }
            null -> Unit
        }
    }

    fun stop() {
        job?.cancel(); job = null
        client?.stop(); client = null
    }

    private companion object {
        const val RETRY_MILLIS = 60_000L
        const val CHECK_MILLIS = 60_000L
    }
}
