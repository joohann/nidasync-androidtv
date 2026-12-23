package nl.majikan.nidaconnect.tv.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import nl.majikan.nidaconnect.tv.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.CardPermission


/** Requests focus one frame after the screen switch, when the target exists; earlier requests are lost. */
@Composable
internal fun rememberInitialFocus(enabled: Boolean = true): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (enabled) { withFrameNanos { }; runCatching { requester.requestFocus() } } }
    return requester
}

/**
 * One page of the setup, in the look of the Mac and Windows setup: a title and a line of explanation, the
 * content, and at the bottom Back, the dots of the steps and the main button. Outside the setup (a change from
 * the settings) the dots are left out.
 */
@Composable
private fun SetupPage(
    state: UiState, tr: Translator, vm: MainViewModel, title: String?, body: String?,
    next: Pair<String, () -> Unit>? = null, nextFocus: FocusRequester? = null, back: Boolean = true,
    centered: Boolean = false, content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(
            Modifier.align(Alignment.TopCenter).width(720.dp).fillMaxHeight().padding(top = 44.dp, bottom = 80.dp)
                // A long step (the permission block above the standalone rows) scrolls along with the focus.
                .then(if (centered) Modifier else Modifier.verticalScroll(rememberScrollState())),
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = if (centered) Arrangement.Center else Arrangement.Top,
        ) {
            if (title != null) {
                Text(title, color = NidaColors.text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start)
            }
            if (body != null) {
                Spacer(Modifier.height(8.dp))
                Text(branded(body), color = NidaColors.muted, fontSize = 15.sp, lineHeight = 21.sp,
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start)
            }
            Spacer(Modifier.height(if (body != null) 22.dp else 14.dp))
            content()
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 56.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { if (back) TvButton(tr.t("setup.back"), onClick = { vm.back() }) }
            if (state.setup) StepDots(state.setupSteps.indexOf(state.screen), state.setupSteps.size)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                next?.let { (label, action) ->
                    TvButton(label, onClick = action, primary = true, modifier = nextFocus?.let { Modifier.focusRequester(it) } ?: Modifier)
                }
            }
        }
    }
}

@Composable
private fun StepDots(current: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            Box(Modifier.size(if (i == current) 24.dp else 8.dp, 8.dp).clip(CircleShape)
                .background(if (i == current) NidaColors.gold else Color(0x33FFFFFF)))
        }
    }
}

/** First step: the Nida logo and what the app does. */
@Composable
fun WelcomeScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val start = rememberInitialFocus()
    SetupPage(state, tr, vm, null, null, next = tr.t("setup.start") to vm::setupNext, nextFocus = start,
        back = false, centered = true) {
        // The full logo, calligraphy and name (from ../branding/nidasync-full.svg, without its green square).
        Image(painterResource(R.drawable.nida_logo_full), contentDescription = tr.t("app.name"), modifier = Modifier.size(150.dp, 180.dp))
        Spacer(Modifier.height(22.dp))
        Text(branded(tr.t("setup.welcome.title", tr.t("app.name"))), color = NidaColors.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(tr.t("tv.setup.welcome.body"), color = NidaColors.muted, fontSize = 16.sp, lineHeight = 23.sp,
            textAlign = TextAlign.Center, modifier = Modifier.width(600.dp))
    }
}

/** Home Assistant or standalone, as on the Mac and Windows. */
@Composable
fun SourceScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val first = rememberInitialFocus()
    val current = state.setupSource ?: state.settings.source
    SetupPage(state, tr, vm, tr.t("setup.source.title"), tr.t("setup.source.body")) {
        Choice(SettingsIcon.HOUSE, SettingsColors.blue, tr.t("source.homeAssistant"), tr.t("source.homeAssistant.body"),
            selected = current == PrayerSource.HOME_ASSISTANT,
            modifier = if (current != PrayerSource.STANDALONE) Modifier.focusRequester(first) else Modifier) {
            vm.chooseSource(PrayerSource.HOME_ASSISTANT)
        }
        Spacer(Modifier.height(14.dp))
        Choice(SettingsIcon.PIN, SettingsColors.green, tr.t("source.standalone"), tr.t("source.standalone.body"),
            selected = current == PrayerSource.STANDALONE,
            modifier = if (current == PrayerSource.STANDALONE) Modifier.focusRequester(first) else Modifier) {
            vm.chooseSource(PrayerSource.STANDALONE)
        }
    }
}

