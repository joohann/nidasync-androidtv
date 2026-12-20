package nl.majikan.nidaconnect.tv.ui

import androidx.compose.ui.graphics.Color
import nl.majikan.nidaconnect.tv.domain.Phase

/** Colours of the TV screen. Gold and green come from the nidāsync icon. */
object NidaColors {
    val background = Color(0xFF0E120C)
    val glowGreen = Color(0xFF1B6B3A)
    /** Laid over the dashboard picture: Nida green (#062B22), as the cards and the icon. */
    val backdropTint = Color(0xFF062B22)
    val panel = Color(0x0FFFFFFF)
    val line = Color(0x1FFFFFFF)
    val gold = Color(0xFFD9B25F)
    val goldSoft = Color(0x24D9B25F)
    val green = Color(0xFF2F9E5C)
    val text = Color(0xFFF3EAD7)
    val muted = Color(0xFFA89C84)
    val orange = Color(0xFFE8963A)
    val red = Color(0xFFE05A4F)

    /** Same steps as the Mac menu bar: orange at pre-adhan 1, red at pre-adhan 2, gold at prayer time. */
    fun accent(phase: Phase): Color = when (phase) {
        Phase.NORMAL -> green
        Phase.PRE_ADHAN_1 -> orange
        Phase.PRE_ADHAN_2 -> red
        Phase.AT_PRAYER -> gold
    }
}
