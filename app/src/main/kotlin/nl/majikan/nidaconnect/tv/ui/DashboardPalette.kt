package nl.majikan.nidaconnect.tv.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import nl.majikan.nidaconnect.tv.R
import nl.majikan.nidaconnect.tv.domain.Phase

/**
 * Colours of the dashboard. Light during the day, like the Nida dashboard in Home Assistant; the night scene in the evening.
 * [veilTop] and [veilBottom] lie over the background picture so the text stays readable.
 */
data class DashboardPalette(
    val text: Color,
    val muted: Color,
    val panel: Color,
    val line: Color,
    val gold: Color,
    val goldSoft: Color,
    val green: Color,
    val orange: Color,
    val red: Color,
    /** The large Ramadan countdown. */
    val countdown: Color,
    val veilTop: Color,
    val veilBottom: Color,
    /** The picture, from the Nida panel in Home Assistant (scripts/import-ha-background.py). */
    @DrawableRes val picture: Int,
    /** True: the picture fills the screen. False: it is a wide strip along the bottom, whole, with [sky] above it. */
    val pictureFills: Boolean,
    val sky: Color,
    /** Pixels cut from the picture's edges (left, top, right, bottom): the night scene comes with a rounded frame. */
    val trim: List<Int> = listOf(0, 0, 0, 0),
    /** The crescent, cut from the night scene, and where its top-left goes in picture pixels (after [trim]). */
    @DrawableRes val moon: Int? = null,
    val moonAt: Pair<Float, Float> = 0f to 0f,
    /** Where the crescent goes in Ramadan, when the countdown and the bar fill the upper half. */
    val ramadanMoonAt: Pair<Float, Float> = moonAt,
) {
    /** Same steps as the Mac menu bar: orange at pre-adhan 1, red at pre-adhan 2, gold at prayer time. */
    fun accent(phase: Phase): Color = when (phase) {
        Phase.NORMAL -> green
        Phase.PRE_ADHAN_1 -> orange
        Phase.PRE_ADHAN_2 -> red
        Phase.AT_PRAYER -> gold
    }

    companion object {
        val Night = DashboardPalette(
            text = NidaColors.text, muted = NidaColors.muted, panel = NidaColors.panel, line = NidaColors.line,
            gold = NidaColors.gold, goldSoft = NidaColors.goldSoft, green = NidaColors.green,
            orange = NidaColors.orange, red = NidaColors.red,
            countdown = Color(0xFFF6E3AE),
            veilTop = Color(0x00040F0A), veilBottom = Color(0x80040F0A),
            picture = R.drawable.dashboard_background_night, pictureFills = false, sky = Color(0xFF04100A),
            trim = listOf(40, 30, 40, 0),
            // Right of and above where it was in the picture (225, 8), clear of the next prayer at the left.
            moon = R.drawable.dashboard_moon, moonAt = 363f to -50f, ramadanMoonAt = 150f to 40f,
        )

        /** The light theme of the Nida panel in Home Assistant (text #243024, accent #4E6E3B). */
        val Day = DashboardPalette(
            text = Color(0xFF243024), muted = Color(0xFF5E6659), panel = Color(0x8CFFFFFF), line = Color(0x26243024),
            gold = Color(0xFF8C6A1E), goldSoft = Color(0x2E8C6A1E), green = Color(0xFF4E6E3B),
            orange = Color(0xFFB8600E), red = Color(0xFFB23A2F),
            countdown = Color(0xFF243024),
            veilTop = Color(0x14FFFDF5), veilBottom = Color(0x8CFFFDF5),
            picture = R.drawable.dashboard_background_day, pictureFills = true, sky = Color(0xFFF6F1E1),
        )
    }
}

val LocalDashboardPalette = staticCompositionLocalOf { DashboardPalette.Night }

/** The palette of the dashboard that is being drawn. */
val Dash: DashboardPalette @Composable get() = LocalDashboardPalette.current
