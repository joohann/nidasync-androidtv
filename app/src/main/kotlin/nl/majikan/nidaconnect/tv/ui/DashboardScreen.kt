package nl.majikan.nidaconnect.tv.ui

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import nl.majikan.nidaconnect.tv.domain.RamadanCountdown
import nl.majikan.nidaconnect.tv.domain.HijriDate
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import nl.majikan.nidaconnect.tv.R
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.majikan.nidaconnect.tv.data.Connection
import nl.majikan.nidaconnect.tv.domain.Phase
import nl.majikan.nidaconnect.tv.domain.PrayerSource
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.LastScene
import nl.majikan.nidaconnect.tv.domain.BackgroundSlot
import nl.majikan.nidaconnect.tv.domain.CatalogBackground
import androidx.compose.ui.graphics.asImageBitmap
import nl.majikan.nidaconnect.tv.data.SceneStore
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.tween
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import nl.majikan.nidaconnect.tv.domain.PrayerSchedule
import nl.majikan.nidaconnect.tv.domain.RamadanStatus
import androidx.compose.ui.text.style.TextAlign
import nl.majikan.nidaconnect.tv.domain.RamadanCalendar
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How solid the glass under text is: over a built-in scene, and as a tint over the blurred photo. */
private const val GLASS_ALPHA = 0.82f
private const val GLASS_TINT = 0.45f
/** The photo behind the glass is decoded at 1/16 of its size: a soft blur that still shows colour and light. */
private const val GLASS_BLUR_SAMPLE = 16

/** The photo is decoded at 1/32 of its size for the loading blur, and darkened this much. */
private const val LOADING_BLUR_SAMPLE = 32
private const val LOADING_DIM = 0.55f

/** After this long without times, a line under the loading logo says it takes longer than usual. */
private const val SLOW_LOADING_MILLIS = 10_000L
private const val SCENE_FADE_MILLIS = 600
private val LIVE_BACK_KEYS = setOf(Key.MediaRewind, Key.MediaPrevious)
private val LIVE_NEXT_KEYS = setOf(Key.MediaFastForward, Key.MediaNext)
/** The live label's top: the screen's top padding plus the clock's height. */
private val LIVE_LABEL_TOP = 86.dp