/** Search a place by name and pick it (standalone). */
@Composable
fun PlaceScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    // In the setup, a place chosen before can simply be kept: the focus starts on it, not in the keyboard.
    val kept = state.settings.standalone.place?.takeIf { state.setup }
    val field = rememberInitialFocus(enabled = kept == null)
    val keptRow = rememberInitialFocus(enabled = kept != null)
    val search = state.search
    val firstResult = remember { FocusRequester() }
    // After a search the remote lands on the first result, not in the keyboard.
    LaunchedEffect(search.results) { if (search.results.isNotEmpty()) runCatching { firstResult.requestFocus() } }
    SetupPage(state, tr, vm, tr.t("setup.place.title"), tr.t("tv.setup.place.body"),
        next = kept?.let { tr.t("setup.next") to { vm.choosePlace(it) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvTextField(search.query, vm::setQuery, tr.t("place.searchPlaceholder"), ImeAction.Search, vm::search, Modifier.focusRequester(field))
            Spacer(Modifier.width(14.dp))
            TvButton(tr.t("place.search"), onClick = vm::search)
        }
        Spacer(Modifier.height(14.dp))
        when {
            search.searching -> Text(tr.t("settings.searching"), color = NidaColors.muted, fontSize = 15.sp)
            search.failed -> Text(tr.t("place.searchFailed"), color = NidaColors.red, fontSize = 15.sp)
            search.searched && search.results.isEmpty() -> Text(tr.t("place.noResults"), color = NidaColors.muted, fontSize = 15.sp)
        }
        val shown = if (search.results.isEmpty()) listOfNotNull(kept) else search.results
        if (shown.isNotEmpty()) {
            SettingsGroup(null) {
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    shown.forEachIndexed { i, place ->
                        if (i > 0) SettingsDivider()
                        SettingsRow(SettingsIcon.PIN, SettingsColors.green, place.name, null, {},
                            if (i == 0 && search.results.isNotEmpty()) Modifier.focusRequester(firstResult)
                                else if (place == kept) Modifier.focusRequester(keptRow) else Modifier,
                            onClick = { vm.choosePlace(place) }) { if (place == kept) Text("✓", color = NidaColors.gold, fontSize = 18.sp) }
                    }
                }
            }
        }
    }
}

