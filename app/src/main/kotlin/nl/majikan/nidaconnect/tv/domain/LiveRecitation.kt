package nl.majikan.nidaconnect.tv.domain

import org.json.JSONObject
import java.net.URI

/**
 * Live recitation on the dashboard, sound only: the live broadcast from Makkah or Madinah, or a radio that recites
 * the Quran all day. Off by default. Value object.
 */
data class LiveRecitationSettings(
    val enabled: Boolean = false,
    /** A [LiveStation] id; null: the first chosen station. */
    val station: String? = null,
    /** A share of the TV's own volume, from [VOLUME_STEPS]. */
    val volume: Int = DEFAULT_VOLUME,
    /** Also quiet under the small cards (pre-adhan, imsak); the adhan and Nida's own sounds always pause it. */
    val pauseForCards: Boolean = true,
    /** Plays on in nidāsync's own screensaver. */
    val inScreensaver: Boolean = false,
    /** The stations to switch between ("choose stations"); null: not chosen yet, [LiveStations.defaultSelection]. */
    val selected: Set<String>? = null,
    /** Plays as soon as the app opens; off: it opens paused, and the Play/Pause key starts it. */
    val autoStart: Boolean = true,
) {
    companion object {
        const val DEFAULT_VOLUME = 25
        val VOLUME_STEPS = listOf(10, 15, 20, 25, 30, 40, 50, 60, 70, 80, 90, 100)
    }
}

/** The groups of the "choose stations" window, in their order. */
enum class LiveGroup { LIVE, RECITER, TRANSLATION, MIX, OTHER }

/**
 * One stream to listen to. Value object.
 * [name] is the short name (null for Makkah and Madinah, named from the language files; for a translation, the
 * reciter or translator if given). [variant] tells apart a reciter's radios with the same name (mujawwad, warsh).
 * [translation] is the language of a translation radio, in English as the list gives it ("German").
 */
data class LiveStation(
    val id: String,
    val name: String?,
    val url: String,
    val group: LiveGroup = LiveGroup.RECITER,
    val variant: String? = null,
    val translation: String? = null,
) {
    /** A broadcast (Makkah, Madinah) rather than a radio. */
    val isBroadcast: Boolean get() = group == LiveGroup.LIVE

    /** The last part of the stream's address, by which the default reciters are named in config.json. */
    val slug: String get() = url.trimEnd('/').substringAfterLast('/')
}

/** The stations from mp3quran.net's open lists, their groups and short names, and the choice among them. Pure logic. */
object LiveStations {
    const val MAKKAH = "makkah"
    const val MADINAH = "madinah"
    private const val RADIO = "radio:"
    private val SAFE_ID = Regex("^(makkah|madinah|radio:\\d{1,6})$")

    fun isSafeId(id: String): Boolean = SAFE_ID.matches(id)

    /** Makkah and Madinah from the live-tv list (only their sound is played), by their channel numbers. */
    fun parseBroadcasts(json: String, makkahChannel: Int, madinahChannel: Int): List<LiveStation> {
        val list = JSONObject(json).optJSONArray("livetv") ?: return emptyList()
        val byChannel = (0 until list.length()).mapNotNull { list.optJSONObject(it) }
            .associate { it.optInt("id", -1) to it.optString("url") }
        return listOfNotNull(
            byChannel[makkahChannel]?.takeIf(::isHttps)?.let { LiveStation(MAKKAH, null, it, LiveGroup.LIVE) },
            byChannel[madinahChannel]?.takeIf(::isHttps)?.let { LiveStation(MADINAH, null, it, LiveGroup.LIVE) },
        )
    }

