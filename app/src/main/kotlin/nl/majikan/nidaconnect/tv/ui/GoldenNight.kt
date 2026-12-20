package nl.majikan.nidaconnect.tv.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import nl.majikan.nidaconnect.tv.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Aref Ruqaa (SIL Open Font License, licenses/fonts), the Arabic calligraphy of the luxe Ramadan look. */
val ArefRuqaa = FontFamily(Font(R.font.aref_ruqaa_bold, FontWeight.Bold))

/** Cormorant Garamond (SIL Open Font License, licenses/fonts), a variable font: the classic serif of the luxe titles. */
@OptIn(ExperimentalTextApi::class)
val Cormorant = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

private val goldDark = Color(0xFF9A6B12)
private val gold = Color(0xFFD9B25F)
private val goldLight = Color(0xFFE2BF6E)
private val goldPale = Color(0xFFFFF1C9)

/** Gold that glints: a gradient whose bright band sweeps slowly across the text. */
@Composable
fun goldText(family: FontFamily, size: TextUnit, weight: FontWeight = FontWeight.Normal): TextStyle {
    val shine by rememberInfiniteTransition(label = "shine").animateFloat(
        0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse), label = "x",
    )
    val x = -600f + shine * 1200f
    val brush = Brush.linearGradient(
        0f to Color(0xFF8A6420), 0.22f to Color(0xFFE9C77A), 0.38f to goldPale, 0.55f to gold, 0.75f to goldDark, 1f to Color(0xFFE9C77A),
        start = Offset(x, 0f), end = Offset(x + 900f, 120f),
    )
    return TextStyle(brush = brush, fontFamily = family, fontSize = size, fontWeight = weight, textAlign = TextAlign.Center)
}

/** The golden night behind the welcome: deep green, a gold girih pattern fading out towards the middle, a soft halo,
 *  twinkling stars and four swaying lanterns. */
@Composable
fun GoldenNight() {
    val twinkle = rememberInfiniteTransition(label = "twinkle")
    val t by twinkle.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "t")
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(
                0f to Color(0xFF12392D), 0.45f to Color(0xFF0A2219), 1f to Color(0xFF05120D),
                center = Offset(size.width / 2, size.height * 0.38f), radius = size.width * 0.62f,
            ))
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            girih(80.dp.toPx())
            // Fade the pattern out in the middle, where the text is.
            drawRect(
                Brush.radialGradient(0f to Color.Black, 0.6f to Color.Black.copy(alpha = 0.2f), 1f to Color.Transparent,
                    center = Offset(size.width / 2, size.height * 0.45f), radius = size.width * 0.6f),
                blendMode = BlendMode.DstOut,
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                Brush.radialGradient(0f to goldLight.copy(alpha = 0.16f), 0.35f to goldLight.copy(alpha = 0.05f), 1f to Color.Transparent,
                    center = Offset(size.width / 2, size.height * 0.40f), radius = 310.dp.toPx()),
                radius = 310.dp.toPx(), center = Offset(size.width / 2, size.height * 0.40f),
            )
            STARS.forEachIndexed { i, (x, y, r) ->
                val phase = (t + i * 0.17f) % 1f
                val a = 0.15f + 0.8f * (0.5f - 0.5f * cos(phase * 2 * PI.toFloat()))
                drawCircle(goldPale.copy(alpha = a), radius = r.dp.toPx() * (0.7f + 0.3f * a), center = Offset(size.width * x, size.height * y))
            }
        }
        RamadanLanterns(NIGHT_LANTERNS)
    }
}

private val NIGHT_LANTERNS = listOf(
    Hanging(0.115f, 70.dp, 1f, 6000), Hanging(0.19f, 40.dp, 0.65f, 7000),
    Hanging(0.775f, 40.dp, 0.65f, 6600), Hanging(0.82f, 70.dp, 1f, 6400),
)

/** Where the stars sit (fractions of the screen) and how big they are (dp). */
private val STARS = listOf(
    Triple(0.125f, 0.17f, 1.5f), Triple(0.26f, 0.33f, 1f), Triple(0.73f, 0.22f, 1.5f), Triple(0.865f, 0.43f, 1f),
    Triple(0.625f, 0.11f, 1f), Triple(0.375f, 0.13f, 1f), Triple(0.07f, 0.55f, 1f), Triple(0.93f, 0.62f, 1.2f),
)

/** An eight-pointed star in a square turned 45°, with a ring, repeated over the whole screen in thin gold. */
private fun DrawScope.girih(cell: Float) {
    val c = gold.copy(alpha = 0.10f)
    val stroke = Stroke(width = 1.dp.toPx())
    val k = cell / 80f
    val star = Path().apply {
        val pts = listOf(40f to 8f, 48f to 32f, 72f to 40f, 48f to 48f, 40f to 72f, 32f to 48f, 8f to 40f, 32f to 32f)
        moveTo(pts[0].first * k, pts[0].second * k); pts.drop(1).forEach { (x, y) -> lineTo(x * k, y * k) }; close()
    }
    var y = 0f
    while (y < size.height) {
        var x = 0f
        while (x < size.width) {
            translate(x, y) {
                drawPath(star, c, style = stroke)
                rotate(45f, Offset(40 * k, 40 * k)) {
                    drawRect(c, Offset(26 * k, 26 * k), Size(28 * k, 28 * k), style = stroke)
                }
                drawCircle(c, 6 * k, Offset(40 * k, 40 * k), style = stroke)
                drawLine(c, Offset(0f, 0f), Offset(8 * k, 8 * k), stroke.width)
                drawLine(c, Offset(80 * k, 0f), Offset(72 * k, 8 * k), stroke.width)
            }
            x += cell
        }
        y += cell
    }
}

/** A gold crescent with a star, glowing softly. */
@Composable
fun GoldCrescent(modifier: Modifier) = Canvas(modifier) {
    val s = size.width / 120f
    drawCircle(Brush.radialGradient(0f to goldLight.copy(alpha = 0.35f), 1f to Color.Transparent,
        center = Offset(55 * s, 62 * s), radius = 62 * s), radius = 62 * s, center = Offset(55 * s, 62 * s))
    val outer = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(55 * s, 62 * s), 46 * s)) }
    val inner = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(76 * s, 50 * s), 38 * s)) }
    val crescent = Path().apply { op(outer, inner, PathOperation.Difference) }
    drawPath(crescent, Brush.linearGradient(listOf(goldPale, goldLight, goldDark), Offset(10 * s, 10 * s), Offset(110 * s, 110 * s)))
    drawPath(starPath(Offset(90 * s, 46 * s), 10 * s, 4 * s, 5), goldPale)
}

/** The thin gold line with a four-pointed star in the middle. */
@Composable
fun GoldDivider() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Canvas(Modifier.width(120.dp).height(1.dp)) { drawRect(Brush.horizontalGradient(listOf(Color.Transparent, gold))) }
    Canvas(Modifier.size(16.dp)) { drawPath(starPath(center, size.width / 2, size.width / 7, 4), gold) }
    Canvas(Modifier.width(120.dp).height(1.dp)) { drawRect(Brush.horizontalGradient(listOf(gold, Color.Transparent))) }
}

private fun starPath(c: Offset, outer: Float, inner: Float, points: Int) = Path().apply {
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / points
        val p = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}
