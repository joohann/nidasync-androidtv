package nl.majikan.nidaconnect.tv.dream

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import nl.majikan.nidaconnect.tv.R
import nl.majikan.nidaconnect.tv.alerts.FeedState
import nl.majikan.nidaconnect.tv.domain.BackgroundChoice
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.PrayerSchedule
import nl.majikan.nidaconnect.tv.domain.ScreensaverStyle
import nl.majikan.nidaconnect.tv.ui.DashboardPalette
import nl.majikan.nidaconnect.tv.ui.Translator
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val Gold = Color(0xFFD4A94A)
private val Text = Color(0xFFF3EBD6)
private val Muted = Color(0xFFB9B29C)
private val Faint = Color(0xFF8E8875)
private val HM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
/** How strongly the picture shows through the black: a screensaver stays dark. */
private const val PICTURE_ALPHA = 0.28f
/** Spots the block drifts between, one a minute, as fractions of the free room: against burn-in. */
private val SPOTS = listOf(0.1f to 0.15f, 0.6f to 0.2f, 0.85f to 0.55f, 0.4f to 0.8f, 0.05f to 0.7f, 0.5f to 0.45f, 0.9f to 0.1f, 0.25f to 0.4f)

@Composable
fun ScreensaverScreen(
    feed: StateFlow<FeedState>, schedule: PrayerSchedule, clock: Clock, tr: Translator, style: ScreensaverStyle,
    backgrounds: BackgroundChoice, backgroundFile: (String?) -> java.io.File?,
) {
    val state by feed.collectAsState()
    var now by remember { mutableStateOf(ZonedDateTime.now(clock)) }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(clock)
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Always the evening picture: a screensaver stays dark, and a light day picture under black turns muddy.
        if (style == ScreensaverStyle.FULL) Picture(backgroundFile(backgrounds.of(BackgroundSlot.EVENING)))
        BoxWithConstraints(Modifier.fillMaxSize().padding(48.dp)) {
            val spot = SPOTS[(now.toEpochSecond() / 60 % SPOTS.size).toInt()]
            val blockWidth = if (style == ScreensaverStyle.FULL) 420.dp else 380.dp
            val blockHeight = if (style == ScreensaverStyle.FULL) 300.dp else 190.dp
            val x by animateDpAsState((maxWidth - blockWidth).coerceAtLeast(0.dp) * spot.first, tween(8000), label = "x")
            val y by animateDpAsState((maxHeight - blockHeight).coerceAtLeast(0.dp) * spot.second, tween(8000), label = "y")
            Box(Modifier.offset(x, y)) {
                if (style == ScreensaverStyle.FULL) Full(state, schedule, now, tr) else NextOnly(state, schedule, now, tr)
            }
        }
    }
}

@Composable
private fun Picture(file: java.io.File?) {
    val bitmap = remember(file?.path, file?.lastModified()) {
        file?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.path)?.asImageBitmap() }.getOrNull() }
    }
    val modifier = Modifier.fillMaxSize().alpha(PICTURE_ALPHA)
    if (bitmap != null) Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    else Image(painterResource(DashboardPalette.Night.picture), contentDescription = null,
        contentScale = ContentScale.Crop, modifier = modifier)
}

