package nl.majikan.nidaconnect.tv.domain

import org.json.JSONObject
import java.net.URI

/** When a background in the library is meant for; the dashboard has a day and an evening slot. */
enum class BackgroundSlot { DAY, EVENING }

/** One picture in the nidāsync background library, the same catalog as the Nida panel. Value object. */
data class CatalogBackground(
    val id: String,
    val label: String,
    val type: String,
    val url: String,
    val thumbUrl: String?,
    val sha256: String,
    /** Who or what to name with the picture; empty when there is nothing to name (the AI pictures). */
    val credit: String,
) {
    /** "always" fits both; "day" (and "fajr") the day; "night", "maghrib" and "ramadan" the evening. */
    fun fits(slot: BackgroundSlot): Boolean = type == "always" || when (slot) {
        BackgroundSlot.DAY -> type == "day" || type == "fajr"
        BackgroundSlot.EVENING -> type == "night" || type == "maghrib" || type == "ramadan"
    }
}

/**
 * Reads the background manifest. Only https files on the library's own host with a SHA-256 are taken, as with the
 * sounds; a thumbnail on another host is left out. Pure logic.
 */
object BackgroundCatalogParser {
    private val TYPES = setOf("always", "day", "fajr", "maghrib", "night", "ramadan")

    fun parse(json: String, host: String): List<CatalogBackground> {
        val items = runCatching { JSONObject(json).optJSONArray("items") }.getOrNull() ?: return emptyList()
        return (0 until items.length()).mapNotNull { i -> items.optJSONObject(i)?.let { read(it, host) } }
    }

    private fun onHost(url: String, host: String): Boolean =
        runCatching { URI(url) }.getOrNull()?.let { it.scheme == "https" && it.host.equals(host, ignoreCase = true) } == true

    private fun read(o: JSONObject, host: String): CatalogBackground? {
        val id = o.optString("id").takeIf(CatalogSound::isSafeId) ?: return null
        val label = o.optString("label").takeIf { it.isNotEmpty() } ?: return null
        val type = o.optString("type").takeIf { it in TYPES } ?: return null
        val url = o.optString("url").takeIf { onHost(it, host) } ?: return null
        val thumb = o.optString("thumbUrl").takeIf { onHost(it, host) }
        val sha = o.optString("sha256").lowercase().takeIf { s -> s.length == 64 && s.all { it in '0'..'9' || it in 'a'..'f' } } ?: return null
        return CatalogBackground(id, label, type, url, thumb, sha, o.optString("credit").trim().take(MAX_CREDIT))
    }

    private const val MAX_CREDIT = 120
}

/**
 * The chosen background per slot (null is the standard nidāsync scene) and how much it is dimmed, 0 to
 * [MAX_DIM] percent, so the times stand out more. Value object.
 */
data class BackgroundChoice(val day: String? = null, val evening: String? = null, val dim: Int = 0) {
    companion object {
        const val MAX_DIM = 70
        val DIM_STEPS = (0..MAX_DIM step 10).toList()
    }

    fun of(slot: BackgroundSlot): String? = if (slot == BackgroundSlot.DAY) day else evening
    fun with(slot: BackgroundSlot, id: String?): BackgroundChoice = if (slot == BackgroundSlot.DAY) copy(day = id) else copy(evening = id)
}
