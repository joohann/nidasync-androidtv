package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.RamadanSettings
import nl.majikan.nidaconnect.tv.domain.RamadanSetup
import nl.majikan.nidaconnect.tv.domain.SoundKind
import nl.majikan.nidaconnect.tv.domain.SuhoorSound
import nl.majikan.nidaconnect.tv.domain.WakeTestResult
import nl.majikan.nidaconnect.tv.wake.TvBrand
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The Ramadan setup: once a year, from Maghrib on the day before Ramadan, the Ramadan choices one page at a time, in
 * the look of the first setup. Every choice is the same setting as in Settings › Ramadan. [onPreview] shows a sample
 * notification over the screen.
 */
@Composable
fun RamadanSetupScreen(state: UiState, tr: Translator, vm: MainViewModel, onPreview: (AlertKind) -> Unit) {
    val step = state.ramadanSetupStep.coerceIn(0, RamadanSetup.LAST)
    val r = state.settings.ramadan
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadLibrary() }
    key(step) {
        when (step) {
            0 -> WelcomePage(state, tr, vm)
            1 -> Page(state, tr, vm, SettingsIcon.BELL, SettingsColors.gold, "tv.settings.suhoor", tr.t("tv.ramadanSetup.suhoor.body")) {
                Label(tr.t("tv.ramadanSetup.minutesBeforeImsak"))
                Chips(RamadanSettings.SUHOOR_STEPS, r.suhoorMinutes, tr, first = true, onPick = vm::setSuhoor)
                Spacer(Modifier.height(14.dp))
                Info(imsakAt(state, tr, r.suhoorMinutes)?.let { (at, imsak) -> tr.t("tv.ramadanSetup.suhoor.at", at, imsak) } ?: tr.t("tv.settings.suhoor.body"))
                Spacer(Modifier.height(14.dp))
                Label(tr.t("tv.settings.suhoorSound"))
                val current = SuhoorSound.current(r.suhoorSound, state.library.sounds)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvButton("‹", onClick = { vm.stepSuhoorSound(-1) })
                    TvButton((if (current == SuhoorSound.NONE) "" else if (state.previewing == SoundKind.SUHOOR) "■  " else "▶  ") + suhoorSoundName(current, state, tr),
                        onClick = { if (current != SuhoorSound.NONE) vm.preview(SoundKind.SUHOOR) })
                    TvButton("›", onClick = { vm.stepSuhoorSound(1) })
                }
                Spacer(Modifier.height(14.dp))
                TvButton(tr.t("tv.ramadanSetup.example"), onClick = { onPreview(AlertKind.SUHOOR) })
            }
            2 -> Page(state, tr, vm, SettingsIcon.MUSIC, SettingsColors.purple, "tv.settings.tarhim", tr.t("tv.ramadan.tarhim.about")) {
                Label(tr.t("tv.ramadanSetup.minutesBeforeFajr"))
                Chips(RamadanSettings.TARHIM_STEPS, r.tarhimMinutes, tr, first = true, onPick = vm::setTarhim)
                Spacer(Modifier.height(14.dp))
                val choices = vm.tarhimChoices()
                val chosen = r.tarhimSound?.takeIf { it in choices } ?: choices.firstOrNull()
                if (chosen == null) {
                    Info(tr.t("tv.settings.tarhimSound.none.body"))
                } else {
                    val name = state.library.sounds.firstOrNull { it.id == chosen }?.label ?: chosen
                    Label(tr.t("tv.settings.tarhimSound"))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        TvButton("‹", onClick = { vm.stepTarhimSound(-1) })
                        TvButton((if (state.previewing == SoundKind.TARHIM) "■  " else "▶  ") + name, onClick = { vm.preview(SoundKind.TARHIM) })
                        TvButton("›", onClick = { vm.stepTarhimSound(1) })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Info(tr.t("tv.settings.tarhim.body"))
                Spacer(Modifier.height(14.dp))
                TvButton(tr.t("tv.ramadanSetup.example"), onClick = { onPreview(AlertKind.TARHIM) })
            }
            3 -> TvWakePage(state, tr, vm)
            4 -> Page(state, tr, vm, SettingsIcon.MOON, SettingsColors.gold, "tv.ramadanSetup.alerts", tr.t("tv.ramadanSetup.alerts.body")) {
                ToggleCard(SettingsIcon.BELL, SettingsColors.gold, tr.t("tv.settings.imsakAlert"), tr.t("tv.settings.imsakAlert.body"), r.imsakAlert, first = true, onClick = vm::toggleImsakAlert)
                Spacer(Modifier.height(12.dp))
                ToggleCard(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.iftarCard"), tr.t("tv.settings.iftarCard.body"), r.iftarCard, onClick = vm::toggleIftarCard)
                Spacer(Modifier.height(14.dp))
                TvButton(tr.t("tv.ramadanSetup.exampleIftar"), onClick = { onPreview(if (r.iftarCard) AlertKind.IFTAR else AlertKind.PRAYER) })
            }
            5 -> Page(state, tr, vm, SettingsIcon.SUN, SettingsColors.teal, "tv.ramadanSetup.screen", tr.t("tv.ramadanSetup.screen.body")) {
                ToggleCard(SettingsIcon.LIST, SettingsColors.gold, tr.t("tv.ramadan.duaOfDay"), tr.t("tv.settings.dua.body"), r.dua, first = true, onClick = vm::toggleDua)
                Spacer(Modifier.height(12.dp))
                ToggleCard(SettingsIcon.SUN, SettingsColors.gold, tr.t("tv.settings.qadr"), tr.t("tv.settings.qadr.body"), r.qadr, onClick = vm::toggleQadr)
                Spacer(Modifier.height(12.dp))
                ToggleCard(SettingsIcon.LIST, SettingsColors.blue, tr.t("tv.settings.ramadanTimes"), tr.t("tv.settings.ramadanTimes.body"), r.showTimes, onClick = vm::toggleRamadanTimes)
                Spacer(Modifier.height(14.dp))
                TvButton(tr.t("tv.ramadanSetup.previewDashboard"), onClick = vm::previewRamadanFromSetup)
            }
            else -> DonePage(state, tr, vm)
        }
    }
}

