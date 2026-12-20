package nl.majikan.nidaconnect.tv.data

import android.content.SharedPreferences
import nl.majikan.nidaconnect.tv.domain.LastScene
import java.time.LocalTime

/** [SceneStore] in the app's preferences. */
class PreferencesSceneStore(private val prefs: SharedPreferences) : SceneStore {
    override fun load(): LastScene? {
        val from = prefs.getString(FROM, null) ?: return null
        val until = prefs.getString(UNTIL, null) ?: return null
        return runCatching { LastScene(LocalTime.parse(from), LocalTime.parse(until), prefs.getBoolean(RAMADAN, false)) }.getOrNull()
    }

    override fun save(scene: LastScene) {
        if (scene == load()) return
        prefs.edit()
            .putString(FROM, scene.daylightFrom.toString())
            .putString(UNTIL, scene.daylightUntil.toString())
            .putBoolean(RAMADAN, scene.ramadan)
            .apply()
    }

    private companion object {
        const val FROM = "dashboard.scene.daylightFrom"
        const val UNTIL = "dashboard.scene.daylightUntil"
        const val RAMADAN = "dashboard.scene.ramadan"
    }
}
