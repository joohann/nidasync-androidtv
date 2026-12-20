package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.LiveGroup
import nl.majikan.nidaconnect.tv.domain.LiveStation

/**
 * "Choose stations": the stations in groups (live, reciters, translations, mixes, other), each with a tick. Left and
 * right go to another group, OK ticks a station on or off. Only the ticked ones come by on the Station row and with
 * rewind and fast-forward on the dashboard. Every change is saved at once; Back closes.
 */
@Composable
fun LiveStationsScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    LaunchedEffect(Unit) { vm.loadLiveStations() }
    val groups = LiveGroup.entries.filter { g -> state.liveStations.any { it.group == g } }
    var group by remember { mutableStateOf(LiveGroup.LIVE) }
    val selection = vm.liveSelection()
    val stations = state.liveStations.filter { it.group == group }
    val firstRow = remember { FocusRequester() }
    val doneButton = remember { FocusRequester() }
    val list = rememberLazyListState()
    // A new group starts at its top, with the focus on its first station.
    LaunchedEffect(group, stations.isNotEmpty()) {
        withFrameNanos { }
        list.scrollToItem(0)
        runCatching { if (stations.isNotEmpty()) firstRow.requestFocus() else doneButton.requestFocus() }
    }
    fun move(by: Int) {
        if (groups.isEmpty()) return
        group = groups[Math.floorMod(groups.indexOf(group).coerceAtLeast(0) + by, groups.size)]
    }

    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 34.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(tr.t("tv.settings.live.choose"), color = NidaColors.gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(16.dp))
                val count = selection.count { id -> state.liveStations.any { it.id == id } }
                Text(tr.t("tv.settings.live.choose.count", count) + " · " + tr.t("tv.live.choose.hint"),
                    color = NidaColors.muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                groups.forEach { g ->
                    val all = state.liveStations.count { it.group == g }
                    val on = state.liveStations.count { it.group == g && it.id in selection }
                    val active = g == group
                    Text("${tr.t(groupKey(g))}  $on/$all",
                        color = if (active) Color(0xFF1B1A12) else NidaColors.muted, fontSize = 16.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.background(if (active) NidaColors.gold else Color(0x0DFFFFFF), RoundedCornerShape(50))
                            .padding(horizontal = 16.dp, vertical = 7.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.weight(1f)) {
                Box(Modifier.weight(1f).fillMaxSize().background(SettingsColors.group, RoundedCornerShape(14.dp)).padding(6.dp)) {
                    if (stations.isEmpty()) {
                        Text(tr.t("tv.live.choose.loading"), color = NidaColors.muted, fontSize = 16.sp, modifier = Modifier.padding(16.dp))
                    }
                    LazyColumn(state = list) {
                        items(stations, key = { it.id }) { s ->
                            StationRow(s, s.id in selection, state.liveStations, tr,
                                if (s == stations.first()) Modifier.focusRequester(firstRow) else Modifier,
                                onToggle = { vm.toggleLiveStation(s.id) }, onSide = ::move)
                        }
                    }
                }
                Spacer(Modifier.width(22.dp))
                Column(Modifier.width(300.dp).background(SettingsColors.group, RoundedCornerShape(14.dp)).padding(18.dp)) {
                    Text(tr.t(groupKey(group)), color = NidaColors.gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(tr.t(groupKey(group) + ".body"), color = NidaColors.muted, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvButton(tr.t("tv.live.choose.all"), { vm.setLiveGroup(group, true) })
                TvButton(tr.t("tv.live.choose.none"), { vm.setLiveGroup(group, false) })
                TvButton(tr.t("tv.live.choose.done"), { vm.back() }, Modifier.focusRequester(doneButton), gold = true)
                Spacer(Modifier.weight(1f))
                Text(tr.t("tv.live.choose.back"), color = NidaColors.muted, fontSize = 13.sp)
            }
        }
    }
}

private fun groupKey(g: LiveGroup) = "tv.live.group." + g.name.lowercase()

/** One station with its tick; left and right go to the other groups. */
@Composable
private fun StationRow(
    s: LiveStation, on: Boolean, all: List<LiveStation>, tr: Translator, modifier: Modifier,
    onToggle: () -> Unit, onSide: (Int) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent {
                if (it.key != Key.DirectionLeft && it.key != Key.DirectionRight) return@onPreviewKeyEvent false
                if (it.type == KeyEventType.KeyDown) onSide(if (it.key == Key.DirectionRight) 1 else -1)
                true
            }
            .clickable(onClick = onToggle)
            .focusable()
            .then(if (focused) Modifier.border(2.dp, NidaColors.gold, shape).background(SettingsColors.focus, shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp)
                .background(if (on) SettingsColors.green else Color.Transparent, RoundedCornerShape(6.dp))
                .border(2.dp, if (on) SettingsColors.green else SettingsColors.faint, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) { if (on) Text("✓", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(14.dp))
        // The name takes the room there is; the red dot right after it, the variant at the right edge.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(liveStationName(s.id, all, tr, withVariant = false), color = NidaColors.text, fontSize = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (s.isBroadcast) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(8.dp).background(NidaColors.red, CircleShape))
            }
        }
        s.variant?.let {
            Spacer(Modifier.width(12.dp))
            Text(it, color = SettingsColors.faint, fontSize = 14.sp, maxLines = 1)
        }
    }
}
