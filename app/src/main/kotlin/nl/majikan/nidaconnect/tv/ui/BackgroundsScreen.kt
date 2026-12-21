package nl.majikan.nidaconnect.tv.ui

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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot

/**
 * The picker for the dashboard's backgrounds: a tab for the day and one for the evening, and the pictures of the
 * nidāsync library that fit, each with its title and, when there is one, the credit. OK chooses; the first tile is
 * the standard scene. Back returns to the settings.
 */
@Composable
fun BackgroundsScreen(state: UiState, tr: Translator, vm: MainViewModel, contactUrl: String) {
    LaunchedEffect(Unit) { vm.loadBackgrounds() }
    var slot by remember { mutableStateOf(BackgroundSlot.DAY) }
    val firstTab = rememberInitialFocus()
    val lib = state.backgroundLibrary
    val chosen = state.settings.backgrounds.of(slot)
    // "Send a photo": the contact page as a QR code, over the picker, until Back.
    var sending by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = sending) { sending = false }
    if (sending) return SendPhotoPanel(tr, contactUrl)

    // Long OK on an own photo: a menu to move or delete it. While moving, left and right shift it among the own photos.
    var menuFor by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var moving by remember { mutableStateOf<String?>(null) }
    var order by remember { mutableStateOf<List<String>?>(null) }
    var refocus by remember { mutableStateOf<String?>(null) }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    fun requester(id: String) = requesters.getOrPut(id) { FocusRequester() }
    androidx.activity.compose.BackHandler(enabled = menuFor != null) { refocus = menuFor; menuFor = null }
    androidx.activity.compose.BackHandler(enabled = deleting != null) { refocus = deleting; deleting = null }
    androidx.activity.compose.BackHandler(enabled = moving != null) { refocus = moving; moving = null; order = null }
    menuFor?.let { id ->
        return OwnPhotoMenu(tr, vm.backgroundThumb(id),
            onMove = { moving = id; order = state.ownPhotos; refocus = id; menuFor = null },
            onDelete = { deleting = id; menuFor = null },
            onCancel = { refocus = id; menuFor = null })
    }
    deleting?.let { id ->
        val b = state.settings.backgrounds
        val inUse = when {
            b.day == id && b.evening == id -> "tv.photo.delete.inUse.both"
            b.day == id -> "tv.photo.delete.inUse.day"
            b.evening == id -> "tv.photo.delete.inUse.evening"
            else -> null
        }
        return DeletePhotoPanel(tr, vm.backgroundThumb(id), inUse?.let(tr::t),
            onDelete = { vm.deleteOwnPhoto(id); deleting = null },
            onCancel = { refocus = id; deleting = null })
    }
    LaunchedEffect(refocus, order) {
        val id = refocus ?: moving ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        runCatching { requesters[id]?.requestFocus() }
        refocus = null
    }
    val ownShown = order ?: state.ownPhotos

    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 34.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(tr.t("tv.settings.background"), color = NidaColors.gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(14.dp))
                Text(branded(tr.t("tv.settings.background.library", tr.t("app.name"))), color = NidaColors.muted, fontSize = 15.sp,
                    modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tab(tr.t("tv.settings.background.day"), slot == BackgroundSlot.DAY, Modifier.focusRequester(firstTab)) { slot = BackgroundSlot.DAY }
                Tab(tr.t("tv.settings.background.evening"), slot == BackgroundSlot.EVENING) { slot = BackgroundSlot.EVENING }
            }
            Spacer(Modifier.height(14.dp))
            val tiles: List<String?> = listOf<String?>(null) + lib.backgrounds.filter { it.fits(slot) }.map { it.id } +
                ownShown + listOf(ADD_OWN, SEND_PHOTO)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.chunked(COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { id ->
                            if (id == ADD_OWN || id == SEND_PHOTO) {
                                val own = id == ADD_OWN
                                Tile(null, tr.t(if (own) "tv.settings.background.own" else "tv.settings.background.send"),
                                    tr.t(if (own) "tv.settings.background.own.body" else "tv.settings.background.send.body"),
                                    selected = false, busy = false, modifier = Modifier.weight(1f), symbol = if (own) "＋" else "✉",
                                    symbolCaption = tr.t(if (own) "tv.settings.background.own.from" else "tv.settings.background.send.for"),
                                ) { if (own) vm.openOwnPhoto(slot) else sending = true }
                                return@forEach
                            }
                            val isOwn = id?.startsWith(nl.majikan.nidaconnect.tv.data.OwnPhotos.PREFIX) == true
                            val info = vm.backgroundInfo(id)
                            if (isOwn && id != null) {
                                val lifted = moving == id
                                Tile(vm.backgroundThumb(id), tr.t("tv.settings.background.own"), "", selected = id == chosen, busy = false,
                                    modifier = Modifier.weight(1f).focusRequester(requester(id))
                                        .then(if (lifted) Modifier.moveKeys(
                                            onStep = { dir ->
                                                val list = order ?: return@moveKeys
                                                val i = list.indexOf(id); val j = i + dir
                                                if (i >= 0 && j in list.indices) order = list.toMutableList().apply { add(j, removeAt(i)) }
                                            },
                                            onDone = { order?.let(vm::reorderOwnPhotos); refocus = id; moving = null; order = null },
                                        ) else Modifier.longOk { menuFor = id }),
                                    lifted = lifted,
                                ) { if (moving == null) vm.chooseBackground(slot, id) }
                                return@forEach
                            }
                            Tile(
                                thumb = vm.backgroundThumb(id),
                                title = info?.label ?: tr.t("tv.settings.background.standard").replaceFirstChar { it.uppercase() },
                                fallback = standardPicture(slot),
                                credit = info?.credit ?: tr.t("tv.settings.background.standard.body"),
                                selected = id == chosen,
                                busy = id != null && id in lib.downloading,
                                modifier = Modifier.weight(1f),
                            ) { vm.chooseBackground(slot, id) }
                        }
                        repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (lib.failed && lib.backgrounds.isEmpty()) {
                    Text(tr.t("tv.settings.background.failed"), color = NidaColors.muted, fontSize = 14.sp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Spacer(Modifier.weight(1f))
                Text(tr.t(when {
                    moving != null -> "tv.photo.move.hint"
                    state.ownPhotos.isNotEmpty() -> "tv.settings.background.hint.own"
                    else -> "tv.settings.background.hint"
                }), color = if (moving != null) NidaColors.gold else NidaColors.muted, fontSize = 12.sp)
            }
        }
    }
}

