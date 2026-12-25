package io.github.ajmcastro.telemetrydashboard.ui.parked

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import kotlin.random.Random

/** What the sky over the car looks like. */
data class Heaven(
    /** Degrees of the sun above the horizon. */
    val sun: Double,
    /** 0 at the left edge in the morning, 1 at the right edge in the evening. */
    val course: Float,
    /** Null while the weather isn't known. Then the sky shows only the time of day. */
    val sky: Sky?,
)

private class Light(val from: Double, val top: Color, val bottom: Color)

/** The colours of a clear sky, by the height of the sun. */
private val lights = listOf(
    Light(-18.0, Color(0xFF050B14), Color(0xFF10243A)),
    Light(-8.0, Color(0xFF0B1D3A), Color(0xFF34486F)),
    Light(-2.0, Color(0xFF27457A), Color(0xFFE08A5B)),
    Light(4.0, Color(0xFF4A84BE), Color(0xFFF6C98F)),
    Light(14.0, Color(0xFF3E8FD0), Color(0xFFB9DDEE)),
    Light(60.0, Color(0xFF2B7FC9), Color(0xFFA4D6F0)),
)

private fun light(sun: Double): Pair<Color, Color> {
    val above = lights.indexOfFirst { it.from > sun }
    if (above == 0) return lights.first().let { it.top to it.bottom }
    if (above < 0) return lights.last().let { it.top to it.bottom }
    val a = lights[above - 1]
    val b = lights[above]
    val k = ((sun - a.from) / (b.from - a.from)).toFloat()
    return lerp(a.top, b.top, k) to lerp(a.bottom, b.bottom, k)
}

/** How much of the sky the clouds hide. */
private val Sky?.cover
    get() = when (this) {
        null, Sky.CLEAR -> 0f
        Sky.PARTLY_CLOUDY -> 0.25f
        Sky.DRIZZLE -> 0.65f
        Sky.CLOUDY, Sky.RAIN, Sky.SNOW -> 0.75f
        Sky.FOG -> 0.7f
        Sky.HEAVY_RAIN, Sky.FREEZING_RAIN, Sky.THUNDERSTORM -> 0.9f
    }

/**
 * The sky as it is outside, with the car on the horizon. It says nothing that isn't written below it as well.
 *
 * Nothing moves: a calm picture costs the car no power, and only a change of weather changes it.
 */
@Composable
fun Horizon(heaven: Heaven, ground: Color, car: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.clipToBounds()) {
        val (top, bottom) = light(heaven.sun)
        val dayness = ((heaven.sun + 8) / 16).coerceIn(0.0, 1.0).toFloat()
        val grey = lerp(Color(0xFF1A242C), Color(0xFF9FB0BA), dayness)
        val cover = heaven.sky.cover
        val horizon = size.height - 14.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(lerp(top, grey, cover), lerp(bottom, lerp(grey, Color.White, 0.15f), cover)), endY = horizon))

        if (dayness < 0.4f && cover < 0.6f) stars(horizon, (1 - dayness * 2.5f) * (1 - cover))
        light(heaven, horizon, dayness, cover)
        if (cover > 0f) clouds(horizon, cover, lerp(Color(0xFF33424E), Color.White, dayness))
        when (heaven.sky) {
            Sky.DRIZZLE -> rain(horizon, 60, 10.dp.toPx())
            Sky.RAIN -> rain(horizon, 110, 18.dp.toPx())
            Sky.HEAVY_RAIN, Sky.FREEZING_RAIN, Sky.THUNDERSTORM -> rain(horizon, 200, 28.dp.toPx())
            Sky.SNOW -> snow(horizon)
            else -> Unit
        }
        if (heaven.sky == Sky.THUNDERSTORM) bolt(horizon)
        hills(horizon, lerp(lerp(bottom, grey, cover), ground, 0.45f), 46.dp.toPx(), 0.6f)
        hills(horizon, lerp(lerp(bottom, grey, cover), ground, 0.75f), 26.dp.toPx(), 2.4f)
        if (heaven.sky == Sky.FOG) {
            for (i in 0..3) {
                drawRoundRect(
                    Color.White.copy(alpha = 0.10f + 0.12f * dayness), Offset(-20f, horizon - (18 + i * 26).dp.toPx()),
                    Size(size.width + 40f, 16.dp.toPx()), CornerRadius(8.dp.toPx()),
                )
            }
        }
        drawRect(ground, Offset(0f, horizon), Size(size.width, size.height - horizon))
        car(Offset(size.width * 0.5f, horizon), car, ground)
    }
}

