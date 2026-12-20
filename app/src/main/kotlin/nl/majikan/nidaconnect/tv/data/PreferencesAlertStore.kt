package nl.majikan.nidaconnect.tv.data

import android.content.SharedPreferences

/** Keeps the alert switch and the last shown moments, so a restart never shows the same card twice. */
class PreferencesAlertStore(
    private val prefs: SharedPreferences,
    private val enabledByDefault: Boolean,
    private val pauseByDefault: Boolean,
) : AlertStore {

    override var enabled: Boolean
        get() = prefs.getBoolean(ENABLED, enabledByDefault)
        set(value) { prefs.edit().putBoolean(ENABLED, value).apply() }

    override var pausePlayback: Boolean
        get() = prefs.getBoolean(PAUSE, pauseByDefault)
        set(value) { prefs.edit().putBoolean(PAUSE, value).apply() }

    override fun shown(): Set<String> = prefs.getString(SHOWN, null)?.split('\n')?.filter(String::isNotEmpty)?.toSet() ?: emptySet()

    override fun markShown(key: String) {
        val list = (prefs.getString(SHOWN, null)?.split('\n')?.filter(String::isNotEmpty) ?: emptyList()) + key
        prefs.edit().putString(SHOWN, list.takeLast(KEEP).joinToString("\n")).apply()
    }

    companion object {
        const val ENABLED = "alerts.enabled"
        const val PAUSE = "alerts.pausePlayback"
        private const val SHOWN = "alerts.shown"
        /** Two days of cards is plenty: older moments are never due again. */
        private const val KEEP = 64
    }
}