    /**
     * The radios from the English list (its names say what each radio is), sorted by group and name. With
     * [localNames] (the same list in the app's language, by id) the reciters keep their name in that language.
     */
    fun parseRadios(json: String, localNames: Map<String, String> = emptyMap()): List<LiveStation> {
        val list = JSONObject(json).optJSONArray("radios") ?: return emptyList()
        val raw = (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { r ->
            val id = r.optInt("id", -1).takeIf { it >= 0 } ?: return@mapNotNull null
            val url = r.optString("url").takeIf(::isHttps) ?: return@mapNotNull null
            val name = r.optString("name").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            describe("$RADIO$id", name, url).let { s ->
                val local = localNames["$RADIO$id"]?.let(::shortName)
                if (local != null && s.translation == null) s.copy(name = local) else s
            }
        }
        return withVariants(raw).sortedWith(compareBy<LiveStation>({ it.group }, { it.translation ?: "" }, { it.name?.lowercase() ?: "" }, { it.variant ?: "" }))
    }

    /** Names by id from a list in another language. */
    fun names(json: String): Map<String, String> {
        val list = JSONObject(json).optJSONArray("radios") ?: return emptyMap()
        return (0 until list.length()).mapNotNull { list.optJSONObject(it) }
            .filter { it.optInt("id", -1) >= 0 && it.optString("name").isNotBlank() }
            .associate { "$RADIO${it.optInt("id")}" to it.optString("name").trim() }
    }

    /** "Radio Mishary Alafasi" → "Mishary Alafasi", "-Main Radio-" → "Main Radio", "Abdullah Al-Mousa - Radio" → "Abdullah Al-Mousa". */
    fun shortName(raw: String): String = raw.trim()
        .replace(Regex("^-+\\s*|\\s*-+$"), "")
        .replace(Regex("^(Radio|Radyo|Rádio)\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+-\\s+Radio$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()

    private val TRANSLATION_INTO = Regex("^Quran translation into (\\p{L}+)(?:\\s+-\\s+(.+))?$", RegexOption.IGNORE_CASE)
    private val TRANSLATION_OF = Regex("^Translation of the meanings of the Quran in (\\p{L}+)$", RegexOption.IGNORE_CASE)
    private val QURAN_IN = Regex("^Quran in (\\p{L}+)\\s+-\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val MIX = listOf("main radio", "beautiful recitations", "many reciters", "amazing short", "al-mulk surah",
        "holy quran from", "verses of serenity")
    private val OTHER = listOf("fatwa", "ruqyah", "sahih", "stories", "remembrance", "takbeer", "tafseer", "tafsir",
        "interpretation", "interpreting", "biography", "jurisprudential", "virtue of")
    private val ARABIC = Regex("\\p{InArabic}")

    private fun describe(id: String, name: String, url: String): LiveStation {
        val short = shortName(name)
        TRANSLATION_INTO.find(short)?.let { m -> return LiveStation(id, m.groupValues[2].ifEmpty { null }, url, LiveGroup.TRANSLATION, translation = m.groupValues[1]) }
        TRANSLATION_OF.find(short)?.let { m -> return LiveStation(id, null, url, LiveGroup.TRANSLATION, translation = m.groupValues[1]) }
        QURAN_IN.find(short)?.let { m -> return LiveStation(id, m.groupValues[2], url, LiveGroup.TRANSLATION, translation = m.groupValues[1]) }
        val lower = short.lowercase()
        val group = when {
            MIX.any { it in lower } -> LiveGroup.MIX
            OTHER.any { it in lower } || ARABIC.containsMatchIn(short) -> LiveGroup.OTHER
            else -> LiveGroup.RECITER
        }
        return LiveStation(id, short, url, group)
    }

    /** A reciter with more radios: each gets what its address adds (abdulbasit_abdulsamad_warsh → warsh). */
    private fun withVariants(stations: List<LiveStation>): List<LiveStation> =
        stations.groupBy { it.group to (it.translation to it.name) }.values.flatMap { same ->
            if (same.size < 2) return@flatMap same
            val parts = same.map { it.slug.split('_') }
            val common = parts.reduce { a, b -> a.zip(b).takeWhile { (x, y) -> x == y }.map { it.first } }.size
            same.zip(parts).map { (s, p) ->
                s.copy(variant = p.drop(common).filter { it.isNotEmpty() }.joinToString(" ") { VARIANT_WORDS[it] ?: it }.ifEmpty { null })
            }
        }

    private val VARIANT_WORDS = mapOf("mojawwad" to "mujawwad", "qalon" to "qalun", "assosi" to "as-susi", "aldorai" to "ad-duri", "aldori" to "ad-duri")

    /** The language codes of the app for the languages the list names in English. */
    val TRANSLATION_LANGUAGES = mapOf("english" to "en", "dutch" to "nl", "german" to "de", "french" to "fr",
        "spanish" to "es", "turkish" to "tr", "chinese" to "zh-Hans", "indonesian" to "id", "japanese" to "ja", "arabic" to "ar")

    /** Until the viewer chooses: Makkah, Madinah, the reciters from config.json, and the translations in the app's language. */
    fun defaultSelection(stations: List<LiveStation>, appLanguage: String, defaultRadios: Set<String>): Set<String> =
        stations.filter { s ->
            s.group == LiveGroup.LIVE || (s.group == LiveGroup.RECITER && s.slug in defaultRadios) ||
                (s.group == LiveGroup.TRANSLATION && TRANSLATION_LANGUAGES[s.translation?.lowercase()] == appLanguage)
        }.map { it.id }.toSet()

    /** The stations to switch between: the chosen ones in list order; when none is chosen, Makkah and Madinah. */
    fun rotation(stations: List<LiveStation>, selected: Set<String>): List<LiveStation> =
        stations.filter { it.id in selected }.ifEmpty { stations.filter { it.isBroadcast }.ifEmpty { stations } }

    /** The station to play: the chosen one when it is among [rotation] (or nothing is loaded), else the first. */
    fun current(chosen: String?, rotation: List<LiveStation>): String {
        if (rotation.isEmpty()) return chosen ?: MAKKAH
        return chosen?.takeIf { id -> rotation.any { it.id == id } } ?: rotation.first().id
    }

    /** mp3quran.net answers in Arabic, and the names of the reciters are kept in Arabic there; otherwise English. */
    fun listLanguage(appLanguage: String): String = if (appLanguage == "ar") "ar" else "eng"

    private fun isHttps(url: String): Boolean = runCatching { URI(url).scheme == "https" && URI(url).host != null }.getOrDefault(false)
}
