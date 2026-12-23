package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.clickable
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
import nl.majikan.nidaconnect.tv.BuildConfig
import nl.majikan.nidaconnect.tv.data.Connection
import nl.majikan.nidaconnect.tv.domain.SuhoorSound
import nl.majikan.nidaconnect.tv.domain.AppLanguage
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.CardPermission
import nl.majikan.nidaconnect.tv.domain.WakeTestResult
import nl.majikan.nidaconnect.tv.wake.TvBrand
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.SoundKind
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot
import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.AlertPreview
import nl.majikan.nidaconnect.tv.domain.ScreensaverStyle
import nl.majikan.nidaconnect.tv.domain.SoundSettings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

/**
 * Opened with OK on the dashboard. The same groups as the Mac and Windows settings (source, display, alerts,
 * general), two columns of rows, and on the right an explanation of the row in focus.
 */
@Composable
fun SettingsScreen(state: UiState, tr: Translator, vm: MainViewModel, onForget: () -> Unit, permissionCommand: String, onOpenPermission: () -> Unit, onTestAlert: (AlertKind) -> Unit, screensaver: ScreensaverSystem) {
    // A new language redraws the screen; the focus then stays on the language row instead of jumping to the top.
    val first = rememberInitialFocus(enabled = !state.focusLanguage && !state.focusBackground && !state.focusScreensaver && !state.focusLive)
    val liveRow = rememberInitialFocus(enabled = state.focusLive)
    val screensaverRow = rememberInitialFocus(enabled = state.focusScreensaver)
    val languageRow = rememberInitialFocus(enabled = state.focusLanguage)
    val backgroundRow = rememberInitialFocus(enabled = state.focusBackground)
    var detail by remember { mutableStateOf<RowDetail?>(null) }
    val show: (RowDetail) -> Unit = { detail = it }
    val standalone = state.settings.source == PrayerSource.STANDALONE
    val sa = state.settings.standalone
    val fromNida = tr.t("tv.settings.fromNida")

    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 34.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(tr.t("tv.settings.title"), color = NidaColors.gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(16.dp))
                Text(tr.t(if (standalone) "source.standalone" else "source.homeAssistant"), color = NidaColors.muted, fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.weight(1f)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Column {
                        // Source
                        SettingsGroup(tr.t("settings.sourceGroup")) {
                            val sourceName = tr.t(if (standalone) "source.standalone" else "source.homeAssistant")
                            SettingsRow(
                                if (standalone) SettingsIcon.PIN else SettingsIcon.HOUSE, if (standalone) SettingsColors.green else SettingsColors.blue,
                                tr.t("settings.source"),
                                RowDetail(if (standalone) SettingsIcon.PIN else SettingsIcon.HOUSE, if (standalone) SettingsColors.green else SettingsColors.blue,
                                    tr.t("settings.source"), sourceName, tr.t(if (standalone) "tv.settings.source.standalone.body" else "tv.settings.source.ha.body")),
                                show, Modifier.focusRequester(first), onClick = { vm.show(Screen.SOURCE) },
                            ) { Pill(tr.t("action.change")) }
                            SettingsDivider()
                            if (standalone) {
                                val place = sa.place?.name ?: ""
                                SettingsRow(SettingsIcon.SEARCH, SettingsColors.green, tr.t("tv.settings.place"),
                                    RowDetail(SettingsIcon.SEARCH, SettingsColors.green, tr.t("tv.settings.place"), place, tr.t("tv.settings.place.body")),
                                    show, onClick = { vm.show(Screen.PLACE) }) { ValueText(place.substringBefore(",").ifEmpty { place }) }
                                SettingsDivider()
                                val method = tr.t("method.${sa.method}")
                                SettingsRow(SettingsIcon.CALC, SettingsColors.teal, tr.t("tv.settings.method"),
                                    RowDetail(SettingsIcon.CALC, SettingsColors.teal, tr.t("tv.settings.method"), method, tr.t("tv.settings.method.body")),
                                    show, onClick = { vm.stepMethod(1) }, onStep = vm::stepMethod) { focused -> StepValue(method, focused) }
                            } else {
                                val server = state.signedInTo?.let(::hostOf) ?: ""
                                val connected = state.ha.connection == Connection.CONNECTED
                                SettingsRow(SettingsIcon.SERVER, SettingsColors.blue, tr.t("settings.server"),
                                    RowDetail(SettingsIcon.SERVER, SettingsColors.blue, tr.t("settings.server"), tr.t(connectionKey(state)),
                                        tr.t("tv.settings.server.body", server)),
                                    show) {
                                    StatusDot(if (connected) SettingsColors.green else if (state.ha.connection == Connection.CONNECTING) NidaColors.gold else NidaColors.red)
                                    ValueText(server)
                                }
                            }
                        }
                        // Display
                        SettingsGroup(tr.t("tv.settings.display")) {
                            val language = if (standalone) {
                                if (sa.language == AppLanguage.AUTO) tr.t("tv.settings.language.auto") else tr.t(languageName(sa.language))
                            } else {
                                state.language?.let { tr.t(languageName(it)) } ?: tr.t("tv.settings.language.auto")
                            }
                            SettingsRow(SettingsIcon.GLOBE, SettingsColors.green, tr.t("tv.settings.language"),
                                RowDetail(SettingsIcon.GLOBE, SettingsColors.green, tr.t("tv.settings.language"), language,
                                    tr.t(if (standalone) "tv.settings.language.body" else "tv.settings.language.ha.body")),
                                show, Modifier.focusRequester(languageRow),
                                onClick = if (standalone) ({ vm.stepLanguage(1) }) else null,
                                onStep = if (standalone) vm::stepLanguage else null,
                            ) { focused -> if (standalone) StepValue(language, focused) else { ValueText(language); NidaTag(fromNida) } }
                            SettingsDivider()
                            val bg = state.settings.backgrounds
                            fun name(id: String?) = when {
                                id == null -> tr.t("tv.settings.background.standard")
                                id.startsWith(nl.majikan.nidaconnect.tv.data.OwnPhotos.PREFIX) -> tr.t("tv.settings.background.own")
                                else -> vm.backgroundInfo(id)?.label ?: id
                            }
                            val bgValue = tr.t("tv.settings.background.value", name(bg.day), name(bg.evening))
                            SettingsRow(SettingsIcon.PICTURE, SettingsColors.purple, tr.t("tv.settings.background"),
                                RowDetail(SettingsIcon.PICTURE, SettingsColors.purple, tr.t("tv.settings.background"), tr.t("tv.settings.background.choose"),
                                    tr.t("tv.settings.background.body", tr.t("app.name")),
                                    previews = listOf(
                                        Preview(tr.t("tv.settings.background.day"), vm.backgroundThumb(bg.day), standardPicture(BackgroundSlot.DAY)),
                                        Preview(tr.t("tv.settings.background.evening"), vm.backgroundThumb(bg.evening), standardPicture(BackgroundSlot.EVENING)))),
                                show, Modifier.focusRequester(backgroundRow), onClick = { vm.show(Screen.BACKGROUNDS) },
                            ) { ValueText(bgValue) }
                            SettingsDivider()
                            val dim = "${bg.dim}%"
                            SettingsRow(SettingsIcon.SUN, SettingsColors.purple, tr.t("tv.settings.background.dim"),
                                RowDetail(SettingsIcon.SUN, SettingsColors.purple, tr.t("tv.settings.background.dim"), dim, tr.t("tv.settings.background.dim.body")),
                                show, onClick = { vm.stepBackgroundDim(1) }, onStep = vm::stepBackgroundDim,
                            ) { focused -> StepValue(dim, focused) }
                            SettingsDivider()
                            // The screensaver: chosen in the TV's own settings; the style here.
                            var noPage by remember { mutableStateOf(false) }
                            val chosen = screensaver.chosen()
                            val status = when { noPage -> tr.t("tv.settings.screensaver.noPage"); chosen == true -> tr.t("tv.settings.screensaver.on")
                                chosen == false -> tr.t("tv.settings.screensaver.off"); else -> "" }
                            SettingsRow(SettingsIcon.TV, SettingsColors.blue, tr.t("tv.settings.screensaver"),
                                RowDetail(SettingsIcon.TV, SettingsColors.blue, tr.t("tv.settings.screensaver"), status,
                                    if (noPage) tr.t("tv.settings.screensaver.adb", tr.t("app.name"), screensaver.adbCommand)
                                    else tr.t("tv.settings.screensaver.body", tr.t("app.name"))),
                                show, onClick = { noPage = !screensaver.open() },
                            ) { Pill(tr.t("tv.settings.screensaver.open")) }
                            SettingsDivider()
                            val styleName = tr.t(if (state.settings.screensaver == ScreensaverStyle.FULL) "tv.settings.screensaver.full" else "tv.settings.screensaver.nextOnly")
                            SettingsRow(SettingsIcon.TV, SettingsColors.blue, tr.t("tv.settings.screensaver.style"),
                                RowDetail(SettingsIcon.TV, SettingsColors.blue, tr.t("tv.settings.screensaver.style"), styleName,
                                    tr.t("tv.settings.screensaver.style.body") + "\n\n" + tr.t("tv.settings.screensaver.preview")),
                                show, Modifier.focusRequester(screensaverRow), onClick = { vm.show(Screen.SCREENSAVER_PREVIEW) }, onStep = vm::stepScreensaver,
                            ) { focused -> StepValue(styleName, focused) }
                            SettingsDivider()
                            val days = tr.t("tv.settings.ramadanCountdown.days", state.ramadanCountdownDays)
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.ramadanCountdown"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.ramadanCountdown"), days,
                                    if (standalone) tr.t("tv.settings.ramadanCountdown.body") else tr.t("tv.settings.ramadanCountdown.ha.body", state.ramadanCountdownDays)),
                                show,
                                onClick = if (standalone) ({ vm.stepRamadanCountdown(1) }) else null,
                                onStep = if (standalone) vm::stepRamadanCountdown else null,
                            ) { focused -> if (standalone) StepValue(days, focused) else { ValueText(days); NidaTag(fromNida) } }
                        }
                    }
                    Column {
                        // Live recitation on the dashboard, sound only; off by default.
                        SettingsGroup(tr.t("tv.settings.live")) { LiveRows(state, tr, vm, show, Modifier.focusRequester(liveRow)) }
                    }
                    Column {
                        // Ramadan: the TV's own choices, all year, with a look at the Ramadan screen.
                        SettingsGroup(tr.t("tv.settings.ramadan")) {
                            val r = state.settings.ramadan
                            val suhoor = if (r.suhoorMinutes == 0) tr.t("state.off") else tr.t("tv.screensaver.minutes", r.suhoorMinutes)
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.suhoor"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.suhoor"), suhoor, tr.t("tv.settings.suhoor.body")),
                                show, onClick = { vm.stepSuhoor(1) }, onStep = vm::stepSuhoor,
                            ) { focused -> StepValue(suhoor, focused) }
                            SettingsDivider()
                            SuhoorSoundRow(state, tr, vm, show)
                            SettingsDivider()
                            TarhimRows(state, tr, vm, show)
                            SettingsDivider()
                            // Waking the TV for suhoor. With Home Assistant set up for it, HA sends a Wake-on-LAN (works on
                            // every TV with Wake-on-LAN). Otherwise the TV's own alarm, where the TV lets an app turn it on;
                            // the self-test below tells whether this one does.
                            val haWake = state.ha.tvWakeMinutes.takeIf { state.settings.source == PrayerSource.HOME_ASSISTANT }
                            if (haWake != null) {
                                val wakeValue = if (haWake == 0) tr.t("state.off") else tr.t("tv.screensaver.minutes", haWake)
                                SettingsRow(SettingsIcon.TV, SettingsColors.gold, tr.t("tv.settings.tvWake"),
                                    RowDetail(SettingsIcon.TV, SettingsColors.gold, tr.t("tv.settings.tvWake"), wakeValue, tr.t("tv.settings.tvWake.body")),
                                    show, onClick = { vm.stepTvWake(1) }, onStep = vm::stepTvWake,
                                ) { focused -> StepValue(wakeValue, focused) }
                            } else {
                                val own = r.tvWakeMinutes
                                val ownValue = if (own == 0) tr.t("state.off") else tr.t("tv.screensaver.minutes", own)
                                val testKey = "tv.settings.tvWakeTest." + when (state.wakeTest) {
                                    WakeTestResult.NOT_TESTED -> "notTested"
                                    WakeTestResult.RUNNING -> "running"
                                    WakeTestResult.WORKS -> "works"
                                    WakeTestResult.FAILED -> "failed"
                                    WakeTestResult.SCREEN_WAS_ON -> "screenOn"
                                }
                                val ownBody = tr.t("tv.settings.tvWake.own.body") + "\n\n" + tr.t(testKey + ".body") +
                                    (if (state.wakeTest == WakeTestResult.FAILED) "\n\n" + tr.t("tv.settings.tvWake.failedHa") else "")
                                SettingsRow(SettingsIcon.TV, SettingsColors.gold, tr.t("tv.settings.tvWake"),
                                    RowDetail(SettingsIcon.TV, SettingsColors.gold, tr.t("tv.settings.tvWake"), ownValue, ownBody),
                                    show, onClick = { vm.stepOwnTvWake(1) }, onStep = vm::stepOwnTvWake,
                                ) { focused -> StepValue(ownValue, focused) }
                                SettingsDivider()
                                val testValue = tr.t(testKey)
                                SettingsRow(SettingsIcon.TV, SettingsColors.gold, tr.t("tv.settings.tvWakeTest"),
                                    RowDetail(SettingsIcon.TV, SettingsColors.gold, tr.t("tv.settings.tvWakeTest"), testValue,
                                        tr.t("tv.settings.tvWakeTest.body", WakeTestResult.TEST_DELAY_SECONDS / 60) + "\n\n" + tr.t(TvBrand.hintKey())),
                                    show, onClick = vm::startWakeTest,
                                ) { Text(testValue, color = when (state.wakeTest) {
                                        WakeTestResult.WORKS -> SettingsColors.green
                                        WakeTestResult.FAILED -> NidaColors.red
                                        else -> SettingsColors.faint
                                    }, fontSize = 14.sp) }
                            }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.imsakAlert"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.imsakAlert"), onOff(tr, r.imsakAlert), tr.t("tv.settings.imsakAlert.body")),
                                show, onClick = vm::toggleImsakAlert) { Toggle(r.imsakAlert) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.iftarCard"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.iftarCard"), onOff(tr, r.iftarCard), tr.t("tv.settings.iftarCard.body")),
                                show, onClick = vm::toggleIftarCard) { Toggle(r.iftarCard) }
                            SettingsDivider()
                            val times = tr.t(if (r.showTimes) "tv.settings.ramadanTimes.show" else "tv.settings.ramadanTimes.hide")
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.ramadanTimes"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.ramadanTimes"), times, tr.t("tv.settings.ramadanTimes.body")),
                                show, onClick = vm::toggleRamadanTimes, onStep = { vm.toggleRamadanTimes() },
                            ) { focused -> StepValue(times, focused) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.ramadan.duaOfDay"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.ramadan.duaOfDay"), onOff(tr, r.dua), tr.t("tv.settings.dua.body")),
                                show, onClick = vm::toggleDua) { Toggle(r.dua) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.qadr"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.qadr"), onOff(tr, r.qadr), tr.t("tv.settings.qadr.body")),
                                show, onClick = vm::toggleQadr) { Toggle(r.qadr) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.ramadanSetup.title"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.ramadanSetup.title"), "", tr.t("tv.ramadanSetup.row.body")),
                                show, onClick = vm::openRamadanSetup) { Pill(tr.t("tv.ramadanSetup.row.open")) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.ramadanPreview"),
                                RowDetail(SettingsIcon.MOON, SettingsColors.gold, tr.t("tv.settings.ramadanPreview"), "", tr.t("tv.settings.ramadanPreview.body")),
                                show, onClick = vm::previewRamadan) { Pill(tr.t("tv.settings.ramadanPreview.open")) }
                        }
                    }
                    Column {
                        // Alerts
                        SettingsGroup(tr.t("settings.notifications")) {
                            SettingsRow(SettingsIcon.BELL, SettingsColors.orange, tr.t("tv.settings.cards"),
                                RowDetail(SettingsIcon.BELL, SettingsColors.orange, tr.t("tv.settings.cards"), onOff(tr, state.alertsEnabled), tr.t("tv.settings.alerts.body")),
                                show, onClick = vm::toggleAlerts) { Toggle(state.alertsEnabled) }
                            if (state.alertsEnabled && state.cardPermission.noScreen) {
                                SettingsDivider()
                                SettingsRow(SettingsIcon.SHIELD, SettingsColors.orange, tr.t("tv.settings.permission"),
                                    RowDetail(SettingsIcon.SHIELD, SettingsColors.orange, tr.t("tv.settings.permission"), tr.t("tv.settings.permission.noScreen"),
                                        tr.t(state.cardPermission.noScreenText(), tr.t("app.name")), command = permissionCommand),
                                    show) { ValueText(tr.t("tv.settings.permission.noScreen")) }
                            }
                            if (state.alertsEnabled && state.cardPermission == CardPermission.ASK) {
                                SettingsDivider()
                                SettingsRow(SettingsIcon.SHIELD, SettingsColors.orange, tr.t("tv.settings.permission"),
                                    RowDetail(SettingsIcon.SHIELD, SettingsColors.orange, tr.t("tv.settings.permission"), "",
                                        tr.t("tv.settings.alerts.noPermission", tr.t("app.name"))),
                                    show, onClick = onOpenPermission) { Pill(tr.t("action.open")) }
                            }
                            SettingsDivider()
                            // A sample notification: drawn in the panel, and with OK shown for real, as over other apps.
                            val canTest = state.alertsEnabled && state.cardPermission.showsCards
                            val inRamadan = state.today?.hijri?.isRamadan == true
                            val previewKind = AlertPreview.shown(state.previewAlert, inRamadan)
                            val sample = remember(previewKind, state.today, vm.preAdhan) {
                                val now = java.time.ZonedDateTime.now()
                                val next = state.today?.times?.entries?.filter { it.value.isAfter(now) }?.minByOrNull { it.value }
                                val p = vm.preAdhan
                                AlertPreview.sample(previewKind, now, next?.key, next?.value, p.firstMinutes.takeIf { it > 0 } ?: p.secondMinutes.coerceAtLeast(1), state.settings.ramadan.suhoorMinutes)
                            }
                            val texts = remember(tr) { nl.majikan.nidaconnect.tv.alerts.AlertTexts(tr) }
                            val card = if (sample.kind == AlertKind.PRAYER) texts.adhan(sample).let { it.title to it.subtitle }
                                else texts.content(sample).let { it.title to it.body }
                            fun kindName(k: AlertKind) = tr.t(when (k) { AlertKind.PRE_ADHAN -> "tv.settings.test.preAdhan"; AlertKind.IMSAK -> "tv.settings.test.imsak"; AlertKind.SUHOOR -> "tv.settings.test.suhoor"; AlertKind.TARHIM -> "tv.settings.tarhim"; else -> "tv.settings.test.adhan" })
                            SettingsRow(SettingsIcon.BELL_DOT, SettingsColors.orange, tr.t("tv.settings.test"),
                                RowDetail(SettingsIcon.BELL_DOT, SettingsColors.orange, tr.t("tv.settings.test"),
                                    if (canTest) tr.t("tv.settings.test.ok") else "",
                                    tr.t(if (canTest) "tv.settings.test.body" else "tv.settings.test.off"),
                                    card = card, choices = AlertPreview.kinds(inRamadan).map { kindName(it) to (it == previewKind) }),
                                show, onClick = { if (canTest) onTestAlert(previewKind) }, onStep = vm::stepPreviewAlert, dimmed = !canTest,
                            ) { focused -> StepValue(kindName(previewKind), focused) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.PAUSE, SettingsColors.pink, tr.t("tv.settings.pauseVideo"),
                                RowDetail(SettingsIcon.PAUSE, SettingsColors.pink, tr.t("tv.settings.pauseVideo"), onOff(tr, state.alertsPausePlayback),
                                    tr.t("tv.settings.pauseVideo.body")),
                                show, onClick = vm::togglePausePlayback, dimmed = !state.alertsEnabled) { Toggle(state.alertsPausePlayback && state.alertsEnabled) }
                            if (standalone) PreAdhanRows(state, tr, vm, show) else {
                                SettingsDivider()
                                val p = vm.preAdhan
                                val minutes = if (p.secondEffective > 0) tr.t("tv.settings.minutesPair", p.firstMinutes, p.secondEffective)
                                    else tr.t("settings.minutes", p.firstMinutes)
                                SettingsRow(SettingsIcon.BELL_DOT, SettingsColors.red, tr.t("tv.settings.preAdhan"),
                                    RowDetail(SettingsIcon.BELL_DOT, SettingsColors.red, tr.t("tv.settings.preAdhan"), minutes, tr.t("tv.settings.preAdhan.ha.body")),
                                    show) { ValueText(minutes); NidaTag(fromNida) }
                            }
                        }
                        if (standalone) {
                            LaunchedEffect(Unit) { vm.loadLibrary() }
                            SettingsGroup(tr.t("settings.sound")) { SoundRows(state, tr, vm, show = show) }
                        }
                        // General
                        SettingsGroup(tr.t("settings.general")) {
                            state.signedInTo?.let { server ->
                                val host = hostOf(server)
                                val title = tr.t(if (standalone) "tv.settings.haKept" else "tv.settings.forget")
                                SettingsRow(if (standalone) SettingsIcon.SERVER else SettingsIcon.LINK, if (standalone) SettingsColors.blue else SettingsColors.red, title,
                                    RowDetail(if (standalone) SettingsIcon.SERVER else SettingsIcon.LINK, if (standalone) SettingsColors.blue else SettingsColors.red, title, host,
                                        tr.t(if (standalone) "tv.settings.haKept.body" else "tv.settings.forget.body", host)),
                                    show, onClick = onForget) { if (standalone) ValueText(host); Pill(tr.t("action.forget"), danger = true) }
                                SettingsDivider()
                            }
                            SettingsRow(SettingsIcon.WAND, SettingsColors.purple, tr.t("settings.runSetup"),
                                RowDetail(SettingsIcon.WAND, SettingsColors.purple, tr.t("settings.runSetup"), "", tr.t("tv.settings.runSetup.body")),
                                show, onClick = vm::runSetup) { Pill(tr.t("action.open")) }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.HEART, SettingsColors.gold, tr.t("donate.button"),
                                RowDetail(SettingsIcon.HEART, SettingsColors.gold, tr.t("donate.button"), "", tr.t("tv.settings.donate.body"), qr = BuildConfig.DONATE_URL),
                                show) { Pill("QR") }
                            SettingsDivider()
                            SettingsRow(SettingsIcon.MAIL, SettingsColors.teal, tr.t("donate.contact"),
                                RowDetail(SettingsIcon.MAIL, SettingsColors.teal, tr.t("donate.contact"), "", tr.t("tv.settings.contact.body"), qr = BuildConfig.CONTACT_URL),
                                show) { Pill("QR") }
                        }
                    }
                }
                Spacer(Modifier.width(24.dp))
                DetailPanel(detail, Modifier.width(300.dp).heightIn(min = 300.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                // The version can take the focus: 7 times OK opens the hidden test menu.
                var versionFocused by remember { mutableStateOf(false) }
                Text(branded(tr.t("app.name") + " · " + tr.t("tv.settings.version", BuildConfig.VERSION_NAME) +
                        if (state.settings.testScene != nl.majikan.nidaconnect.tv.domain.TestScene.OFF) " · " + tr.t("tv.test.on") else ""),
                    color = if (versionFocused) NidaColors.gold else SettingsColors.faint, fontSize = 13.sp,
                    modifier = Modifier.onFocusChanged { versionFocused = it.isFocused }
                        .clickable(interactionSource = null, indication = null) { vm.tapVersion() })
                Spacer(Modifier.weight(1f))
                Text(tr.t("tv.settings.closeHint"), color = SettingsColors.faint, fontSize = 13.sp)
            }
        }
    }
}

