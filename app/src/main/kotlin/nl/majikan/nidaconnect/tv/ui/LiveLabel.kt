package nl.majikan.nidaconnect.tv.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.majikan.nidaconnect.tv.domain.LiveStation
import nl.majikan.nidaconnect.tv.domain.LiveStations
import nl.majikan.nidaconnect.tv.live.LivePlayer

/** The name of a live station: Makkah and Madinah from the language files, a radio by its own name. */
fun liveStationName(id: String?, stations: List<LiveStation>, tr: Translator, withVariant: Boolean = true): String = when (id) {
    LiveStations.MAKKAH -> tr.t("tv.live.makkah")
    LiveStations.MADINAH -> tr.t("tv.live.madinah")
    null -> tr.t("tv.live.title")
    else -> stations.firstOrNull { it.id == id }?.let { s ->
        val base = s.translation?.let { lang -> tr.t("tv.live.translation", translationLanguage(lang, tr)) + (s.name?.let { " · $it" } ?: "") }
            ?: s.name ?: tr.t("tv.live.title")
        if (withVariant && s.variant != null) "$base · ${s.variant}" else base
    } ?: tr.t("tv.live.title")
}

/** A translation radio's language: in the app's words for its own languages, else as the list names it. */
fun translationLanguage(english: String, tr: Translator): String {
    val key = "tv.live.lang." + english.lowercase()
    return tr.t(key).takeIf { it != key } ?: english
}

/** Long names are cut, with "…", so a label stays small. */
fun ellipsize(text: String, max: Int): String = if (text.length <= max) text else text.take(max - 1).trimEnd() + "…"

/** The most characters of a station name on the dashboard label and the settings row. */
const val LIVE_NAME_CHARS = 28

/**
 * Under the clock while the live recitation is on: moving bars and the station while it plays, with a red dot for a
 * live broadcast; the pause symbol when paused with the Play/Pause key; otherwise why it is quiet. Small, so the
 * dashboard stays as it is.
 */
@Composable
fun LiveLabel(live: LivePlayer.State, stations: List<LiveStation>, tr: Translator, modifier: Modifier = Modifier) {
    val playing = live.phase == LivePlayer.Phase.PLAYING
    val broadcast = live.station == LiveStations.MAKKAH || live.station == LiveStations.MADINAH
    val status = when (live.phase) {
        LivePlayer.Phase.PLAYING -> if (broadcast) tr.t("tv.live.live") else null
        LivePlayer.Phase.CONNECTING -> tr.t("tv.live.connecting")
        LivePlayer.Phase.QUIET -> tr.t("tv.live.quiet")
        // Paused with the Play/Pause key: the pause symbol says it, no words.
        LivePlayer.Phase.PAUSED -> null
        LivePlayer.Phase.OFFLINE -> tr.t("tv.live.offline")
        LivePlayer.Phase.OFF -> return
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .border(1.dp, Dash.gold.copy(alpha = if (playing) 0.5f else 0.25f), shape)
            .background(Dash.sky.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (live.phase == LivePlayer.Phase.PAUSED) PauseSymbol() else Bars(playing)
        Spacer(Modifier.width(10.dp))
        Text(ellipsize(liveStationName(live.station, stations, tr), LIVE_NAME_CHARS), color = Dash.gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (status != null) Text(" · $status", color = Dash.muted, fontSize = 13.sp, maxLines = 1)
        if (playing && broadcast) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(7.dp).background(Dash.red, CircleShape))
        }
    }
}

/** Four bars that move while it plays, and lie still and grey when it is quiet. */
@Composable
private fun Bars(playing: Boolean) {
    val t = rememberInfiniteTransition(label = "liveBars")
    Row(Modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        repeat(4) { i ->
            val h by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(BAR_MILLIS + i * 90, easing = LinearEasing), RepeatMode.Reverse), label = "bar$i")
            Box(Modifier.width(3.dp).height((14 * (if (playing) h else 0.3f)).dp)
                .background(if (playing) Dash.gold else Dash.muted, RoundedCornerShape(1.dp)))
        }
    }
}

/** Two upright bars, the size of the moving ones. */
@Composable
private fun PauseSymbol() {
    Row(Modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(2) { Box(Modifier.width(4.dp).height(14.dp).background(Dash.gold, RoundedCornerShape(1.dp))) }
    }
}

private const val BAR_MILLIS = 420
