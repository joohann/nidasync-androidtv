package nl.majikan.nidaconnect.tv.ui

import android.content.Context
import android.content.res.Configuration
import nl.majikan.nidaconnect.tv.data.LanguageStore
import java.util.Locale

/**
 * `t("key", args…)`: every visible text comes from Strings/<lang>.json, which the build turns into Android
 * string resources (dots become underscores). Android falls back to EN; an unknown key shows itself.
 * The language is the one in [languages] (from Nida, or the standalone choice), else the TV's system language.
 */
class Translator(private val context: Context, private val languages: LanguageStore) {
    private var cached: Pair<String?, Context>? = null

    private fun localized(): Context {
        val tag = languages.active
        cached?.takeIf { it.first == tag }?.let { return it.second }
        val c = if (tag == null) context
            else context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })
        cached = tag to c
        return c
    }

    val locale: Locale get() = localized().resources.configuration.locales[0]
    val language: String get() = locale.language

    fun t(key: String, vararg args: Any): String {
        val c = localized()
        val id = c.resources.getIdentifier(key.replace('.', '_'), "string", c.packageName)
        if (id == 0) return key
        // Always formatted, also without arguments, so a "%%" in the resources becomes one "%".
        return c.getString(id, *args.map { it.toString() }.toTypedArray())
    }
}
