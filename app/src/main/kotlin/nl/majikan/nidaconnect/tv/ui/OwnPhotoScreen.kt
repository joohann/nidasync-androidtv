package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot

/**
 * A photo of your own, from the phone: a QR code to the TV's own little page on the home network, and once the
 * photo is in, a preview with where to use it. Back returns to the picker.
 */
@Composable
fun OwnPhotoScreen(state: UiState, tr: Translator, vm: MainViewModel) {
    val photo = state.ownPhoto
    val slotName = tr.t(if (photo.slot == BackgroundSlot.DAY) "tv.photo.forDay" else "tv.photo.forEvening")
    Box(Modifier.fillMaxSize().background(SetupBackground)) {
        Column(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 34.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(tr.t("tv.settings.background.own"), color = NidaColors.gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(14.dp))
                Text(if (photo.received != null) tr.t("tv.photo.received") else slotName, color = NidaColors.muted, fontSize = 15.sp,
                    modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(24.dp))
            val received = photo.received
            if (received != null) Received(tr, vm, received, photo.slot) else Waiting(tr, photo)
            Spacer(Modifier.weight(1f))
            Text(tr.t("tv.photo.back"), color = NidaColors.muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun Waiting(tr: Translator, photo: OwnPhotoState) {
    Row(horizontalArrangement = Arrangement.spacedBy(34.dp)) {
        val url = photo.url
        Box(Modifier.size(200.dp).clip(RoundedCornerShape(14.dp)).background(if (url != null) Color.White else Color(0x12FFFFFF)),
            contentAlignment = Alignment.Center) {
            if (url != null) {
                val qr = remember(url) { qrBitmap(url, 400) }
                Image(qr.asImageBitmap(), contentDescription = null, modifier = Modifier.size(184.dp))
            }
        }
        Column(Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (photo.failed) {
                Text(tr.t("tv.photo.noNetwork"), color = NidaColors.text, fontSize = 16.sp, lineHeight = 23.sp)
                return@Column
            }
            listOf("tv.photo.step1", "tv.photo.step2", "tv.photo.step3").forEachIndexed { i, key ->
                Row {
                    Text("${i + 1}  ", color = NidaColors.gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(tr.t(key), color = NidaColors.text, fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(if (url != null) tr.t("tv.photo.waiting") else "…", color = NidaColors.muted, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Text(tr.t("tv.photo.privacy"), color = Color(0xFF9C967F), fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun Received(tr: Translator, vm: MainViewModel, id: String, slot: BackgroundSlot) {
    val first = remember { FocusRequester() }
    LaunchedEffect(id) { withFrameNanos { }; runCatching { first.requestFocus() } }
    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Thumbnail(vm.backgroundFile(id), "", Modifier.width(480.dp).height(270.dp))
        Column(Modifier.width(320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // The slot the screen was opened for comes first.
            val order = if (slot == BackgroundSlot.DAY) listOf(BackgroundSlot.DAY, BackgroundSlot.EVENING) else listOf(BackgroundSlot.EVENING, BackgroundSlot.DAY)
            order.forEachIndexed { i, s ->
                TvButton(tr.t(if (s == BackgroundSlot.DAY) "tv.photo.useDay" else "tv.photo.useEvening"), onClick = { vm.useOwnPhoto(s) },
                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier, wide = true, primary = i == 0)
            }
            TvButton(tr.t("tv.photo.another"), onClick = vm::anotherOwnPhoto, wide = true)
        }
    }
}
