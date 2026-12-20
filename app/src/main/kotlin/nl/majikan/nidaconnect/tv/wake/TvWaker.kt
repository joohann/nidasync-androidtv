package nl.majikan.nidaconnect.tv.wake

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import nl.majikan.nidaconnect.tv.domain.WakeTestResult
import nl.majikan.nidaconnect.tv.ui.MainActivity

/**
 * Turns the TV on from standby like an alarm clock, where the TV lets an app do that: an alarm-clock alarm, a
 * wakelock that turns the screen on, and the dashboard in front. A self-test tells whether this TV can.
 */
class TvWaker(private val context: Context, private val prefs: SharedPreferences) {
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    /** Sets the suhoor alarm at [atMillis], or cancels it with null. */
    fun schedule(atMillis: Long?) {
        val pending = pending(test = false)
        if (atMillis == null) { alarms.cancel(pending); prefs.edit().remove(KEY_SCHEDULED).apply(); return }
        if (prefs.getLong(KEY_SCHEDULED, 0) == atMillis) return
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, null), pending)
        prefs.edit().putLong(KEY_SCHEDULED, atMillis).apply()
    }

    /** Starts the self-test: the alarm goes off in [WakeTestResult.TEST_DELAY_SECONDS]; turn the TV off meanwhile. */
    fun startTest() {
        val at = System.currentTimeMillis() + WakeTestResult.TEST_DELAY_SECONDS * 1000
        prefs.edit().putLong(KEY_TEST_DUE, at).putString(KEY_TEST_RESULT, WakeTestResult.RUNNING.name).putBoolean(KEY_TEST_SEEN, false).apply()
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at, null), pending(test = true))
    }

    fun result(): WakeTestResult {
        val r = WakeTestResult.parse(prefs.getString(KEY_TEST_RESULT, null))
        // A test alarm that never came (the TV was unplugged, say) is not left running for ever.
        val due = prefs.getLong(KEY_TEST_DUE, 0)
        if (r == WakeTestResult.RUNNING && due > 0 && System.currentTimeMillis() - due > STALE_MILLIS) { record(WakeTestResult.FAILED); return WakeTestResult.FAILED }
        return r
    }

    /** When the running test's alarm goes off (epoch millis), for the countdown. */
    fun testDue(): Long = prefs.getLong(KEY_TEST_DUE, 0)

    /** Whether the last result has been shown to the user. */
    fun resultSeen(): Boolean = prefs.getBoolean(KEY_TEST_SEEN, true)
    fun markSeen() = prefs.edit().putBoolean(KEY_TEST_SEEN, true).apply()

    /** Stops a running test. */
    fun cancelTest() {
        alarms.cancel(pending(test = true))
        prefs.edit().remove(KEY_TEST_DUE).putString(KEY_TEST_RESULT, WakeTestResult.NOT_TESTED.name).putBoolean(KEY_TEST_SEEN, true).apply()
    }

    /** A failed test also switches the TV's own suhoor alarm off: it would not turn this TV on. */
    private fun record(result: WakeTestResult) {
        val edit = prefs.edit().putString(KEY_TEST_RESULT, result.name)
        if (result == WakeTestResult.FAILED) edit.putInt(KEY_OWN_WAKE_MINUTES, 0)
        edit.apply()
    }

    private fun pending(test: Boolean): PendingIntent = PendingIntent.getBroadcast(
        context, if (test) 2 else 1,
        Intent(context, WakeReceiver::class.java).setAction(ACTION_WAKE).putExtra(EXTRA_TEST, test),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Screen on and the dashboard in front; for a test, the result once it is clear. */
    fun wake(test: Boolean) {
        val power = context.getSystemService(PowerManager::class.java)
        val due = if (test) prefs.getLong(KEY_TEST_DUE, 0) else prefs.getLong(KEY_SCHEDULED, 0)
        val late = if (due > 0) System.currentTimeMillis() - due else 0
        val wasOn = power.isInteractive
        Log.i(TAG, "alarm fired (test=$test), ${late / 1000} s late, screen on before: $wasOn")
        if (!test) prefs.edit().remove(KEY_SCHEDULED).apply()
        // Too late: Android slept through it and something else woke the TV; don't jump in front of what they do now.
        if (late > WakeTestResult.MAX_LATE_MILLIS) {
            if (test) record(WakeTestResult.FAILED)
            return
        }
        @Suppress("DEPRECATION")
        val lock = power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE, TAG,
        )
        lock.acquire(WAKELOCK_MILLIS)
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_WAKE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
        if (test) Handler(Looper.getMainLooper()).postDelayed({
            val result = WakeTestResult.judge(late, wasOn, power.isInteractive)
            Log.i(TAG, "test result: $result")
            record(result)
        }, JUDGE_AFTER_MILLIS)
    }

    companion object {
        const val ACTION_WAKE = "nl.majikan.nidaconnect.WAKE"
        private const val EXTRA_TEST = "test"
        private const val TAG = "TvWaker"
        private const val KEY_SCHEDULED = "wake.scheduled"
        private const val KEY_TEST_DUE = "wake.test.due"
        const val KEY_TEST_RESULT = "wake.test.result"
        private const val KEY_TEST_SEEN = "wake.test.seen"
        private const val KEY_OWN_WAKE_MINUTES = nl.majikan.nidaconnect.tv.data.PreferencesSettingsStore.RAMADAN_TV_WAKE
        private const val WAKELOCK_MILLIS = 15_000L
        private const val JUDGE_AFTER_MILLIS = 4_000L
        private const val STALE_MILLIS = 30 * 60_000L

        fun isTest(intent: Intent) = intent.getBooleanExtra(EXTRA_TEST, false)
    }
}

class WakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TvWaker.ACTION_WAKE) return
        val prefs = context.getSharedPreferences("nida-connect", Context.MODE_PRIVATE)
        val pending = goAsync()
        TvWaker(context.applicationContext, prefs).wake(TvWaker.isTest(intent))
        Handler(Looper.getMainLooper()).postDelayed({ pending.finish() }, 5_000L)
    }
}