private fun DrawScope.stars(horizon: Float, strength: Float) {
    val random = Random(7) // The same stars every night.
    repeat(90) {
        val at = Offset(random.nextFloat() * size.width, random.nextFloat() * horizon * 0.85f)
        drawCircle(Color.White.copy(alpha = strength * (0.25f + 0.6f * random.nextFloat())), (0.8f + random.nextFloat()).dp.toPx(), at)
    }
}

/** Sun or moon on its way from left to right. */
private fun DrawScope.light(heaven: Heaven, horizon: Float, dayness: Float, cover: Float) {
    val radius = 30.dp.toPx()
    val x = size.width * (0.08f + 0.84f * heaven.course)
    if (heaven.sun > -3) {
        val height = (heaven.sun / 65).coerceIn(-0.05, 1.0).toFloat()
        val at = Offset(x, horizon - radius * 0.4f - height * (horizon - radius * 2.4f))
        val warm = lerp(Color(0xFFFFA24D), Color(0xFFFFF1C4), (heaven.sun / 25).coerceIn(0.0, 1.0).toFloat())
        val shine = (1 - cover * 0.95f)
        drawCircle(Brush.radialGradient(listOf(warm.copy(alpha = 0.55f * shine), Color.Transparent), at, radius * 5), radius * 5, at)
        drawCircle(warm.copy(alpha = shine), radius, at)
    } else if (cover < 0.6f) {
        val at = Offset(x, horizon * 0.34f)
        val moon = Color(0xFFE8EEF3).copy(alpha = (1 - dayness) * (1 - cover))
        val shape = Path().apply {
            moveTo(at.x, at.y - radius * 0.8f)
            cubicTo(at.x - radius * 1.5f, at.y - radius * 0.7f, at.x - radius * 1.5f, at.y + radius * 0.9f, at.x + radius * 0.2f, at.y + radius * 0.8f)
            cubicTo(at.x - radius * 0.7f, at.y + radius * 0.5f, at.x - radius * 0.7f, at.y - radius * 0.4f, at.x, at.y - radius * 0.8f)
        }
        drawPath(shape, moon)
    }
}

private fun DrawScope.clouds(horizon: Float, cover: Float, color: Color) {
    val random = Random(3)
    repeat((3 + cover * 9).toInt()) {
        val width = (120 + random.nextInt(170)).dp.toPx()
        val at = Offset(random.nextFloat() * (size.width + width) - width / 2, horizon * (0.08f + random.nextFloat() * 0.42f))
        val tone = color.copy(alpha = 0.28f + 0.22f * random.nextFloat())
        val unit = width / 6
        drawPath(
            Path().apply {
                moveTo(at.x, at.y + unit)
                cubicTo(at.x - unit * 0.9f, at.y + unit, at.x - unit * 0.7f, at.y - unit * 0.3f, at.x + unit * 0.6f, at.y - unit * 0.1f)
                cubicTo(at.x + unit, at.y - unit * 1.5f, at.x + unit * 3f, at.y - unit * 1.5f, at.x + unit * 3.3f, at.y - unit * 0.3f)
                cubicTo(at.x + unit * 5f, at.y - unit * 0.8f, at.x + unit * 5.4f, at.y + unit, at.x + unit * 4.6f, at.y + unit)
                close()
            },
            tone,
        )
    }
}

