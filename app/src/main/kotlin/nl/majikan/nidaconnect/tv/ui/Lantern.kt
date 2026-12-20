package nl.majikan.nidaconnect.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One lantern on its cord: where it hangs (fraction of the screen width), how long the cord is, how big, how fast it sways. */
data class Hanging(val x: Float, val cord: Dp, val scale: Float, val swayMillis: Int)

private val LANTERNS = listOf(
    Hanging(0.117f, 90.dp, 1f, 6000), Hanging(0.199f, 100.dp, 0.8f, 7000), Hanging(0.273f, 82.dp, 0.65f, 6500),
    Hanging(0.680f, 82.dp, 0.65f, 7200), Hanging(0.750f, 100.dp, 0.8f, 6300), Hanging(0.828f, 94.dp, 1f, 6800),
)

/** Ramadan lanterns hanging from the top of the screen, swaying slowly, around the countdown in the middle. */
@Composable
fun RamadanLanterns(lanterns: List<Hanging> = LANTERNS) {
    val sway = rememberInfiniteTransition(label = "sway")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        lanterns.forEach { h ->
            val angle by sway.animateFloat(
                -1.5f, 1.5f, infiniteRepeatable(tween(h.swayMillis / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "angle",
            )
            Column(
                Modifier
                    .offset(x = maxWidth * h.x)
                    .graphicsLayer { rotationZ = angle; transformOrigin = TransformOrigin(0.5f, 0f) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.width(1.5.dp).height(h.cord)) {
                    drawRect(Brush.verticalGradient(listOf(Color(0x008C6A1E), Color(0xFFC89A45))))
                }
                Lantern(Modifier.size(60.dp * h.scale, 128.dp * h.scale))
            }
        }
    }
}

private val brass = Brush.horizontalGradient(
    0f to Color(0xFF5A3D12), 0.35f to Color(0xFFC89A45), 0.55f to Color(0xFFF0CF7A), 1f to Color(0xFF6B4815),
    startX = 13f, endX = 67f,
)
private val glass = Brush.radialGradient(
    0f to Color(0xFFFFF6C9), 0.25f to Color(0xFFFFC85A), 0.7f to Color(0xFFD97F1C), 1f to Color(0xFF7A3D08),
    center = Offset(40f, 80f), radius = 40f,
)
private val halo = Brush.radialGradient(
    0f to Color(0x8CFFBF55), 0.45f to Color(0x2EFF9E2C), 1f to Color.Transparent, center = Offset(40f, 86f), radius = 70f,
)
private val filigree = Color(0xBF3B2507)
private val beads = Color(0x99FFD27A)

private fun path(vararg points: Float) = Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    close()
}

/** A brass lantern with filigree and amber glass, drawn in a 80 × 170 box (scaled to the modifier's width). */
@Composable
fun Lantern(modifier: Modifier) = Canvas(modifier) {
    val k = size.width / 80f
    withTransform({ scale(k, k, pivot = Offset.Zero) }) { drawLantern() }
}

private fun DrawScope.drawLantern() {
    drawCircle(halo, 70f, Offset(40f, 86f))
    drawCircle(brass, 5f, Offset(40f, 6f), style = Stroke(2.2f))
    drawRect(brass, Offset(38f, 11f), Size(4f, 8f))

    val dome = Path().apply { moveTo(20f, 40f); cubicTo(20f, 26f, 29f, 18f, 40f, 18f); cubicTo(51f, 18f, 60f, 26f, 60f, 40f); close() }
    drawPath(dome, brass)
    clipPath(dome) { beadsIn(18f, 18f, 62f, 40f) }
    drawPath(path(16f, 40f, 64f, 40f, 61f, 46f, 19f, 46f), brass)

    val body = path(13f, 56f, 19f, 46f, 61f, 46f, 67f, 56f, 67f, 98f, 61f, 108f, 19f, 108f, 13f, 98f)
    drawPath(body, glass)
    // The side facets turn away from the light.
    drawPath(path(13f, 56f, 19f, 46f, 30f, 46f, 30f, 108f, 19f, 108f, 13f, 98f), Color(0x33000000))
    drawPath(path(50f, 46f, 61f, 46f, 67f, 56f, 67f, 98f, 61f, 108f, 50f, 108f), Color(0x33000000))
    clipPath(body) {
        var y = 46f
        while (y < 108f) {
            var x = 13f
            while (x < 67f) {
                val arch = Path().apply {
                    moveTo(x, y + 10f); lineTo(x, y + 5f)
                    arcTo(Rect(x, y + 1f, x + 8f, y + 9f), 180f, 180f, false)
                    lineTo(x + 8f, y + 10f)
                }
                drawPath(arch, filigree, style = Stroke(1.3f))
                drawCircle(filigree, 0.9f, Offset(x + 4f, y + 2f))
                x += 8f
            }
            y += 10f
        }
    }
    drawLine(brass, Offset(30f, 46f), Offset(30f, 108f), 2f)
    drawLine(brass, Offset(50f, 46f), Offset(50f, 108f), 2f)
    drawLine(brass, Offset(13f, 77f), Offset(67f, 77f), 2f)
    drawPath(body, brass, style = Stroke(2.4f))
    drawOval(Color(0xF2FFFBE6), Offset(34f, 69f), Size(12f, 22f))

    drawPath(path(18f, 108f, 62f, 108f, 58f, 115f, 22f, 115f), brass)
    val bowl = Path().apply { moveTo(24f, 115f); cubicTo(24f, 129f, 31f, 137f, 40f, 137f); cubicTo(49f, 137f, 56f, 129f, 56f, 115f); close() }
    drawPath(bowl, brass)
    clipPath(bowl) { beadsIn(22f, 115f, 58f, 137f) }
    drawPath(path(37f, 137f, 43f, 137f, 42f, 149f, 38f, 149f), brass)
    drawCircle(brass, 3f, Offset(40f, 152f))
}

private fun DrawScope.beadsIn(left: Float, top: Float, right: Float, bottom: Float) {
    var y = top + 2f
    while (y < bottom) {
        var x = left + 2f
        while (x < right) { drawCircle(beads, 0.9f, Offset(x, y)); x += 4f }
        y += 4f
    }
}