private val HM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun DashboardScreen(
    state: UiState, schedule: PrayerSchedule, preAdhan: PreAdhan, clock: Clock, tr: Translator, scenes: SceneStore,
    /** The chosen background's picture on the TV, and its catalog entry (for the credit). */
    backgroundFile: (String?) -> java.io.File?, backgroundInfo: (String?) -> CatalogBackground?,
    /** Debug builds only: pretend this is that day of Ramadan, to see the Ramadan screen outside Ramadan. */
    demoRamadanDay: Int? = null,
    /** Shown from the settings ("view Ramadan"): the hint says how to go back. */
    preview: Boolean = false,
    /** Debug builds only: pretend today is 1 Shawwal. */
    demoEid: Boolean = false,
    /** The hidden test mode is on: the hint says so, so it is not forgotten. */
    testMode: Boolean = false,
    /** The Play/Pause key: the live recitation quiet for now, or on again. */
    onToggleLive: () -> Unit = {},
    /** Rewind and fast-forward (and previous/next): the previous or next live station. */
    onStepLive: (Int) -> Unit = {},
    onOpenSettings: () -> Unit,
) {
    var now by remember { mutableStateOf(ZonedDateTime.now(clock)) }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now(clock)
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    // Against burn-in: the whole screen drifts a few dp, one step a minute.
    val step = (now.toEpochSecond() / 60 % 8).toInt()
    val shift = listOf(0 to 0, 4 to 2, 8 to 4, 4 to 6, 0 to 8, -4 to 6, -8 to 4, -4 to 2)[step]

    val days = listOf(state.today, state.tomorrow).mapIndexed { i, d ->
        when {
            demoEid -> d?.copy(hijri = HijriDate(1 + i, RamadanCalendar.SHAWWAL, d.hijri?.year ?: 1448, 29, null))
            demoRamadanDay == null -> d
            else -> d?.copy(hijri = HijriDate(demoRamadanDay + i, HijriDate.RAMADAN, d.hijri?.year ?: 1448, 30, null))
        }
    }
    val today0 = days[0]
    val tomorrow = days[1]
    val ramadan = today0?.let { schedule.ramadan(now, it, tomorrow) }
    // While the times load, the scene shown last stays: no jump from the night scene to the day scene.
    val lastScene = remember { scenes.load() }
    val loaded = today0 != null
    val daylight = if (today0 != null) schedule.isDaylight(now, today0) else lastScene?.isDaylight(now.toLocalTime()) == true
    val inRamadan = if (loaded) ramadan != null else lastScene?.ramadan == true
    LaunchedEffect(today0?.date, ramadan != null) {
        val window = today0?.let(schedule::daylight) ?: return@LaunchedEffect
        scenes.save(LastScene(window.first.toLocalTime(), window.second.toLocalTime(), ramadan != null))
    }
    val palette = if (daylight) DashboardPalette.Day else DashboardPalette.Night
    val chosen = state.settings.backgrounds.of(if (daylight) BackgroundSlot.DAY else BackgroundSlot.EVENING)
    val custom = backgroundFile(chosen)
    val credit = custom?.let { backgroundInfo(chosen)?.credit }.orEmpty()
    // The photo, blurred, for the glass panels: each draws its own piece of it, as if the glass blurs what is behind.
    val backdrop = rememberBlurred(custom, GLASS_BLUR_SAMPLE)
    CompositionLocalProvider(LocalDashboardPalette provides palette, LocalGlassBackdrop provides backdrop) {
    Box(
        Modifier
            .fillMaxSize()
            .background(NidaColors.background)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent {
                if (it.type == KeyEventType.KeyUp && (it.key == Key.DirectionCenter || it.key == Key.Enter)) {
                    onOpenSettings(); true
                } else if (it.key == Key.MediaPlayPause || it.key == Key.MediaPlay || it.key == Key.MediaPause) {
                    if (it.type == KeyEventType.KeyUp) onToggleLive()
                    true
                } else if (state.settings.live.enabled && it.key in LIVE_BACK_KEYS + LIVE_NEXT_KEYS) {
                    if (it.type == KeyEventType.KeyUp) onStepLive(if (it.key in LIVE_NEXT_KEYS) 1 else -1)
                    true
                } else false
            },
    ) {
        // When the scene does change (the evening begins), the backgrounds blend instead of jumping.
        Crossfade(Triple(palette, inRamadan, custom), animationSpec = tween(SCENE_FADE_MILLIS), label = "scene") { (p, r, picture) ->
            CompositionLocalProvider(LocalDashboardPalette provides p) {
                Box(Modifier.fillMaxSize()) {
                    if (picture != null) ChosenBackground(picture) else DashboardBackground(r)
                    // Dimmed as chosen: towards the scene's own sky, darker in the evening and calmer by day.
                    val dim = state.settings.backgrounds.dim
                    if (dim > 0) Box(Modifier.fillMaxSize().background(p.sky.copy(alpha = dim / 100f)))
                    if (r) RamadanLanterns()
                }
            }
        }
        // While loading, the picture behind the logo is blurred and dimmed, so the gold logo stands out on any photo.
        val veil by animateFloatAsState(if (loaded) 0f else 1f, tween(SCENE_FADE_MILLIS), label = "loadingVeil")
        if (veil > 0f) LoadingVeil(custom, Modifier.graphicsLayer { alpha = veil })
        // The live recitation, when on: a small label under the clock, drifting with the rest against burn-in.
        if (loaded) LiveLabel(state.live, state.liveStations, tr,
            Modifier.align(Alignment.TopEnd).offset(shift.first.dp, shift.second.dp).padding(top = LIVE_LABEL_TOP, end = 48.dp))
        // The loading logo makes way for the times, softly.
        Crossfade(loaded, animationSpec = tween(SCENE_FADE_MILLIS), label = "content") { showTimes ->
        Column(
            Modifier
                .fillMaxSize()
                .offset(shift.first.dp, shift.second.dp)
                .padding(horizontal = 48.dp, vertical = 26.dp),
        ) {
            val today = today0
            // Only the logo while loading: the date and clock follow with the times.
            if (showTimes) TopBar(state, today, now, tr, ramadan)
            // 1 Shawwal: Eid Mubarak under the top bar, the whole day.
            if (showTimes && RamadanCalendar.isEid(today?.hijri)) EidGreeting(tr, Modifier.align(Alignment.CenterHorizontally))
            if (!showTimes || today == null) {
                val ha = state.settings.source == PrayerSource.HOME_ASSISTANT
                val waiting = if (ha) state.ha.connection == Connection.CONNECTING || state.ha.connection == Connection.CONNECTED else !state.loadFailed
                if (waiting) {
                    // Only the logo while it loads; a line follows when it takes longer than usual.
                    Spacer(Modifier.height(70.dp))
                    LoadingLogo(Modifier.align(Alignment.CenterHorizontally))
                    var slow by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { delay(SLOW_LOADING_MILLIS); slow = true }
                    if (slow) {
                        val host = state.signedInTo?.let { runCatching { java.net.URI(it).host }.getOrNull() ?: it } ?: ""
                        Text(if (ha) tr.t("tv.connecting.slow", host) else tr.t("tv.loading.slow"),
                            color = Dash.muted, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                } else {
                    Spacer(Modifier.height(140.dp))
                    Text(tr.t(if (ha) connectionKey(state) else "tv.error"),
                        color = Dash.muted, fontSize = 22.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                return@Column
            }
            val choices = state.settings.ramadan
            val night = ramadan?.let { RamadanCalendar.night(it, now) }
            val qadr = choices.qadr && RamadanCalendar.isQadrNight(night)
            val cards = ramadan != null && (choices.dua || qadr)
            if (ramadan != null) {
                // The countdown in the middle of what is left; the dua (and the Qadr card) below it, else it sits lower.
                Spacer(Modifier.weight(1f))
                RamadanPanel(ramadan, now, tr, Modifier.fillMaxWidth(0.6f).align(Alignment.CenterHorizontally))
            }
            Spacer(Modifier.weight(1f))
            if (ramadan != null && cards) {
                // The dua centred under the countdown; the Qadr card on the left edge, in line with the credit.
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    if (qadr && night != null) Box(Modifier.align(Alignment.BottomStart)) { QadrCard(night, ramadan.monthDays, tr) }
                    if (choices.dua) DuaCard(RamadanCalendar.duaOfDay(ramadan.day), tr)
                }
                Spacer(Modifier.height(10.dp))
            }
            val upcoming = schedule.upcoming(now, today, tomorrow, preAdhan)
            if (upcoming != null) {
                val accent = Dash.accent(upcoming.phase)
                // In Ramadan the countdown above takes the place of the large next-prayer block.
                if (ramadan == null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        val atPrayer = upcoming.phase == Phase.AT_PRAYER && upcoming.current != null
                        Text(
                            if (atPrayer) tr.t("tv.now", tr.t(upcoming.current!!.stringKey)) else tr.t("tv.next"),
                            color = if (atPrayer) Dash.gold else Dash.muted, fontSize = 15.sp, letterSpacing = 2.sp,
                        )
                        Text(tr.t(upcoming.prayer.stringKey), color = Dash.text, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(local(upcoming.at).format(HM), color = Dash.text, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                        Text(tr.t("tv.in", duration(upcoming.remaining, tr)), color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (ramadan == null) Spacer(Modifier.height(22.dp))
                // After Isha the row shows tomorrow, with its Fajr as the next prayer. In Ramadan the countdown is
                // what matters: the times stay away unless chosen.
                val rowDay = tomorrow?.takeIf { upcoming.at.toLocalDate() == it.date } ?: today
                if (ramadan == null || choices.showTimes) PrayerRow(rowDay, now, upcoming.prayer, accent, tr, ramadan)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                // Times stay on screen when Home Assistant drops out; this line says so.
                if (state.settings.source == PrayerSource.HOME_ASSISTANT && state.ha.connection != Connection.CONNECTED) {
                    Text(tr.t(connectionKey(state)), color = Dash.orange, fontSize = 12.sp)
                }
                // The name that goes with a chosen picture: small and quiet, only when there is one.
                // In Ramadan, on glass like the rest, with the left and right edges in line with the cards above.
                val glass = if (ramadan != null) Modifier.glass(10.dp).padding(horizontal = 12.dp, vertical = 5.dp) else Modifier
                if (credit.isNotEmpty()) {
                    if (ramadan == null) Spacer(Modifier.width(16.dp))
                    Text(credit, color = Dash.text.copy(alpha = if (ramadan != null) 0.8f else 0.55f), fontSize = 11.sp, maxLines = 1, modifier = glass)
                }
                Spacer(Modifier.weight(1f))
                Text(tr.t(when { preview -> "tv.ramadan.preview.hint"; testMode -> "tv.test.dashboard"; else -> "tv.hint" }),
                    color = if (preview || testMode) Dash.gold else Dash.muted, fontSize = 12.sp, modifier = glass)
            }
        }
        }
    }
}
}

/**
 * The loading screen's ground: the chosen photo blurred (decoded very small and stretched, which also works on
 * Android 8, where Compose cannot blur) under a dark veil. Built-in scenes only get the veil.
 */
@Composable
private fun LoadingVeil(file: java.io.File?, modifier: Modifier) {
    val blurred = rememberBlurred(file, LOADING_BLUR_SAMPLE)
    Box(modifier.fillMaxSize()) {
        if (blurred != null) {
            Image(blurred, contentDescription = null, contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = LOADING_DIM)))
    }
}

/** A picture from the background library, filling the screen, under the palette's veil. */
@Composable
private fun ChosenBackground(file: java.io.File) {
    val bitmap = remember(file.path, file.lastModified()) {
        runCatching { android.graphics.BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()
    }
    Box(Modifier.fillMaxSize().background(Dash.sky)) {
        if (bitmap != null) Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
    // A photo is busier than the built-in scenes: the sky colour behind the top bar and the times keeps them readable.
    val sky = Dash.sky
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
        0f to sky.copy(alpha = 0.78f), 0.2f to sky.copy(alpha = 0f), 0.5f to sky.copy(alpha = 0f), 1f to sky.copy(alpha = 0.85f),
    )))
}

/** The same picture as the Nida dashboard in Home Assistant, under a veil from the palette so the text stays readable. */
@Composable
private fun DashboardBackground(ramadan: Boolean) {
    val p = Dash
    val bitmap = ImageBitmap.imageResource(p.picture)
    val (l, t, r, b) = p.trim
    val painter = remember(bitmap, p.trim) {
        BitmapPainter(bitmap, IntOffset(l, t), IntSize(bitmap.width - l - r, bitmap.height - t - b))
    }
    Box(Modifier.fillMaxSize().background(p.sky)) {
        if (p.pictureFills) {
            Image(painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            // A wide strip along the bottom, whole: the crescent at the left and the mosque at the right both in view.
            BoxWithConstraints(Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                Image(painter, contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to p.sky, 0.4f to Color.Transparent)))
                p.moon?.let { moon ->
                    val scale = maxWidth / (bitmap.width - l - r).toFloat()
                    val sprite = ImageBitmap.imageResource(moon)
                    Image(
                        sprite, contentDescription = null,
                        modifier = (if (ramadan) p.ramadanMoonAt else p.moonAt).let { (x, y) -> Modifier.offset(scale * x, scale * y) }
                            .size(scale * sprite.width.toFloat(), scale * sprite.height.toFloat()),
                    )
                }
            }
        }
    }
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Dash.veilTop, Dash.veilBottom)),
        ),
    )
}

