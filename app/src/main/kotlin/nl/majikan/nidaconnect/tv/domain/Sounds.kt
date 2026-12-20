package nl.majikan.nidaconnect.tv.domain

import org.json.JSONObject
import java.net.URI

/** What a sound in the Nida library is for: the adhan of the day, the Fajr adhan, or a pre-adhan jingle. */
enum class SoundKind(val manifestType: String) { DAY("day"), FAJR("fajr"), JINGLE("jingle"), TARHIM("tarhim"), SUHOOR("suhoor"), RAMADAN("ramadan") }

/** One sound in the Nida sound library on the web, the same catalog as Nida and the Mac and Windows apps. Value object. */
data class CatalogSound(val id: String, val label: String, val kind: SoundKind, val url: String, val sha256: String) {
    /** A tarhim: its own type, or a recording in the Ramadan collection with "tarhim" in its name. */
    val isTarhim: Boolean get() = kind == SoundKind.TARHIM || (kind == SoundKind.RAMADAN && "tarhim" in id)

    /** The Fajr version of a day adhan, by the library's naming (adhan_day_x, adhan_fajr_x). */
    val fajrId: String get() = id.replace("adhan_day_", "adhan_fajr_")

    companion object {
        /** Ids become file names: only lower-case letters, digits, "_" and "-". */
        fun isSafeId(id: String): Boolean =
            id.isNotEmpty() && id.length < 128 && id.all { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
    }
}

/**
 * Reads a manifest of the Nida sound library. Only https files on the library's own host with a SHA-256 are taken;
 * anything else is skipped, as on Windows. Pure logic.
 */
object SoundCatalogParser {
    fun parse(json: String, host: String): List<CatalogSound> {
        val items = runCatching { JSONObject(json).optJSONArray("items") }.getOrNull() ?: return emptyList()
        return (0 until items.length()).mapNotNull { i -> items.optJSONObject(i)?.let { read(it, host) } }
    }

    private fun read(o: JSONObject, host: String): CatalogSound? {
        val id = o.optString("id").takeIf(CatalogSound::isSafeId) ?: return null
        val label = o.optString("label").takeIf { it.isNotEmpty() } ?: return null
        val kind = SoundKind.entries.firstOrNull { it.manifestType == o.optString("type") } ?: return null
        val url = o.optString("url")
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.scheme != "https" || !uri.host.equals(host, ignoreCase = true)) return null
        val sha = o.optString("sha256").lowercase().takeIf { s -> s.length == 64 && s.all { it in '0'..'9' || it in 'a'..'f' } } ?: return null
        return CatalogSound(id, label, kind, url, sha)
    }
}

/**
 * Standalone: whether the TV plays the adhan and the jingle, which sounds, and how loud. Ids are library ids;
 * [jingle] can be [LANGUAGE_JINGLE], the voiced Nida jingle in the app's language. Value object.
 */
data class SoundSettings(val play: Boolean, val adhan: String, val fajrAdhan: String, val jingle: String, val volume: Int) {

    /** The library sound that actually plays for a moment, in [language] for the voiced jingle. */
    fun idFor(kind: SoundKind, language: String): String = when (kind) {
        SoundKind.DAY -> adhan
        SoundKind.FAJR -> fajrAdhan
        SoundKind.JINGLE -> if (jingle != LANGUAGE_JINGLE) jingle
            else "${LANGUAGE_JINGLE}_" + (language.substringBefore('-').takeIf { it in VOICED_LANGUAGES } ?: "en")
        // The tarhim is a Ramadan choice (RamadanSettings.tarhimSound), not part of the standalone sound.
        SoundKind.TARHIM, SoundKind.SUHOOR, SoundKind.RAMADAN -> ""
    }

    companion object {
        const val LANGUAGE_JINGLE = "jingle_nida"
        /** The languages the Nida jingle is voiced in, as on the Mac and Windows. */
        val VOICED_LANGUAGES = setOf("ar", "de", "en", "fa", "fr", "id", "ms", "nl", "tr", "ur")
        val VOLUMES = (5..100 step 5).toList()
    }
}

/** Which sound a card plays: the jingle before the prayer, the (Fajr) adhan at it, nothing at imsak. */
fun Alert.soundKind(): SoundKind? = when (kind) {
    AlertKind.PRE_ADHAN -> SoundKind.JINGLE
    AlertKind.PRAYER, AlertKind.IFTAR -> if (prayer == Prayer.FAJR) SoundKind.FAJR else SoundKind.DAY
    AlertKind.SUHOOR -> SoundKind.SUHOOR
    AlertKind.IMSAK -> null
    AlertKind.TARHIM -> SoundKind.TARHIM
}