private fun DrawScope.rain(horizon: Float, drops: Int, length: Float) {
    val random = Random(11)
    repeat(drops) {
        val at = Offset(random.nextFloat() * size.width * 1.1f, random.nextFloat() * horizon)
        drawLine(Color(0xFFD5E6F0).copy(alpha = 0.45f), at, at + Offset(-length * 0.3f, length), 2.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.snow(horizon: Float) {
    val random = Random(13)
    repeat(130) {
        drawCircle(Color.White.copy(alpha = 0.8f), (1.5f + random.nextFloat() * 2).dp.toPx(), Offset(random.nextFloat() * size.width, random.nextFloat() * horizon))
    }
}

private fun DrawScope.bolt(horizon: Float) {
    val x = size.width * 0.72f
    val unit = horizon / 9
    val path = Path().apply {
        moveTo(x, unit * 2)
        lineTo(x - unit * 0.9f, unit * 4.6f)
        lineTo(x + unit * 0.1f, unit * 4.6f)
        lineTo(x - unit * 0.7f, unit * 7)
        lineTo(x + unit * 1.3f, unit * 4)
        lineTo(x + unit * 0.3f, unit * 4)
        lineTo(x + unit * 0.9f, unit * 2)
        close()
    }
    drawPath(path, Color(0xFFFFE08A))
}

private fun DrawScope.hills(horizon: Float, color: Color, height: Float, phase: Float) {
    val path = Path().apply {
        moveTo(0f, horizon + 1)
        val steps = 60
        for (i in 0..steps) {
            val k = i / steps.toFloat()
            val wave = kotlin.math.sin(k * 5.1f + phase) * 0.35f + kotlin.math.sin(k * 11.7f + phase * 2) * 0.15f + 0.5f
            lineTo(size.width * k, horizon - height * wave)
        }
        lineTo(size.width, horizon + 1)
        close()
    }
    drawPath(path, color)
}

/** Any car, seen from the side. No brand. */
private fun DrawScope.car(at: Offset, color: Color, ground: Color) {
    val u = 1.dp.toPx()
    val road = at.y + 2 * u
    val body = Path().apply {
        moveTo(at.x - 62 * u, road - 9 * u)
        cubicTo(at.x - 66 * u, road - 26 * u, at.x - 58 * u, road - 31 * u, at.x - 44 * u, road - 33 * u)
        cubicTo(at.x - 34 * u, road - 47 * u, at.x - 24 * u, road - 51 * u, at.x - 4 * u, road - 51 * u)
        cubicTo(at.x + 16 * u, road - 51 * u, at.x + 24 * u, road - 45 * u, at.x + 35 * u, road - 34 * u)
        cubicTo(at.x + 56 * u, road - 32 * u, at.x + 65 * u, road - 27 * u, at.x + 64 * u, road - 9 * u)
        close()
    }
    drawPath(body, color)
    val window = Path().apply {
        moveTo(at.x - 34 * u, road - 34 * u)
        cubicTo(at.x - 26 * u, road - 45 * u, at.x - 20 * u, road - 46 * u, at.x - 4 * u, road - 46 * u)
        cubicTo(at.x + 10 * u, road - 46 * u, at.x + 17 * u, road - 43 * u, at.x + 25 * u, road - 34 * u)
        close()
    }
    drawPath(window, ground)
    drawLine(color, Offset(at.x - 3 * u, road - 47 * u), Offset(at.x - 3 * u, road - 33 * u), 4 * u)
    for (x in listOf(-38f, 40f)) {
        drawCircle(ground, 14 * u, Offset(at.x + x * u, road - 10 * u))
        drawCircle(color, 10.5f * u, Offset(at.x + x * u, road - 10 * u))
        drawCircle(ground, 4 * u, Offset(at.x + x * u, road - 10 * u))
    }
}
