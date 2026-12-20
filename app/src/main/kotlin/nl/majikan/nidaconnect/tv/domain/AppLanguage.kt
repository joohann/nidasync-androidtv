package nl.majikan.nidaconnect.tv.domain

/**
 * Which language the TV speaks. With Home Assistant it follows Nida's `language` setting, the same choice as the
 * panel; standalone the TV has its own choice. "auto" is always the TV's system language. Pure logic.
 */
object AppLanguage {
    /** The languages the TV has texts for (Strings/<lang>.json). */
    val SUPPORTED = listOf("en", "nl", "ar", "de", "es", "fr", "id", "ja", "tr", "zh-Hans")
    const val AUTO = "auto"
    private const val FALLBACK = "en"

    /** A language tag ("nl", "nl-BE", "zh_CN") mapped to one the TV has texts for; null when it has none. */
    fun match(tag: String?): String? {
        val t = tag?.trim()?.replace('_', '-')?.takeIf(String::isNotEmpty) ?: return null
        SUPPORTED.firstOrNull { it.equals(t, ignoreCase = true) }?.let { return it }
        val primary = t.substringBefore('-').lowercase()
        return SUPPORTED.firstOrNull { it.substringBefore('-').lowercase() == primary }
    }

    /**
     * With Home Assistant: Nida's choice; "auto" (or nothing) means the TV's own system language (null).
     * English when Nida names a language the TV has no texts for, as the panel falls back to English.
     */
    fun fromNida(setting: String?): String? {
        val wanted = setting?.takeUnless { it.isBlank() || it.equals(AUTO, ignoreCase = true) } ?: return null
        return match(wanted) ?: FALLBACK
    }

    /** Standalone: null means the TV's system language. */
    fun standalone(choice: String?): String? = choice?.takeUnless { it == AUTO }?.let(::match)

    /** The next choice on the settings screen: automatic, then each language, then automatic again. */
    fun next(choice: String): String {
        val all = listOf(AUTO) + SUPPORTED
        return all[(all.indexOf(choice) + 1).mod(all.size)]
    }
}