/**
 * Standalone: whether the TV plays the adhan and the jingle, which sounds from the Nida library and how loud.
 * Left and right change a sound, OK plays it (again to stop).
 */
@Composable
fun SoundRows(state: UiState, tr: Translator, vm: MainViewModel, first: Modifier = Modifier, show: (RowDetail) -> Unit) {
    val s = state.settings.standalone.sound
    val lib = state.library
    fun label(id: String): String = when {
        id == SoundSettings.LANGUAGE_JINGLE -> tr.t("sound.languageJingle")
        else -> lib.sounds.firstOrNull { it.id == id }?.label ?: id
    }
    val playBody = if (lib.failed) tr.t("library.failed") else tr.t("tv.settings.sound.play.body")
    SettingsRow(SettingsIcon.SPEAKER, SettingsColors.teal, tr.t("tv.settings.sound.play"),
        RowDetail(SettingsIcon.SPEAKER, SettingsColors.teal, tr.t("tv.settings.sound.play"), onOff(tr, s.play), playBody),
        show, first, onClick = vm::toggleSound) { Toggle(s.play) }
    data class Choice(val kind: SoundKind, val icon: SettingsIcon, val key: String, val id: String, val step: (Int) -> Unit)
    val choices = listOf(
        Choice(SoundKind.FAJR, SettingsIcon.SUN, "sound.fajr_adhan", s.fajrAdhan, vm::stepFajrAdhan),
        Choice(SoundKind.DAY, SettingsIcon.MUSIC, "sound.adhan", s.adhan, vm::stepAdhan),
        Choice(SoundKind.JINGLE, SettingsIcon.BELL, "sound.pre_adhan_jingle", s.jingle, vm::stepJingle),
    )
    for (c in choices) {
        SettingsDivider()
        val playing = state.previewing == c.kind
        val busy = s.idFor(c.kind, tr.language) in lib.downloading
        val broken = s.idFor(c.kind, tr.language) in lib.brokenIds
        val name = label(c.id)
        SettingsRow(c.icon, SettingsColors.teal, tr.t(c.key),
            RowDetail(c.icon, SettingsColors.teal, tr.t(c.key), name,
                if (broken) tr.t("library.downloadFailed") else tr.t("tv.settings.sound.choice.body")),
            show, onClick = { vm.preview(c.kind) }, onStep = c.step, dimmed = !s.play) { focused ->
            StepValue(name, focused)
            Text(if (busy) "…" else if (playing) "■" else "▶", color = if (playing) NidaColors.gold else SettingsColors.faint, fontSize = 14.sp)
        }
    }
    SettingsDivider()
    val volume = "${s.volume}%"
    SettingsRow(SettingsIcon.VOLUME, SettingsColors.teal, tr.t("settings.volume"),
        RowDetail(SettingsIcon.VOLUME, SettingsColors.teal, tr.t("settings.volume"), volume, tr.t("tv.settings.sound.volume.body")),
        show, onClick = { vm.preview(SoundKind.JINGLE) }, onStep = vm::stepVolume, dimmed = !s.play) { focused -> StepValue(volume, focused) }
}

