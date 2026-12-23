package nl.majikan.nidaconnect.tv.alerts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import nl.majikan.nidaconnect.tv.domain.CardPermission

/** "Display over other apps" on this TV: whether it is allowed, and whether the TV has a screen to allow it. */
class OverlayPermission(private val context: Context) {

    /** The way to allow it on a TV without that screen. */
    val adbCommand: String = "adb shell appops set ${context.packageName} SYSTEM_ALERT_WINDOW allow"

    fun state(): CardPermission = CardPermission.of(Settings.canDrawOverlays(context), hasScreen(), Build.VERSION.SDK_INT)

    /** Opens the screen for this app, or the list of apps on TVs that only have that. */
    fun openScreen() {
        for (intent in intents()) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }

    private fun hasScreen(): Boolean = intents().any { intent ->
        // Some TVs answer with an empty stand-in that only says the setting is not available.
        context.packageManager.queryIntentActivities(intent, 0).any { it.activityInfo.packageName != STAND_IN_PACKAGE }
    }

    private fun intents() = listOf(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    )

    private companion object {
        const val STAND_IN_PACKAGE = "com.android.frameworkpackagestubs"
    }
}