/** Pick a Home Assistant found on the network, or enter its address. */
@Composable
fun ConnectScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val connect = state.connect
    val firstServer = remember { FocusRequester() }
    val field = rememberInitialFocus()
    LaunchedEffect(connect.servers.isNotEmpty()) { if (connect.servers.isNotEmpty()) runCatching { firstServer.requestFocus() } }
    SetupPage(state, tr, vm, tr.t("setup.connect.title"), tr.t("tv.connect.body")) {
        Text(tr.t("settings.discovered"), color = NidaColors.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        SettingsGroup(null) {
            if (connect.servers.isEmpty()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spinner(); Spacer(Modifier.width(12.dp))
                    Text(tr.t("settings.searching"), color = NidaColors.muted, fontSize = 15.sp)
                }
            }
            connect.servers.forEachIndexed { i, server ->
                if (i > 0) SettingsDivider()
                SettingsRow(SettingsIcon.SERVER, SettingsColors.blue, server.name, null, {},
                    if (i == 0) Modifier.focusRequester(firstServer) else Modifier, onClick = { vm.signIn(server.url) }) { ValueText(hostOf(server.url)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(tr.t("settings.manualAddress"), color = NidaColors.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvTextField(connect.manualAddress, vm::setAddress, tr.t("settings.serverPlaceholder"), ImeAction.Go, vm::connectManual,
                Modifier.focusRequester(field), KeyboardType.Uri)
            Spacer(Modifier.width(14.dp))
            TvButton(tr.t("action.connect"), onClick = vm::connectManual)
        }
        if (connect.invalidAddress) {
            Spacer(Modifier.height(8.dp))
            Text(tr.t("settings.invalidServer"), color = NidaColors.red, fontSize = 14.sp)
        }
    }
}

/** Shows the QR code with Home Assistant's login page; the phone does the signing in. */
@Composable
fun LoginScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val login = state.login
    val retry = rememberInitialFocus()
    SetupPage(state, tr, vm, tr.t("tv.login.title"), tr.t("tv.login.body")) {
        Row(horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(250.dp).clip(RoundedCornerShape(18.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                val url = login.url
                if (url != null) {
                    val qr = remember(url) { qrBitmap(url, 600) }
                    Image(qr.asImageBitmap(), contentDescription = null, modifier = Modifier.size(232.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                SettingsGroup(null) {
                    SettingsRow(SettingsIcon.SERVER, SettingsColors.blue, tr.t("settings.server"), null, {}) { ValueText(hostOf(login.server)) }
                }
                val error = login.errorKey
                if (error == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spinner(); Spacer(Modifier.width(12.dp))
                        Text(tr.t("tv.login.waiting"), color = NidaColors.gold, fontSize = 16.sp)
                    }
                } else {
                    Text(tr.t(error), color = NidaColors.red, fontSize = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    TvButton(tr.t("action.retry"), onClick = { vm.signIn(login.server) }, modifier = Modifier.focusRequester(retry))
                }
            }
        }
    }
}

/** How Nida announces itself while something else is on: cards, pausing video, and the permission it needs. */
@Composable
fun AlertsScreen(state: UiState, tr: Translator, vm: MainViewModel, permissionCommand: String, onOpenPermission: () -> Unit) {
    // Without the permission no notification can show at all, so asking for it comes first, at the top and in focus.
    val needsPermission = state.alertsEnabled && state.cardPermission == CardPermission.ASK
    // A TV without the screen for it: say so instead of a button that leads nowhere, and let the setup go on.
    val noScreen = state.alertsEnabled && state.cardPermission.noScreen
    val first = rememberInitialFocus(enabled = !needsPermission)
    val permission = rememberInitialFocus(enabled = needsPermission)
    // The permission given (back from the TV settings): the block goes and the focus moves to the first row.
    // The permission taken away while this step shows: the block comes and takes the focus.
    var before by remember { mutableStateOf(needsPermission) }
    LaunchedEffect(needsPermission) {
        if (before != needsPermission) {
            withFrameNanos { }
            runCatching { (if (needsPermission) permission else first).requestFocus() }
        }
        before = needsPermission
    }
    // The notice takes the room of the two explaining lines, so the title and every row stay in view.
    SetupPage(state, tr, vm, tr.t("setup.alerts.title"), tr.t("setup.alerts.body").takeUnless { noScreen }, next = tr.t("setup.next") to vm::setupNext) {
        if (needsPermission) {
            AttentionBlock(SettingsIcon.SHIELD, tr.t("tv.setup.permission.title"), tr.t("tv.setup.permission.body", tr.t("app.name")),
                tr.t("tv.setup.permission.button"), onOpenPermission, Modifier.focusRequester(permission))
        }
        if (noScreen) {
            NoticeBlock(SettingsIcon.SHIELD, tr.t("tv.setup.permission.noScreen.title"), tr.t(state.cardPermission.noScreenText(), tr.t("app.name")), permissionCommand)
        }
        SettingsGroup(null) {
            SettingsRow(SettingsIcon.BELL, SettingsColors.orange, tr.t("tv.settings.cards"), null, {}, Modifier.focusRequester(first),
                onClick = vm::toggleAlerts, dimmed = needsPermission) { Toggle(state.alertsEnabled) }
            SettingsDivider()
            SettingsRow(SettingsIcon.PAUSE, SettingsColors.pink, tr.t("tv.settings.pauseVideo"), null, {},
                onClick = vm::togglePausePlayback, dimmed = !state.alertsEnabled || needsPermission) { Toggle(state.alertsPausePlayback && state.alertsEnabled) }
            if (state.settings.source == PrayerSource.STANDALONE) PreAdhanRows(state, tr, vm) {}
        }
        if (!needsPermission && !noScreen) {
            Text(tr.t("tv.settings.alerts.body"), color = NidaColors.muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** Standalone: whether the TV plays the adhan, and which sounds from the Nida library. */
@Composable
fun SoundScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val first = rememberInitialFocus()
    LaunchedEffect(Unit) { vm.loadLibrary() }
    var detail by remember { mutableStateOf<RowDetail?>(null) }
    SetupPage(state, tr, vm, tr.t("tv.setup.sound.title"), tr.t("tv.setup.sound.body"), next = tr.t("setup.next") to vm::setupNext) {
        SettingsGroup(null) { SoundRows(state, tr, vm, Modifier.focusRequester(first)) { detail = it } }
        Text(detail?.body ?: "", color = NidaColors.muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

/** Last step: everything is set. */
@Composable
fun DoneScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val finish = rememberInitialFocus()
    SetupPage(state, tr, vm, null, null, next = tr.t("tv.setup.done.button") to vm::finishSetup, nextFocus = finish, centered = true) {
        GoldStar(Modifier.size(150.dp))
        Spacer(Modifier.height(14.dp))
        // "Alhamdulillah" with the Arabic above it; in Arabic itself the title already is the Arabic.
        val title = tr.t("tv.setup.done.title")
        val arabic = tr.t("tv.setup.done.arabic")
        if (arabic != title) Text(arabic, color = NidaColors.gold, fontSize = 26.sp)
        Text(title, color = NidaColors.text, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(branded(tr.t("tv.setup.done.body", tr.t("app.name"))), color = NidaColors.muted, fontSize = 16.sp, lineHeight = 23.sp,
            textAlign = TextAlign.Center, modifier = Modifier.width(600.dp))
    }
}

@Composable
private fun Spinner() {
    val angle by rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f,
        infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "angle")
    Box(Modifier.size(20.dp).graphicsLayer { rotationZ = angle }.border(3.dp, Brush.sweepGradient(listOf(Color.Transparent, NidaColors.gold)), CircleShape))
}

fun connectionKey(state: UiState): String = when (state.ha.connection) {
    nl.majikan.nidaconnect.tv.data.Connection.CONNECTING -> "connection.connecting"
    nl.majikan.nidaconnect.tv.data.Connection.CONNECTED -> "connection.connected"
    nl.majikan.nidaconnect.tv.data.Connection.UNREACHABLE -> "connection.unreachable"
    nl.majikan.nidaconnect.tv.data.Connection.AUTH_FAILED -> "login.error.rejected"
    nl.majikan.nidaconnect.tv.data.Connection.NIDA_NOT_FOUND -> "connection.nidaNotFound"
}

/** A choice card as on the Mac: coloured icon, title and explanation; gold ring for the focus and the current choice. */
@Composable
private fun Choice(icon: SettingsIcon, tint: Color, title: String, body: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) SettingsColors.focus else SettingsColors.group)
            .border(2.dp, if (focused) NidaColors.gold else if (selected) Color(0x66D9B25F) else SettingsColors.groupLine, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        IconTile(icon, tint, 44.dp)
        Column {
            Text(title, color = NidaColors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(branded(body), color = NidaColors.muted, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

/** A text field the D-pad can leave downwards or to the right, as on any TV form. */
@Composable
private fun TvTextField(
    value: String, onChange: (String) -> Unit, placeholder: String, action: ImeAction, onAction: () -> Unit,
    modifier: Modifier, keyboard: KeyboardType = KeyboardType.Text,
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(placeholder) },
        keyboardOptions = KeyboardOptions(imeAction = action, keyboardType = keyboard),
        keyboardActions = KeyboardActions(onAny = { onAction() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = NidaColors.text, unfocusedTextColor = NidaColors.text,
            focusedBorderColor = NidaColors.gold, unfocusedBorderColor = Color(0x33FFFFFF),
            focusedContainerColor = Color(0x14FFFFFF), unfocusedContainerColor = Color(0x0FFFFFFF),
            cursorColor = NidaColors.gold,
        ),
        modifier = modifier
            .width(420.dp)
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                    Key.DirectionRight -> focusManager.moveFocus(FocusDirection.Right)
                    Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                    else -> false
                }
            },
    )
}

/** A button for the remote: gold ring on focus; [primary] is the green main action of a page. */
@Composable
fun TvButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false, primary: Boolean = false, gold: Boolean = false) {
    // onFocusChanged sees the very first focus too; an interaction source starts listening too late for it.
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .then(if (wide) Modifier.fillMaxWidth() else Modifier.widthIn(min = 130.dp))
            .clip(shape)
            .then(if (gold) Modifier.background(GoldButton) else Modifier.background(if (primary) NidaColors.green else if (focused) SettingsColors.focus else Color(0x14FFFFFF)))
            .border(2.dp, if (focused) (if (gold) NidaColors.text else NidaColors.gold) else if (gold) Color(0xFFF3D58E) else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            // clickable is the focus target itself; a second focusable would swallow the first focus.
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (gold) Color(0xFF1D160A) else NidaColors.text, fontSize = 16.sp,
            fontWeight = if (gold) FontWeight.SemiBold else FontWeight.Medium)
    }
}

/** The gold of the main button on the luxe Ramadan welcome. */
private val GoldButton = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFE2BF6E), Color(0xFFB88A35)))

/** The key of a language's own name ("Nederlands"); resource names cannot hold the dash of "zh-Hans". */
internal fun languageName(code: String) = "language.native." + code.replace("-", "")
