package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.TestScene

/**
 * The hidden test menu: test mode (Ramadan by day, night 27, Eid, or off) and every kind of notification on demand.
 * Opened with 7 times OK on the version in the settings; Back returns there.
 */
@Composable
fun TestMenuScreen(state: UiState, tr: Translator, vm: MainViewModel, onAlert: (AlertKind) -> Unit) {
    var detail by remember { mutableStateOf<RowDetail?>(null) }
    val show: (RowDetail) -> Unit = { detail = it }
    val first = rememberInitialFocus()
    val scene = state.settings.testScene
    fun sceneName(s: TestScene) = tr.t("tv.test.scene." + s.name.lowercase())
    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 34.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(tr.t("tv.test.title"), color = NidaColors.gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(14.dp))
                Text(tr.t("tv.test.subtitle"), color = NidaColors.muted, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.size(14.dp))
            Row(Modifier.weight(1f)) {
                Column(Modifier.weight(1f)) {
                    SettingsGroup(tr.t("tv.test.mode")) {
                        val name = sceneName(scene)
                        SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.test.mode"),
                            RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.test.mode"), name, tr.t("tv.test.mode.body")),
                            show, Modifier.focusRequester(first), onClick = { vm.stepTestScene(1) }, onStep = vm::stepTestScene,
                        ) { focused -> StepValue(name, focused) }
                        SettingsDivider()
                        SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.ramadanSetup.title"),
                            RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.ramadanSetup.title"), "", tr.t("tv.test.ramadanSetup.body")),
                            show, onClick = vm::openRamadanSetupTest) { Pill(tr.t("tv.test.show")) }
                    }
                    SettingsGroup(tr.t("settings.notifications")) {
                        val kinds = listOf(
                            AlertKind.PRE_ADHAN to "tv.settings.test.preAdhan", AlertKind.PRAYER to "tv.settings.test.adhan",
                            AlertKind.IFTAR to "tv.screensaver.iftar", AlertKind.SUHOOR to "tv.settings.test.suhoor",
                            AlertKind.TARHIM to "tv.settings.tarhim", AlertKind.IMSAK to "tv.settings.test.imsak",
                        )
                        kinds.forEachIndexed { i, (kind, key) ->
                            if (i > 0) SettingsDivider()
                            SettingsRow(SettingsIcon.BELL_DOT, SettingsColors.orange, tr.t(key),
                                RowDetail(SettingsIcon.BELL_DOT, SettingsColors.orange, tr.t(key), "", tr.t("tv.test.alert.body")),
                                show, onClick = { onAlert(kind) }) { Pill(tr.t("tv.test.show")) }
                        }
                    }
                }
                Spacer(Modifier.width(24.dp))
                DetailPanel(detail, Modifier.width(300.dp).heightIn(min = 300.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Spacer(Modifier.weight(1f))
                Text(tr.t("tv.test.hint"), color = SettingsColors.faint, fontSize = 13.sp)
            }
        }
    }
}
