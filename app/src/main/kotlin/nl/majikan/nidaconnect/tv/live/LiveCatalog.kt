package nl.majikan.nidaconnect.tv.live

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.majikan.nidaconnect.tv.data.Downloads
import nl.majikan.nidaconnect.tv.domain.LiveStation
import nl.majikan.nidaconnect.tv.domain.LiveStations

/**
 * The stations to listen to, from mp3quran.net's open lists: Makkah and Madinah first, then the radios by group and
 * name. The English list says what each radio is; in Arabic the reciters keep their Arabic names. Loaded once per
 * language; a failed load is tried again next time.
 */
class LiveCatalog(
    private val radiosUrl: String,
    private val liveTvUrl: String,
    private val makkahChannel: Int,
    private val madinahChannel: Int,
    /** The reciters chosen until the viewer chooses (the last part of their address). */
    private val defaultRadios: Set<String>,
    private val downloads: Downloads,
) {
    private val _stations = MutableStateFlow<List<LiveStation>>(emptyList())
    val stations: StateFlow<List<LiveStation>> = _stations
    private var loadedLanguage: String? = null
    private val lock = Mutex()

    suspend fun load(appLanguage: String): List<LiveStation> = lock.withLock {
        val language = LiveStations.listLanguage(appLanguage)
        if (loadedLanguage == language && _stations.value.isNotEmpty()) return@withLock _stations.value
        val broadcasts = runCatching {
            LiveStations.parseBroadcasts(downloads.text("$liveTvUrl?language=eng"), makkahChannel, madinahChannel)
        }.getOrDefault(emptyList())
        val local = if (language == "eng") emptyMap() else
            runCatching { LiveStations.names(downloads.text("$radiosUrl?language=$language")) }.getOrDefault(emptyMap())
        val radios = runCatching { LiveStations.parseRadios(downloads.text("$radiosUrl?language=eng"), local) }.getOrDefault(emptyList())
        val all = broadcasts + radios
        if (all.isNotEmpty()) { _stations.value = all; loadedLanguage = language }
        _stations.value
    }

    fun find(id: String): LiveStation? = _stations.value.firstOrNull { it.id == id }

    /** The chosen stations; until the viewer chooses, the defaults for [appLanguage]. */
    fun selection(selected: Set<String>?, appLanguage: String): Set<String> =
        selected ?: LiveStations.defaultSelection(_stations.value, appLanguage, defaultRadios)

    /** The stations to switch between, in list order. */
    fun rotation(selected: Set<String>?, appLanguage: String): List<LiveStation> =
        LiveStations.rotation(_stations.value, selection(selected, appLanguage))
}
