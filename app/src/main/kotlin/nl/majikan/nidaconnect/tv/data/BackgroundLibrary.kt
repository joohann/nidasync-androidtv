package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.majikan.nidaconnect.tv.domain.CatalogBackground
import nl.majikan.nidaconnect.tv.domain.BackgroundCatalogParser
import nl.majikan.nidaconnect.tv.domain.CatalogSound
import java.io.File
import java.net.URI

/** The background library as far as known. Value object. */
data class BackgroundLibraryState(
    val backgrounds: List<CatalogBackground> = emptyList(),
    val failed: Boolean = false,
    /** Ids whose thumbnail is on the TV; the picker shows those. */
    val thumbs: Set<String> = emptySet(),
    val downloading: Set<String> = emptySet(),
)

/**
 * The nidāsync background library (<base>/manifest.json), the same pictures as the Nida panel in Home Assistant.
 * A chosen picture is downloaded, checked against its SHA-256 and kept, so the dashboard shows it without a network;
 * the catalog itself is kept too, for the credit line.
 */
class BackgroundLibrary(private val baseUrl: String, private val folder: File, private val downloads: Downloads) {
    private val _state = MutableStateFlow(BackgroundLibraryState(backgrounds = cached()))
    val state: StateFlow<BackgroundLibraryState> = _state
    private val lock = Mutex()
    private var loaded = false

    /** Loads the catalog from the web once per start, and the thumbnails for the picker. */
    suspend fun load() {
        lock.withLock {
            if (loaded) return
            val text = runCatching { downloads.text("${baseUrl.trimEnd('/')}/manifest.json") }.getOrNull()
            val list = text?.let { BackgroundCatalogParser.parse(it, URI(baseUrl).host) }.orEmpty()
            if (list.isNotEmpty()) {
                loaded = true
                File(folder, CATALOG).apply { parentFile?.mkdirs() }.writeText(text!!)
            }
            _state.update { it.copy(backgrounds = list.ifEmpty { it.backgrounds }, failed = list.isEmpty()) }
        }
        for (b in _state.value.backgrounds) {
            if (thumb(b.id) == null) b.thumbUrl?.let { downloads.file(it, File(folder, "${b.id}.thumb.jpg"), null) }
            if (thumb(b.id) != null) _state.update { it.copy(thumbs = it.thumbs + b.id) }
        }
    }

    fun thumb(id: String): File? = File(folder, "$id.thumb.jpg").takeIf { CatalogSound.isSafeId(id) && it.isFile && it.length() > 0 }

    /** The full picture when it is on the TV. */
    fun file(id: String): File? = File(folder, "$id.jpg").takeIf { CatalogSound.isSafeId(id) && it.isFile && it.length() > 0 }

    fun find(id: String): CatalogBackground? = _state.value.backgrounds.firstOrNull { it.id == id }

    /** Makes sure the picture is on the TV; returns its file or null. */
    suspend fun fetch(id: String): File? {
        file(id)?.let { return it }
        val b = find(id) ?: run { load(); find(id) } ?: return null
        _state.update { it.copy(downloading = it.downloading + id) }
        val result = downloads.file(b.url, File(folder, "$id.jpg"), b.sha256)
        _state.update { it.copy(downloading = it.downloading - id) }
        return result
    }

    private fun cached(): List<CatalogBackground> {
        val text = runCatching { File(folder, CATALOG).readText() }.getOrNull() ?: return emptyList()
        return BackgroundCatalogParser.parse(text, URI(baseUrl).host)
    }

    private companion object {
        const val CATALOG = "manifest.json"
    }
}
