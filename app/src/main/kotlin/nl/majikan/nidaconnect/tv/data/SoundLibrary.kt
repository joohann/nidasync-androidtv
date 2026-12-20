package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.majikan.nidaconnect.tv.domain.CatalogSound
import nl.majikan.nidaconnect.tv.domain.SoundKind
import nl.majikan.nidaconnect.tv.domain.SoundCatalogParser
import java.io.File
import java.net.URI

/** The library as far as known: its sounds, whether it could be reached, and which downloads failed. Value object. */
data class LibraryState(
    val sounds: List<CatalogSound> = emptyList(),
    val failed: Boolean = false,
    val downloading: Set<String> = emptySet(),
    val brokenIds: Set<String> = emptySet(),
)

/**
 * The Nida sound library on the web (<base>/adhan, <base>/jingles and <base>/ramadan, each with a manifest.json), the same
 * catalog as Nida and the Mac and Windows apps. Sounds are downloaded when needed, checked against the library's
 * SHA-256 and kept in the app's own files, so they also play without a network.
 */
class SoundLibrary(private val baseUrl: String, private val folder: File, private val downloads: Downloads) {
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state
    private val lock = Mutex()

    /** Loads the catalog once (again after a failure). */
    suspend fun load() = lock.withLock {
        if (_state.value.sounds.isNotEmpty()) return@withLock
        val host = URI(baseUrl).host
        val sounds = runCatching {
            listOf("adhan", "jingles", "ramadan").flatMap { part -> SoundCatalogParser.parse(downloads.text("${baseUrl.trimEnd('/')}/$part/manifest.json"), host) }
        }.getOrDefault(emptyList())
        _state.update { it.copy(sounds = sounds, failed = sounds.isEmpty()) }
    }

    /** The file of a downloaded sound, or null when it is not on the TV (yet). */
    fun file(id: String): File? = File(folder, "$id.mp3").takeIf { CatalogSound.isSafeId(id) && it.isFile && it.length() > 0 }

    /** Makes sure the sound is on the TV: downloads it when missing and checks it. Returns its file, or null. */
    /** The tarhim to play: the chosen one when the library has it, else its first tarhim; null when it has none. */
    suspend fun tarhimId(chosen: String?): String? {
        if (_state.value.sounds.isEmpty()) load()
        val tarhims = _state.value.sounds.filter { it.isTarhim }.map { it.id }
        return chosen?.takeIf { it in tarhims } ?: tarhims.firstOrNull()
    }

    /** The catalog, loaded first when needed. */
    suspend fun catalog(): List<CatalogSound> {
        if (_state.value.sounds.isEmpty()) load()
        return _state.value.sounds
    }

    suspend fun fetch(id: String): File? {
        file(id)?.let { return it }
        load()
        val sound = _state.value.sounds.firstOrNull { it.id == id } ?: return null
        _state.update { it.copy(downloading = it.downloading + id) }
        val result = downloads.file(sound.url, File(folder, "${sound.id}.mp3"), sound.sha256)
        _state.update {
            it.copy(downloading = it.downloading - id, brokenIds = if (result == null) it.brokenIds + id else it.brokenIds - id)
        }
        return result
    }
}