private const val COLUMNS = 4
private const val ADD_OWN = "+own"
private const val SEND_PHOTO = "+send"

/** How to get a photo into the library: through the contact page, as a QR code. */
@Composable
private fun SendPhotoPanel(tr: Translator, contactUrl: String) {
    val qr = remember(contactUrl) { qrBitmap(contactUrl, 400) }
    Box(Modifier.fillMaxSize().background(SetupBackground), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(qr.asImageBitmap(), contentDescription = null, modifier = Modifier.size(200.dp))
            }
            Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.t("tv.settings.background.send"), color = NidaColors.gold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(branded(tr.t("tv.photo.send.body", tr.t("app.name"))), color = NidaColors.text, fontSize = 15.sp, lineHeight = 22.sp)
                Text(tr.t("tv.photo.back"), color = NidaColors.muted, fontSize = 13.sp)
            }
        }
    }
}

/** The picture of the standard scene for a slot, for its preview. */
fun standardPicture(slot: BackgroundSlot): Int =
    if (slot == BackgroundSlot.DAY) nl.majikan.nidaconnect.tv.R.drawable.dashboard_background_day else nl.majikan.nidaconnect.tv.R.drawable.dashboard_background_night

/** A tab that switches as soon as it gets the focus, so left and right page through day and evening. */
@Composable
private fun Tab(label: String, active: Boolean, modifier: Modifier = Modifier, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(9.dp)
    Text(label, color = if (active) Color(0xFF1D1A10) else NidaColors.text, fontSize = 14.sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        modifier = modifier.clip(shape).background(if (active) NidaColors.gold else Color(0x12FFFFFF))
            .border(2.dp, if (focused) Color.White.copy(alpha = 0.8f) else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onSelect() }
            .clickable(interactionSource = null, indication = null) { onSelect() }
            .padding(horizontal = 16.dp, vertical = 7.dp))
}