@Composable
private fun Full(state: FeedState, schedule: PrayerSchedule, now: ZonedDateTime, tr: Translator) {
    Column {
        Text(now.format(HM), color = Text, fontSize = 96.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            state.today?.hijri?.let { h ->
                Text(tr.t("hijri.date", h.day, tr.t("hijri.month.${h.month}"), h.year), color = Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("  ·  ", color = Muted, fontSize = 15.sp)
            }
            Text(now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(tr.locale)), color = Muted, fontSize = 15.sp)
        }
        val upcoming = state.today?.let { schedule.upcoming(now, it, state.tomorrow, NO_PRE_ADHAN) }
        val target = state.today?.let { schedule.ramadan(now, it, state.tomorrow) }?.let(::ramadanTarget)
        if (upcoming != null) {
            Spacer(Modifier.height(22.dp))
            Row(
                Modifier.background(Color(0x14FFFFFF), RoundedCornerShape(16.dp)).border(1.dp, Gold.copy(alpha = 0.33f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Image(painterResource(R.drawable.nida_logo), contentDescription = null, modifier = Modifier.height(42.dp))
                Column {
                    // In Ramadan the block counts to iftar or imsak, as the dashboard does.
                    val label = target?.let { tr.t(it.first) } ?: tr.t("tv.next")
                    val title = if (target != null) local(target.second).format(HM) else "${tr.t(upcoming.prayer.stringKey)} ${local(upcoming.at).format(HM)}"
                    val left = target?.let { Duration.between(now, it.second) } ?: upcoming.remaining
                    Text(label.uppercase(tr.locale), color = Muted, fontSize = 12.sp, letterSpacing = 1.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(title, color = Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text("   " + tr.t("tv.in", remaining(left, tr)), color = Gold, fontSize = 15.sp,
                            modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // After Isha the row shows tomorrow, as on the dashboard.
            val day: PrayerDay = state.tomorrow?.takeIf { upcoming.at.toLocalDate() == it.date } ?: state.today
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                day.times.entries.sortedBy { it.value }.forEach { (prayer, at) ->
                    val next = prayer == upcoming.prayer
                    Column {
                        Text(tr.t(prayer.stringKey), color = Faint, fontSize = 13.sp)
                        Text(local(at).format(HM), color = if (next) Gold else Color(0xFFD8CFB9), fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun NextOnly(state: FeedState, schedule: PrayerSchedule, now: ZonedDateTime, tr: Translator) {
    val upcoming = state.today?.let { schedule.upcoming(now, it, state.tomorrow, NO_PRE_ADHAN) }
    val target = state.today?.let { schedule.ramadan(now, it, state.tomorrow) }?.let(::ramadanTarget)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (target != null) {
            Text(tr.t("tv.screensaver.until").uppercase(tr.locale), color = Muted, fontSize = 13.sp, letterSpacing = 1.sp)
            Text(tr.t(target.first), color = Text, fontSize = 64.sp, fontWeight = FontWeight.Bold)
            Text("${local(target.second).format(HM)} · ${tr.t("tv.in", remaining(Duration.between(now, target.second), tr))}", color = Gold, fontSize = 30.sp)
            Spacer(Modifier.height(14.dp))
        } else if (upcoming != null) {
            Text(tr.t("tv.next").uppercase(tr.locale), color = Muted, fontSize = 13.sp, letterSpacing = 1.sp)
            Text(tr.t(upcoming.prayer.stringKey), color = Text, fontSize = 64.sp, fontWeight = FontWeight.Bold)
            Text("${local(upcoming.at).format(HM)} · ${tr.t("tv.in", remaining(upcoming.remaining, tr))}", color = Gold, fontSize = 30.sp)
            Spacer(Modifier.height(14.dp))
        }
        Text(now.format(HM), color = Faint, fontSize = if (upcoming == null) 64.sp else 16.sp)
    }
}

/** The screensaver never shows the pre-adhan colours; it only names the next prayer. */
private val NO_PRE_ADHAN = nl.majikan.nidaconnect.tv.domain.PreAdhan(0, false, 0)

private fun local(t: ZonedDateTime): ZonedDateTime = t.withZoneSameInstant(ZoneId.systemDefault())

/** Whole minutes: a screensaver does not tick seconds. */
private fun remaining(d: Duration, tr: Translator): String {
    val m = (d.seconds + 59).coerceAtLeast(0) / 60
    return if (m >= 60) tr.t("tv.duration.hm", m / 60, m % 60) else tr.t("tv.screensaver.minutes", m)
}


/** In Ramadan: what the screensaver counts to, iftar while fasting or imsak at night, with its text key. */
private fun ramadanTarget(r: nl.majikan.nidaconnect.tv.domain.RamadanStatus): Pair<String, ZonedDateTime>? =
    r.next?.let { (if (r.nextIsIftar) "tv.screensaver.iftar" else nl.majikan.nidaconnect.tv.domain.Prayer.FAJR.stringKey) to it }
