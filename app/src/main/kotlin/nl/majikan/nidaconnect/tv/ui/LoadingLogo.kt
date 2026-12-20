package nl.majikan.nidaconnect.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import nl.majikan.nidaconnect.tv.R

private const val CYCLE_MILLIS = 3200

/**
 * The Nida logo while the times load or Home Assistant connects, in place of a "Connecting…" text: it brightens
 * softly and a streak of light passes over the gold, every 3.2 seconds.
 */
@Composable
fun LoadingLogo(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "loading")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(CYCLE_MILLIS / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    // The streak crosses in the first 60% of each cycle, then rests.
    val sweep by t.animateFloat(
        -0.6f, 1.6f,
        infiniteRepeatable(keyframes { durationMillis = CYCLE_MILLIS; -0.6f at 0 using FastOutSlowInEasing; 1.6f at (CYCLE_MILLIS * 0.6).toInt() using LinearEasing; 1.6f at CYCLE_MILLIS }),
        label = "sweep",
    )
    Box(modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Image(
            painterResource(R.drawable.nida_logo), contentDescription = null,
            modifier = Modifier
                .size(105.dp, 130.dp)
                .graphicsLayer { alpha = 0.85f + 0.15f * breath; compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // Light only where the logo is (SrcAtop), a slanted band moving from left to right.
                    val x = size.width * sweep
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.5f to Color(0xD9FFF8E0), 1f to Color.Transparent,
                            start = Offset(x - size.width * 0.3f, 0f), end = Offset(x + size.width * 0.3f, size.height * 0.25f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                },
        )
    }
}
