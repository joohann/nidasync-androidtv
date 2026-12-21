package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import nl.majikan.nidaconnect.tv.domain.WakeTestResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The self-test "can this TV turn itself on": while it runs, turn the TV off now, with a countdown to the moment it
 * should come back on (and that clock time, to set a timer for); afterwards the result once, and when it failed,
 * that "Turn TV on for suhoor" is now off and why.
 */
@Composable
fun WakeTestDialog(state: UiState, tr: Translator, vm: MainViewModel) {
    Dialog(onDismissRequest = vm::closeWakeTest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(state.wakeTest) {
            while (state.wakeTest == WakeTestResult.RUNNING) {
                delay(TICK_MILLIS)
                now = System.currentTimeMillis()
                vm.refreshWakeTest()
            }
        }
        val running = state.wakeTest == WakeTestResult.RUNNING
        val (tint, icon) = when (state.wakeTest) {
            WakeTestResult.WORKS -> SettingsColors.green to SettingsIcon.TV
            WakeTestResult.FAILED -> SettingsColors.red to SettingsIcon.TV
            else -> SettingsColors.blue to SettingsIcon.TV
        }
        val title = tr.t(when (state.wakeTest) {
            WakeTestResult.RUNNING -> "tv.wakeTest.off.title"
            WakeTestResult.WORKS -> "tv.wakeTest.works.title"
            WakeTestResult.FAILED -> "tv.wakeTest.failed.title"
            WakeTestResult.SCREEN_WAS_ON -> "tv.wakeTest.screenOn.title"
            WakeTestResult.NOT_TESTED -> "tv.settings.tvWakeTest"
        })
        val clock = Instant.ofEpochMilli(state.wakeTestDue).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
        val body = when (state.wakeTest) {
            WakeTestResult.RUNNING -> tr.t("tv.wakeTest.off.body", WakeTestResult.TEST_DELAY_SECONDS / 60, tr.t("app.name"), clock)
            WakeTestResult.WORKS -> tr.t("tv.settings.tvWakeTest.works.body")
            WakeTestResult.FAILED -> tr.t("tv.wakeTest.failed.off") + "\n\n" + tr.t("tv.settings.tvWake.failedHa")
            WakeTestResult.SCREEN_WAS_ON -> tr.t("tv.settings.tvWakeTest.screenOn.body")
            WakeTestResult.NOT_TESTED -> ""
        }
        val shape = RoundedCornerShape(22.dp)
        Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
            Column(
                Modifier.width(620.dp).background(SetupBackground, shape).border(2.dp, SettingsColors.groupLine, shape).padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconTile(icon, tint, 64.dp)
                Spacer(Modifier.height(18.dp))
                Text(title, color = NidaColors.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(branded(body), color = NidaColors.muted, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
                if (running) {
                    val left = ((state.wakeTestDue - now) / 1000).coerceAtLeast(0)
                    Spacer(Modifier.height(22.dp))
                    Text(if (left > 0) "%d:%02d".format(left / 60, left % 60) else tr.t("tv.wakeTest.waiting"),
                        color = NidaColors.gold, fontSize = if (left > 0) 56.sp else 20.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(26.dp))
                val first = rememberInitialFocus()
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (state.wakeTest) {
                        WakeTestResult.RUNNING -> TvButton(tr.t("tv.wakeTest.stop"), onClick = vm::closeWakeTest, modifier = Modifier.focusRequester(first))
                        WakeTestResult.SCREEN_WAS_ON -> {
                            TvButton(tr.t("tv.wakeTest.again"), onClick = vm::startWakeTest, primary = true, modifier = Modifier.focusRequester(first))
                            TvButton(tr.t("tv.wakeTest.close"), onClick = vm::closeWakeTest)
                        }
                        else -> TvButton(tr.t("tv.wakeTest.close"), onClick = vm::closeWakeTest, primary = true, modifier = Modifier.focusRequester(first))
                    }
                }
            }
        }
    }
}

private const val TICK_MILLIS = 1_000L