@Composable
private fun TopBar(state: UiState, today: PrayerDay?, now: ZonedDateTime, tr: Translator, ramadan: RamadanStatus?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Left: before Ramadan the days until it, as in the Nida panel; in Ramadan the day (or night) with its strip.
        Box(Modifier.weight(1f)) {
            RamadanCountdown.daysLeft(now.toLocalDate(), state.ramadanStart, state.ramadanCountdownDays)
                ?.takeIf { today?.hijri?.isRamadan != true && !RamadanCalendar.isEid(today?.hijri) }?.let { days ->
                Text(
                    if (days == 1) tr.t("tv.ramadanCountdown.one") else tr.t("tv.ramadanCountdown", days),
                    color = Dash.gold, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    // A solid ground of the sky colour under the gold tint keeps it readable on a busy photo too.
                    modifier = Modifier.border(1.dp, Dash.gold.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .background(Dash.sky.copy(alpha = 0.9f), RoundedCornerShape(50))
                        .background(Dash.goldSoft, RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
        // In Ramadan the day of the month takes the date's place: "Day 27 of 30" says more than the calendar.
        if (ramadan != null) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { RamadanDayCounter(ramadan, now, tr) }
        else Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            today?.hijri?.let { h ->
                Text(tr.t("hijri.date", h.day, tr.t("hijri.month.${h.month}"), h.year), color = Dash.gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(tr.locale)),
                color = Dash.muted, fontSize = 13.sp,
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(now.format(HM), color = Dash.text, fontSize = 36.sp, fontWeight = FontWeight.Bold,
                modifier = if (ramadan != null) Modifier.glass().padding(horizontal = 18.dp, vertical = 2.dp) else Modifier)
        }
    }
}

/**
 * Ramadan's centre: on glass, what it counts to, the large countdown, and the bar from imsak to iftar (or iftar to
 * imsak) with both times at its ends.
 */
@Composable
private fun RamadanPanel(r: RamadanStatus, now: ZonedDateTime, tr: Translator, modifier: Modifier) {
    Column(modifier.glass(22.dp).padding(horizontal = 30.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(tr.t(if (r.nextIsIftar) "tv.ramadan.untilIftar" else "tv.ramadan.untilFajr").uppercase(tr.locale),
            color = Dash.gold, fontSize = 13.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        RamadanCountdown(r)
        FastBar(r, now, tr, Modifier.fillMaxWidth())
    }
}

/** A readable ground on any photo: the scene's sky, nearly solid, with a thin gold edge. */
@Composable
private fun Modifier.glass(radius: androidx.compose.ui.unit.Dp = 16.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val backdrop = LocalGlassBackdrop.current
    val tint = Dash.sky.copy(alpha = if (backdrop != null) GLASS_TINT else GLASS_ALPHA)
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var screen by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    return onGloballyPositioned { c ->
        bounds = c.boundsInRoot()
        val root = generateSequence(c) { it.parentLayoutCoordinates }.last()
        screen = androidx.compose.ui.geometry.Size(root.size.width.toFloat(), root.size.height.toFloat())
    }.clip(shape).drawBehind {
        // Frosted glass that also works on Android 8: the matching piece of the blurred photo (cropped to the screen
        // the same way as the background), then the sky's tint for the text.
        if (backdrop != null && screen.width > 0f) {
            val bw = backdrop.width.toFloat(); val bh = backdrop.height.toFloat()
            val scale = maxOf(screen.width / bw, screen.height / bh)
            val ox = (screen.width - bw * scale) / 2f; val oy = (screen.height - bh * scale) / 2f
            val sx = ((bounds.left - ox) / scale).toInt().coerceIn(0, backdrop.width - 1)
            val sy = ((bounds.top - oy) / scale).toInt().coerceIn(0, backdrop.height - 1)
            val sw = (bounds.width / scale).toInt().coerceIn(1, backdrop.width - sx)
            val sh = (bounds.height / scale).toInt().coerceIn(1, backdrop.height - sy)
            drawImage(backdrop, IntOffset(sx, sy), IntSize(sw, sh), dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                filterQuality = FilterQuality.High)
        }
        drawRect(tint)
    }.border(1.dp, Dash.gold.copy(alpha = 0.35f), shape)
}

/** The blurred photo behind the glass panels; null with a built-in scene, where the glass is a solid tint. */
private val LocalGlassBackdrop = androidx.compose.runtime.staticCompositionLocalOf<ImageBitmap?> { null }

/** The photo decoded at 1/[sample] of its size: stretched back, that is a soft blur, on any Android version. */
@Composable
private fun rememberBlurred(file: java.io.File?, sample: Int): ImageBitmap? = remember(file?.path, file?.lastModified(), sample) {
    file?.let {
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        runCatching { android.graphics.BitmapFactory.decodeFile(it.path, options)?.asImageBitmap() }.getOrNull()
    }
}

/** Ramadan (the date at the top says which day; the bar below says to what): a large countdown with seconds to iftar (while fasting) or to imsak (at night). */
@Composable
private fun RamadanCountdown(r: RamadanStatus) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val s = r.untilNext?.seconds?.coerceAtLeast(0) ?: return
        Text(
            buildAnnotatedString {
                if (s >= 3600) {
                    // Hours left: the seconds smaller, behind hours and minutes.
                    append("%d:%02d".format(s / 3600, s % 3600 / 60))
                    withStyle(SpanStyle(fontSize = 48.sp, color = Dash.countdown.copy(alpha = 0.85f))) { append(":%02d".format(s % 60)) }
                } else {
                    // The last hour: minutes and seconds equally large.
                    append("%02d:%02d".format(s / 60, s % 60))
                }
            },
            color = Dash.countdown, fontSize = 80.sp, fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum", shadow = Shadow(Dash.gold.copy(alpha = 0.3f), blurRadius = 24f)),
        )
    }
}

/** The fast (imsak to iftar) or the night (iftar to imsak) as a bar, with a glowing point at "now". */
@Composable
private fun FastBar(r: RamadanStatus, now: ZonedDateTime, tr: Translator, modifier: Modifier) {
    val from = r.from ?: return
    val to = r.next ?: return
    val progress = r.progress(now) ?: return
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            BarEnd(tr.t(if (r.nextIsIftar) Prayer.FAJR.stringKey else "tv.iftar"), local(from).format(HM), Alignment.Start)
            Spacer(Modifier.weight(1f))
            BarEnd(tr.t(if (r.nextIsIftar) "tv.iftar" else Prayer.FAJR.stringKey), local(to).format(HM), Alignment.End)
        }
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.CenterStart) {
            val bar = RoundedCornerShape(7.dp)
            // A clearly drawn track, so the whole length (and so how far it has filled) shows on any background.
            Box(Modifier.fillMaxWidth().height(14.dp).clip(bar).background(Dash.text.copy(alpha = 0.14f))
                .border(1.dp, Dash.text.copy(alpha = 0.35f), bar))
            Box(
                Modifier.fillMaxWidth(progress).height(14.dp).clip(bar)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF1F6B45), Dash.green, Dash.gold))),
            )
            Box(
                Modifier.offset(x = maxWidth * progress - 13.dp).size(26.dp).background(
                    Brush.radialGradient(listOf(Color(0xFFFFF6C9), Color(0xFFF6C24A), Color(0x00F6C24A))), CircleShape,
                ),
            )
        }
    }
}