/** One page: icon and title, the explanation, the content, and Back, the dots and Next at the bottom. */
@Composable
private fun Page(
    state: UiState, tr: Translator, vm: MainViewModel, icon: SettingsIcon, tint: Color, titleKey: String, body: String,
    nextKey: String = "tv.ramadanSetup.next", content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.align(Alignment.TopCenter).width(720.dp).fillMaxHeight().padding(top = 44.dp, bottom = 96.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                IconTile(icon, tint, 44.dp)
                Text(tr.t(titleKey), color = NidaColors.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(body, color = NidaColors.muted, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(22.dp))
            content()
        }
        Footer(state, tr, vm, back = tr.t("setup.back") to vm::ramadanSetupBack, next = tr.t(nextKey) to vm::ramadanSetupNext)
    }
}

@Composable
private fun Footer(state: UiState, tr: Translator, vm: MainViewModel, back: Pair<String, () -> Unit>?, next: Pair<String, () -> Unit>?,
                   extra: Pair<String, () -> Unit>? = null, nextFocus: Boolean = false, gold: Boolean = false) {
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 56.dp, vertical = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { back?.let { (label, action) -> TvButton(label, onClick = action) } }
            Dots(state.ramadanSetupStep, RamadanSetup.STEPS)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                extra?.let { (label, action) -> TvButton(label, onClick = action) }
                next?.let { (label, action) ->
                    val focus = if (nextFocus) rememberInitialFocus() else null
                    TvButton(label, onClick = action, primary = true, gold = gold, modifier = focus?.let { Modifier.focusRequester(it) } ?: Modifier)
                }
            }
        }
    }
}

@Composable
private fun Dots(current: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(Modifier.size(if (i == current) 24.dp else 8.dp, 8.dp).clip(CircleShape)
                .background(if (i == current) NidaColors.gold else Color(0x33FFFFFF)))
        }
    }
}

