package nl.majikan.nidaconnect.tv.data

import android.content.SharedPreferences

/** The language in use, shared by the screens and the background alerts. */
class PreferencesLanguageStore(private val prefs: SharedPreferences) : LanguageStore {
    override var active: String?
        get() = prefs.getString(KEY, null)
        set(value) { prefs.edit().apply { if (value == null) remove(KEY) else putString(KEY, value) }.apply() }

    private companion object {
        const val KEY = "language.active"
    }
}