@Composable
private fun Tile(thumb: java.io.File?, title: String, credit: String, selected: Boolean, busy: Boolean, modifier: Modifier,
    fallback: Int? = null, symbol: String? = null, symbolCaption: String = "", lifted: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.graphicsLayer { if (lifted) { translationY = -10f; scaleX = 1.05f; scaleY = 1.05f } }
            .clip(shape)
            .background(if (focused || lifted) SettingsColors.focus else Color.Transparent)
            .border(2.dp, if (focused || lifted) NidaColors.gold else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null) { onClick() }
            .padding(6.dp),
    ) {
        Box {
            if (symbol != null) {
                Column(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(9.dp)).background(Color(0x0DFFFFFF))
                    .border(2.dp, Color(0x40FFFFFF), RoundedCornerShape(9.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(symbol, color = NidaColors.gold, fontSize = 30.sp)
                    Text(symbolCaption, color = NidaColors.muted, fontSize = 12.sp)
                }
            } else {
                Thumbnail(thumb, "", Modifier.fillMaxWidth().height(112.dp), fallback)
            }
            if (lifted) {
                Text("‹", color = Color(0xFF1B1B1B), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(24.dp).clip(CircleShape)
                        .background(NidaColors.gold).wrapContentSize())
                Text("›", color = Color(0xFF1B1B1B), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(24.dp).clip(CircleShape)
                        .background(NidaColors.gold).wrapContentSize())
            }
            if (selected || busy) {
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape)
                    .background(if (busy) Color(0x99000000) else NidaColors.green), contentAlignment = Alignment.Center) {
                    Text(if (busy) "…" else "✓", color = Color.White, fontSize = 13.sp)
                }
            }
        }
        Text(title, color = NidaColors.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, top = 6.dp))
        Text(credit, color = Color(0xFF8F8A78), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp).height(15.dp))
    }
}


/** OK held down: [onLong] once, and the click that would follow the release is swallowed. */
private fun Modifier.longOk(onLong: () -> Unit): Modifier = composed {
    var held by remember { mutableStateOf(false) }
    onPreviewKeyEvent { e ->
        val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
        if (!ok) return@onPreviewKeyEvent false
        when {
            e.type == KeyEventType.KeyDown && (e.nativeKeyEvent.isLongPress || e.nativeKeyEvent.repeatCount >= LONG_PRESS_REPEATS) -> {
                if (!held) { held = true; onLong() }
                true
            }
            e.type == KeyEventType.KeyDown -> held
            e.type == KeyEventType.KeyUp && held -> { held = false; true }
            else -> false
        }
    }
}

/** While a photo is lifted: left and right move it, OK puts it down; up and down do nothing. */
private fun Modifier.moveKeys(onStep: (Int) -> Unit, onDone: () -> Unit): Modifier = onPreviewKeyEvent { e ->
    when (e.key) {
        Key.DirectionLeft, Key.DirectionRight -> { if (e.type == KeyEventType.KeyDown) onStep(if (e.key == Key.DirectionLeft) -1 else 1); true }
        Key.DirectionUp, Key.DirectionDown -> true
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { if (e.type == KeyEventType.KeyUp) onDone(); true }
        else -> false
    }
}

/** A held key repeats about every 50 ms after the first 400 ms or so: a few repeats is a long press. */
private const val LONG_PRESS_REPEATS = 3

/** The menu for an own photo: move, delete or cancel. */
@Composable
private fun OwnPhotoMenu(tr: Translator, thumb: java.io.File?, onMove: () -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
    val first = rememberInitialFocus()
    Box(Modifier.fillMaxSize().background(SetupBackground), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumbnail(thumb, "", Modifier.width(320.dp).height(180.dp))
            Column(Modifier.width(300.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.t("tv.settings.background.own"), color = NidaColors.gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                TvButton(tr.t("tv.photo.manage.move"), onClick = onMove, modifier = Modifier.focusRequester(first), wide = true)
                TvButton(tr.t("tv.photo.manage.delete"), onClick = onDelete, wide = true)
                TvButton(tr.t("tv.photo.manage.cancel"), onClick = onCancel, wide = true)
            }
        }
    }
}

/** Asks before a photo goes; Cancel has the focus, so a quick OK deletes nothing. */
@Composable
private fun DeletePhotoPanel(tr: Translator, thumb: java.io.File?, inUse: String?, onDelete: () -> Unit, onCancel: () -> Unit) {
    val cancel = rememberInitialFocus()
    Box(Modifier.fillMaxSize().background(SetupBackground), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumbnail(thumb, "", Modifier.width(320.dp).height(180.dp))
            Column(Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr.t("tv.photo.delete.title"), color = NidaColors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(tr.t("tv.photo.delete.body"), inUse).joinToString(" "), color = NidaColors.muted, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton(tr.t("tv.photo.manage.delete"), onClick = onDelete)
                    TvButton(tr.t("tv.photo.manage.cancel"), onClick = onCancel, modifier = Modifier.focusRequester(cancel), primary = true)
                }
            }
        }
    }
}