@Composable
private fun BarEnd(label: String, time: String, align: Alignment.Horizontal) {
    Column(horizontalAlignment = align) {
        Text(label.uppercase(), color = Dash.muted, fontSize = 11.sp, letterSpacing = 2.sp)
        Text(time, color = Dash.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PrayerRow(today: PrayerDay, now: ZonedDateTime, next: Prayer, accent: Color, tr: Translator, ramadan: RamadanStatus?) {
    // In Ramadan the end of the running fast or night gets a gold frame: Maghrib (iftar) by day, imsak at night.
    val fastEndsAtMaghrib = ramadan?.nextIsIftar == true
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Imsak only matters in Ramadan; the rest of the year the row starts at Fajr.
        today.imsak?.takeIf { today.hijri?.isRamadan == true }?.let {
            Tile(tr.t("tv.imsak"), it, past = !it.isAfter(now), active = false, accent, small = true, Modifier.weight(1f),
                fastEnd = ramadan != null && !fastEndsAtMaghrib && it.isAfter(now))
        }
        Prayer.entries.forEach { p ->
            val at = today.times.getValue(p)
            val iftar = fastEndsAtMaghrib && p == Prayer.MAGHRIB
            Tile(if (iftar) "${tr.t(p.stringKey)} · ${tr.t("tv.iftar")}" else tr.t(p.stringKey), at, past = !at.isAfter(now),
                active = p == next && at.isAfter(now), accent, small = false, Modifier.weight(1f), fastEnd = iftar)
        }
    }
}

@Composable
private fun Tile(
    name: String, at: ZonedDateTime, past: Boolean, active: Boolean, accent: Color, small: Boolean, modifier: Modifier,
    fastEnd: Boolean = false,
) {
    val shape = RoundedCornerShape(14.dp)
    val frame = if (fastEnd) Dash.gold else accent
    Column(
        modifier
            .alpha(if (past && !active) 0.45f else 1f)
            .clip(shape)
            .background(if (fastEnd) Dash.gold.copy(alpha = 0.16f) else if (active) accent.copy(alpha = 0.28f) else Dash.panel)
            .border(if (active || fastEnd) 2.dp else 1.dp, if (active || fastEnd) frame else Dash.line, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(name, color = if (fastEnd) Dash.gold else if (active) Dash.text else Dash.muted, fontSize = 13.sp)
        Text(local(at).format(HM), color = Dash.text, fontSize = if (small) 22.sp else 26.sp, fontWeight = FontWeight.Bold)
    }
}

private fun local(t: ZonedDateTime): ZonedDateTime = t.withZoneSameInstant(ZoneId.systemDefault())

private fun duration(d: Duration, tr: Translator): String {
    val s = d.seconds.coerceAtLeast(0)
    return if (s >= 3600) tr.t("tv.duration.hm", s / 3600, s % 3600 / 60) else tr.t("tv.duration.ms", s / 60, s % 60)
}


/** "Ramadan · day 23 of 30" (or "night 27" after iftar) with a strip of crescents: past, today, and the odd nights of the last ten. */
@Composable
private fun RamadanDayCounter(r: RamadanStatus, now: ZonedDateTime, tr: Translator) {
    val total = r.monthDays ?: 30
    val night = RamadanCalendar.night(r, now)
    val current = night ?: r.day
    // The sky ground keeps the counter readable on a busy photo, like the countdown pill.
    Column(
        Modifier.glass().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            if (night != null) tr.t("tv.ramadan.nightOf", night, total) else tr.t("tv.ramadan.dayOf", r.day, total),
            color = Dash.gold, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        // 30 small dots fit the left third of the top bar.
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 1..total) {
                val color = when {
                    i < current -> Dash.gold
                    i == current -> Dash.countdown
                    else -> Dash.text.copy(alpha = 0.3f)
                }
                Box(Modifier.align(Alignment.CenterVertically).size(if (i == current) 10.dp else 6.dp).clip(CircleShape).background(color)
                    .then(if (RamadanCalendar.isQadrNight(i) && i > current) Modifier.border(1.dp, Dash.gold.copy(alpha = 0.7f), CircleShape) else Modifier))
            }
        }
    }
}

/** The dua of the day: the Arabic, and the meaning in the TV's language. */
@Composable
private fun DuaCard(number: Int, tr: Translator) {
    Column(
        Modifier.width(380.dp).glass(14.dp).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(tr.t("tv.ramadan.duaOfDay").uppercase(tr.locale), color = Dash.gold, fontSize = 11.sp, letterSpacing = 1.sp)
        Text(tr.t("tv.ramadan.dua.$number.ar"), color = Dash.text, fontSize = 17.sp, lineHeight = 28.sp,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        Text(tr.t("tv.ramadan.dua.$number"), color = Dash.muted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

/** An odd night of the last ten: seek Laylat al-Qadr. */
@Composable
private fun QadrCard(night: Int, monthDays: Int?, tr: Translator) {
    val left = RamadanCalendar.qadrNightsLeft(night, monthDays)
    Column(
        Modifier.width(300.dp).glass(14.dp).border(1.dp, Dash.gold, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text("✦ " + tr.t("tv.ramadan.qadr.title"), color = Dash.gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(when (left) { 0 -> tr.t("tv.ramadan.qadr.last"); 1 -> tr.t("tv.ramadan.qadr.bodyOne"); else -> tr.t("tv.ramadan.qadr.body", left) }, color = Dash.text, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** 1 Shawwal: Eid Mubarak, with the greeting. */
@Composable
private fun EidGreeting(tr: Translator, modifier: Modifier) {
    Column(
        modifier.padding(top = 36.dp).background(Dash.sky.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
            .border(1.dp, Dash.gold.copy(alpha = 0.5f), RoundedCornerShape(20.dp)).padding(horizontal = 36.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(tr.t("tv.eid.arabic"), color = Dash.gold, fontSize = 34.sp)
        Text(tr.t("tv.eid.title"), color = Dash.text, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text(tr.t("tv.eid.body"), color = Dash.muted, fontSize = 14.sp)
    }
}