/** The welcome: "Ramadan Mubarak" on the golden night, the only page with this luxe look. */
@Composable
private fun WelcomePage(state: UiState, tr: Translator, vm: MainViewModel) {
    Box(Modifier.fillMaxSize()) {
        GoldenNight()
        Column(Modifier.align(Alignment.Center).width(720.dp).padding(bottom = 50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GoldCrescent(Modifier.size(112.dp))
            Spacer(Modifier.height(4.dp))
            Text(tr.t("tv.ramadanSetup.greeting.ar"), style = goldText(ArefRuqaa, 56.sp, FontWeight.Bold))
            Text(tr.t("tv.ramadanSetup.welcome.title"), style = goldText(Cormorant, 54.sp, FontWeight.SemiBold))
            Spacer(Modifier.height(10.dp))
            GoldDivider()
            Spacer(Modifier.height(14.dp))
            Text(branded(tr.t("tv.ramadanSetup.welcome.body", tr.t("app.name"))), color = Color(0xFFCDBF9F), fontSize = 16.sp, lineHeight = 24.sp,
                textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 600.dp))
        }
        Footer(state, tr, vm, back = tr.t("tv.ramadanSetup.later") to vm::ramadanSetupLaterClose,
            next = tr.t("tv.ramadanSetup.start") to vm::ramadanSetupNext,
            extra = tr.t("tv.ramadanSetup.defaults") to vm::finishRamadanSetup, nextFocus = true, gold = true)
    }
}

/** With Home Assistant set up for it, HA wakes the TVs (Wake-on-LAN); otherwise the TV's own alarm and its self-test. */
@Composable
private fun TvWakePage(state: UiState, tr: Translator, vm: MainViewModel) {
    val haWake = state.ha.tvWakeMinutes.takeIf { state.settings.source == PrayerSource.HOME_ASSISTANT }
    val body = tr.t(if (haWake != null) "tv.settings.tvWake.body" else "tv.settings.tvWake.own.body")
    Page(state, tr, vm, SettingsIcon.TV, SettingsColors.blue, "tv.settings.tvWake", body) {
        Label(tr.t("tv.ramadanSetup.minutesBeforeImsak"))
        if (haWake != null) {
            Chips(RamadanSettings.WAKE_STEPS, haWake, tr, first = true, onPick = vm::setTvWake)
            Spacer(Modifier.height(14.dp))
            Info(tr.t("tv.ramadanSetup.tvWake.ha"))
        } else {
            Chips(RamadanSettings.WAKE_STEPS, state.settings.ramadan.tvWakeMinutes, tr, first = true, onPick = vm::setOwnTvWake)
            Spacer(Modifier.height(14.dp))
            val testKey = "tv.settings.tvWakeTest." + when (state.wakeTest) {
                WakeTestResult.NOT_TESTED -> "notTested"
                WakeTestResult.RUNNING -> "running"
                WakeTestResult.WORKS -> "works"
                WakeTestResult.FAILED -> "failed"
                WakeTestResult.SCREEN_WAS_ON -> "screenOn"
            }
            Info(tr.t(testKey + ".body") + (if (state.wakeTest == WakeTestResult.FAILED) "\n\n" + tr.t("tv.settings.tvWake.failedHa") else "\n\n" + tr.t(TvBrand.hintKey())))
            Spacer(Modifier.height(14.dp))
            TvButton(tr.t("tv.ramadanSetup.tvWake.test"), onClick = vm::startWakeTest)
        }
    }
}

