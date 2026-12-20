package nl.majikan.nidaconnect.tv.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** The TV's own screensaver setting: whether nidāsync is the chosen one, and opening the page to choose it. */
class ScreensaverSystem(private val context: Context) {
    /** True or false when the TV says; null when it does not tell apps (newer Android versions). */
    fun chosen(): Boolean? = runCatching {
        Settings.Secure.getString(context.contentResolver, "screensaver_components")
    }.getOrNull()?.let { it.contains(context.packageName) }

    /** The one-time command for a TV that hides the choice, run from a computer with adb. */
    val adbCommand: String get() =
        "adb shell settings put secure screensaver_components ${context.packageName}/${nl.majikan.nidaconnect.tv.dream.PrayerDream::class.java.name}"

    /**
     * Opens the TV's screensaver settings; false when the TV has no such page. Some makers (Philips) send the
     * request to a page that ignores it, which counts as none.
     */
    fun open(): Boolean {
        val intent = Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val target = context.packageManager.resolveActivity(intent, 0)?.activityInfo ?: return false
        if (target.name.contains("ignore", ignoreCase = true)) return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
