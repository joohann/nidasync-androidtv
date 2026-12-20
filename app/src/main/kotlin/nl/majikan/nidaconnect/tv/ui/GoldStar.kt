package nl.majikan.nidaconnect.tv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

private val GoldShine = listOf(Color(0xFFF6D77A), Color(0xFFD4A23A), Color(0xFFF3CF6B), Color(0xFFA87420))
private val Shadow = Color(0x73000000)

/**
 * The eight-pointed star (two squares on top of each other) in gold, with a double rim and a check mark inside:
 * the sign that the setup is done. Drawn as vectors, so it stays sharp on every TV.
 */
@Composable
fun GoldStar(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 200f
        val centre = Offset(size.width / 2f, size.height / 2f)
        val gold = Brush.linearGradient(GoldShine, start = Offset.Zero, end = Offset(size.width, size.height))
        // The inner corners of an eight-pointed star lie where two neighbouring points' squares cross.
        val innerRatio = (cos(Math.toRadians(45.0)) / cos(Math.toRadians(22.5))).toFloat()
        fun star(radius: Float) = Path().apply {
            for (i in 0 until 16) {
                val angle = Math.toRadians(-90.0 + i * 22.5)
                val r = if (i % 2 == 0) radius else radius * innerRatio
                val p = Offset(centre.x + r * cos(angle).toFloat(), centre.y + r * sin(angle).toFloat())
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        val check = Path().apply {
            moveTo(centre.x - 28 * unit, centre.y + 1 * unit)
            lineTo(centre.x - 8 * unit, centre.y + 20 * unit)
            lineTo(centre.x + 30 * unit, centre.y - 20 * unit)
        }
        val shadow = Offset(0f, 3 * unit)
        fun layer(brush: Brush, offset: Offset) {
            val outer = star(88 * unit).apply { translate(offset) }
            val inner = star(66 * unit).apply { translate(offset) }
            val mark = Path().apply { addPath(check, offset) }
            drawPath(outer, brush, style = Stroke(11 * unit, join = StrokeJoin.Miter))
            drawPath(inner, brush, style = Stroke(4 * unit, join = StrokeJoin.Miter))
            drawPath(mark, brush, style = Stroke(11 * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        layer(Brush.linearGradient(listOf(Shadow, Shadow)), shadow)
        layer(gold, Offset.Zero)
    }
}