@Composable
private fun DonePage(state: UiState, tr: Translator, vm: MainViewModel) {
    val r = state.settings.ramadan
    fun minutes(m: Int, key: String) = if (m == 0) tr.t("state.off") else tr.t(key, m)
    fun onOff(on: Boolean) = tr.t(if (on) "state.on" else "state.off")
    val haWake = state.ha.tvWakeMinutes.takeIf { state.settings.source == PrayerSource.HOME_ASSISTANT }
    val rows = listOf(
        "tv.settings.suhoor" to minutes(r.suhoorMinutes, "tv.ramadanSetup.beforeImsak"),
        "tv.settings.suhoorSound" to suhoorSoundName(SuhoorSound.current(r.suhoorSound, state.library.sounds), state, tr),
        "tv.settings.tarhim" to minutes(r.tarhimMinutes, "tv.settings.tarhim.minutes"),
        "tv.settings.tvWake" to minutes(haWake ?: r.tvWakeMinutes, "tv.ramadanSetup.beforeImsak"),
        "tv.settings.imsakAlert" to onOff(r.imsakAlert),
        "tv.settings.iftarCard" to onOff(r.iftarCard),
        "tv.ramadan.duaOfDay" to onOff(r.dua),
        "tv.settings.qadr" to onOff(r.qadr),
        "tv.settings.ramadanTimes" to tr.t(if (r.showTimes) "tv.settings.ramadanTimes.show" else "tv.settings.ramadanTimes.hide"),
    )
    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.align(Alignment.TopCenter).width(720.dp).fillMaxHeight().padding(top = 44.dp, bottom = 96.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                IconTile(SettingsIcon.MOON, SettingsColors.gold, 44.dp)
                Text(tr.t("tv.ramadanSetup.done.title"), color = NidaColors.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(tr.t("tv.ramadanSetup.done.body"), color = NidaColors.muted, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(18.dp))
            val shape = RoundedCornerShape(18.dp)
            Column(Modifier.fillMaxWidth().clip(shape).background(SettingsColors.group).border(2.dp, SettingsColors.groupLine, shape).padding(horizontal = 20.dp, vertical = 6.dp)) {
                rows.forEachIndexed { i, (k, v) ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsColors.groupLine))
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        Text(tr.t(k), color = NidaColors.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text(v, color = NidaColors.gold, fontSize = 15.sp)
                    }
                }
            }
        }
        Footer(state, tr, vm, back = tr.t("setup.back") to vm::ramadanSetupBack,
            next = tr.t("tv.ramadanSetup.finish") to vm::finishRamadanSetup,
            extra = tr.t("tv.ramadanSetup.previewDashboard") to vm::previewRamadanFromSetup, nextFocus = true)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = NidaColors.muted, fontSize = 14.sp)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Info(text: String) {
    val shape = RoundedCornerShape(18.dp)
    Text(text, color = NidaColors.muted, fontSize = 14.sp, lineHeight = 20.sp,
        modifier = Modifier.fillMaxWidth().clip(shape).background(SettingsColors.group).border(2.dp, SettingsColors.groupLine, shape).padding(horizontal = 18.dp, vertical = 14.dp))
}

/** A row of minute choices; the chosen one has a gold ring, the focused one the gold focus. 0 reads "Off". */
@Composable
private fun Chips(values: List<Int>, current: Int, tr: Translator, first: Boolean, onPick: (Int) -> Unit) {
    val start = if (first) rememberInitialFocus() else null
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        values.forEach { v ->
            var focused by remember { mutableStateOf(false) }
            val selected = v == current
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.widthIn(min = 76.dp).clip(shape)
                    .background(if (focused) SettingsColors.focus else Color(0x14FFFFFF))
                    .border(2.dp, if (focused) NidaColors.gold else if (selected) Color(0x66D9B25F) else Color.Transparent, shape)
                    .then(if (selected && start != null) Modifier.focusRequester(start) else Modifier)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(interactionSource = null, indication = null) { onPick(v) }
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (v == 0) tr.t("state.off") else "$v", color = if (selected) NidaColors.gold else NidaColors.text,
                    fontSize = 17.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** A choice card as in the first setup, with the switch on the right. */
@Composable
private fun ToggleCard(icon: SettingsIcon, tint: Color, title: String, body: String, on: Boolean, first: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val start = if (first) rememberInitialFocus() else null
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (focused) SettingsColors.focus else SettingsColors.group)
            .border(2.dp, if (focused) NidaColors.gold else SettingsColors.groupLine, shape)
            .then(start?.let { Modifier.focusRequester(it) } ?: Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(title, color = NidaColors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(body, color = NidaColors.muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
        Toggle(on)
    }
}

/** "At 05:35 the reminder comes; imsak is at 06:05", from today's or tomorrow's imsak; null without imsak or when off. */
private fun imsakAt(state: UiState, tr: Translator, minutes: Int): Pair<String, String>? {
    if (minutes == 0) return null
    val imsak = state.tomorrow?.imsak ?: state.today?.imsak ?: return null
    val f = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(tr.locale)
    return imsak.minusMinutes(minutes.toLong()).format(f) to imsak.format(f)
}