/**
 * Standalone: the two pre-adhans and the prayers they apply to, as on the Mac and Windows. Left and right change
 * the minutes; on the prayer row they pick a prayer, and OK turns it on or off.
 */
@Composable
fun PreAdhanRows(state: UiState, tr: Translator, vm: MainViewModel, show: (RowDetail) -> Unit) {
    val p = state.settings.standalone.preAdhan
    val first = if (p.firstMinutes > 0) tr.t("settings.minutes", p.firstMinutes) else tr.t("state.off")
    SettingsDivider()
    SettingsRow(SettingsIcon.BELL, SettingsColors.orange, tr.t("settings.preAdhan1"),
        RowDetail(SettingsIcon.BELL, SettingsColors.orange, tr.t("settings.preAdhan1"), first, tr.t("tv.settings.preAdhan1.body")),
        show, onClick = { vm.stepFirstPreAdhan(1) }, onStep = vm::stepFirstPreAdhan) { focused -> StepValue(first, focused) }
    SettingsDivider()
    val second = if (p.secondEnabled) tr.t("settings.minutes", p.secondMinutes) else tr.t("state.off")
    SettingsRow(SettingsIcon.BELL_DOT, SettingsColors.red, tr.t("settings.preAdhan2"),
        RowDetail(SettingsIcon.BELL_DOT, SettingsColors.red, tr.t("settings.preAdhan2"), second, tr.t("tv.settings.preAdhan2.body")),
        show, onClick = vm::toggleSecondPreAdhan, onStep = { if (p.secondEnabled) vm.stepSecondPreAdhan(it) }) { focused ->
        if (p.secondEnabled) StepValue(tr.t("settings.minutes", p.secondMinutes), focused)
        Toggle(p.secondEnabled)
    }
    SettingsDivider()
    var cursor by remember { mutableStateOf(0) }
    val prayers = Prayer.entries
    val on = prayers.filter(p::appliesTo).joinToString(" · ") { tr.t(it.stringKey) }.ifEmpty { tr.t("state.off") }
    SettingsRow(SettingsIcon.LIST, SettingsColors.gray, tr.t("settings.preAdhanPerPrayer"),
        RowDetail(SettingsIcon.LIST, SettingsColors.gray, tr.t("settings.preAdhanPerPrayer"), on, tr.t("tv.settings.preAdhanPerPrayer.body")),
        show, onClick = { vm.togglePreAdhanPrayer(prayers[cursor]) },
        onStep = { cursor = (cursor + it).coerceIn(0, prayers.lastIndex) }) { focused ->
        prayers.forEachIndexed { i, prayer ->
            val active = p.appliesTo(prayer)
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (active) NidaColors.green.copy(alpha = 0.55f) else Color(0x14FFFFFF))
                    .border(2.dp, if (focused && i == cursor) NidaColors.gold else Color.Transparent, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(tr.t(prayer.stringKey).take(1), color = if (active) NidaColors.text else SettingsColors.faint, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

private fun onOff(tr: Translator, on: Boolean) = tr.t(if (on) "state.on" else "state.off")

/** "ha.local" from "http://ha.local:8123"; the address itself when it has no host. */
fun hostOf(server: String): String = runCatching { java.net.URI(server).host }.getOrNull() ?: server


/**
 * Tarhim: the chant before the Fajr adhan in some countries. How many minutes before Fajr (off by default), and which
 * sound from the Nida library; until the library has tarhim sounds, the card shows without one.
 */
/** The name of a suhoor sound choice ([SuhoorSound]). */
fun suhoorSoundName(id: String, state: UiState, tr: Translator): String = when (id) {
    SuhoorSound.NONE -> tr.t("tv.settings.suhoorSound.none")
    else -> state.library.sounds.firstOrNull { it.id == id }?.label ?: id
}

/** The sound of the suhoor reminder: left and right choose, OK plays it (again to stop). */
@Composable
fun SuhoorSoundRow(state: UiState, tr: Translator, vm: MainViewModel, show: (RowDetail) -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadLibrary() }
    val r = state.settings.ramadan
    val current = SuhoorSound.current(r.suhoorSound, state.library.sounds)
    val name = suhoorSoundName(current, state, tr)
    val playing = state.previewing == SoundKind.SUHOOR
    SettingsRow(SettingsIcon.MUSIC, SettingsColors.gold, tr.t("tv.settings.suhoorSound"),
        RowDetail(SettingsIcon.MUSIC, SettingsColors.gold, tr.t("tv.settings.suhoorSound"), name, tr.t("tv.settings.suhoorSound.body")),
        show, onClick = if (current != SuhoorSound.NONE) ({ vm.preview(SoundKind.SUHOOR) }) else null,
        onStep = vm::stepSuhoorSound, dimmed = r.suhoorMinutes == 0,
    ) { focused ->
        StepValue(name, focused)
        if (current != SuhoorSound.NONE) Text(if (playing) "■" else "▶", color = if (playing) NidaColors.gold else SettingsColors.faint, fontSize = 14.sp)
    }
}

@Composable
fun TarhimRows(state: UiState, tr: Translator, vm: MainViewModel, show: (RowDetail) -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadLibrary() }
    val r = state.settings.ramadan
    val value = if (r.tarhimMinutes == 0) tr.t("state.off") else tr.t("tv.settings.tarhim.minutes", r.tarhimMinutes)
    SettingsRow(SettingsIcon.MUSIC, SettingsColors.purple, tr.t("tv.settings.tarhim"),
        RowDetail(SettingsIcon.MUSIC, SettingsColors.purple, tr.t("tv.settings.tarhim"), value, tr.t("tv.ramadan.tarhim.about") + "\n\n" + tr.t("tv.settings.tarhim.body")),
        show, onClick = { vm.stepTarhim(1) }, onStep = vm::stepTarhim,
    ) { focused -> StepValue(value, focused) }
    SettingsDivider()
    val choices = vm.tarhimChoices()
    val chosen = r.tarhimSound?.takeIf { it in choices } ?: choices.firstOrNull()
    val name = chosen?.let { id -> state.library.sounds.firstOrNull { it.id == id }?.label ?: id } ?: tr.t("tv.settings.tarhimSound.none")
    val playing = state.previewing == SoundKind.TARHIM
    SettingsRow(SettingsIcon.MUSIC, SettingsColors.purple, tr.t("tv.settings.tarhimSound"),
        RowDetail(SettingsIcon.MUSIC, SettingsColors.purple, tr.t("tv.settings.tarhimSound"), name,
            tr.t(if (chosen == null) "tv.settings.tarhimSound.none.body" else "tv.settings.sound.choice.body")),
        show, onClick = if (chosen != null) ({ vm.preview(SoundKind.TARHIM) }) else null,
        onStep = if (chosen != null) vm::stepTarhimSound else null, dimmed = chosen == null || r.tarhimMinutes == 0,
    ) { focused ->
        if (chosen == null) Text(name, color = SettingsColors.faint, fontSize = 14.sp)
        else {
            StepValue(name, focused)
            Text(if (playing) "■" else "▶", color = if (playing) NidaColors.gold else SettingsColors.faint, fontSize = 14.sp)
        }
    }
}

/**
 * Live recitation: on or off (off by default), the station (Makkah or Madinah live, or a radio of one reciter, from
 * mp3quran.net), its volume, quiet under the small cards, and whether it plays on in the screensaver.
 */
@Composable
fun LiveRows(state: UiState, tr: Translator, vm: MainViewModel, show: (RowDetail) -> Unit, chooseRow: Modifier = Modifier) {
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadLiveStations() }
    val l = state.settings.live
    val off = !l.enabled
    SettingsRow(SettingsIcon.MUSIC, SettingsColors.green, tr.t("tv.settings.live.enabled"),
        RowDetail(SettingsIcon.MUSIC, SettingsColors.green, tr.t("tv.settings.live.enabled"), onOff(tr, l.enabled),
            tr.t("tv.settings.live.body") + "\n\n" + tr.t("tv.settings.live.keys")),
        show, onClick = vm::toggleLive) { Toggle(l.enabled) }
    SettingsDivider()
    SettingsRow(SettingsIcon.MUSIC, SettingsColors.green, tr.t("tv.settings.live.autoStart"),
        RowDetail(SettingsIcon.MUSIC, SettingsColors.green, tr.t("tv.settings.live.autoStart"), onOff(tr, l.autoStart), tr.t("tv.settings.live.autoStart.body")),
        show, onClick = vm::toggleLiveAutoStart, dimmed = off) { Toggle(l.autoStart) }
    SettingsDivider()
    val stationId = nl.majikan.nidaconnect.tv.domain.LiveStations.current(l.station, vm.liveRotation())
    val station = ellipsize(liveStationName(stationId, state.liveStations, tr), LIVE_NAME_CHARS)
    val stationBody = tr.t("tv.settings.live.station.body") +
        (if (state.liveStations.isEmpty()) "\n\n" + tr.t("tv.settings.live.station.loading") else "")
    SettingsRow(SettingsIcon.MOON, SettingsColors.green, tr.t("tv.settings.live.station"),
        RowDetail(SettingsIcon.MOON, SettingsColors.green, tr.t("tv.settings.live.station"), station, stationBody),
        show, onClick = { vm.stepLiveStation(1) }, onStep = vm::stepLiveStation, dimmed = off,
    ) { focused -> StepValue(station, focused) }
    SettingsDivider()
    // Which stations left and right (and rewind, fast-forward) switch between.
    val chosen = tr.t("tv.settings.live.choose.count", vm.liveSelection().count { id -> state.liveStations.any { it.id == id } })
    SettingsRow(SettingsIcon.LIST, SettingsColors.green, tr.t("tv.settings.live.choose"),
        RowDetail(SettingsIcon.LIST, SettingsColors.green, tr.t("tv.settings.live.choose"), chosen, tr.t("tv.settings.live.choose.body")),
        show, chooseRow, onClick = { vm.show(Screen.LIVE_STATIONS) }, dimmed = off,
    ) { ValueText(chosen) }
    SettingsDivider()
    val volume = "${l.volume}%"
    SettingsRow(SettingsIcon.VOLUME, SettingsColors.green, tr.t("tv.settings.live.volume"),
        RowDetail(SettingsIcon.VOLUME, SettingsColors.green, tr.t("tv.settings.live.volume"), volume, tr.t("tv.settings.live.volume.body")),
        show, onClick = { vm.stepLiveVolume(1) }, onStep = vm::stepLiveVolume, dimmed = off,
    ) { focused -> StepValue(volume, focused) }
    SettingsDivider()
    SettingsRow(SettingsIcon.PAUSE, SettingsColors.green, tr.t("tv.settings.live.pauseForCards"),
        RowDetail(SettingsIcon.PAUSE, SettingsColors.green, tr.t("tv.settings.live.pauseForCards"), onOff(tr, l.pauseForCards), tr.t("tv.settings.live.pauseForCards.body")),
        show, onClick = vm::toggleLivePauseForCards, dimmed = off) { Toggle(l.pauseForCards) }
    SettingsDivider()
    SettingsRow(SettingsIcon.TV, SettingsColors.green, tr.t("tv.settings.live.inScreensaver"),
        RowDetail(SettingsIcon.TV, SettingsColors.green, tr.t("tv.settings.live.inScreensaver"), onOff(tr, l.inScreensaver), tr.t("tv.settings.live.inScreensaver.body")),
        show, onClick = vm::toggleLiveInScreensaver, dimmed = off) { Toggle(l.inScreensaver) }
}
