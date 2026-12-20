package nl.majikan.nidaconnect.tv.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import nl.majikan.nidaconnect.tv.ui.AppContainer

/** Starts the alerts after the TV boots, and again after the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        AlertService.sync(context, AppContainer(context.applicationContext).alertsWanted)
    }
}
