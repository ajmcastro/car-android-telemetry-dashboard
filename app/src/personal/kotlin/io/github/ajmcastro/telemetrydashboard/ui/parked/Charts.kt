package io.github.ajmcastro.telemetrydashboard.ui.parked

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.domain.trips.Stretch
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripAlert
import io.github.ajmcastro.telemetrydashboard.ui.components.body
import java.util.Date
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Where a value lies between empty and full, or cold and hot. Position first, the number stands beside it.
 *
 * @param attention the part of the scale where an alert begins.
 * @param filled from the start to the value, for an amount. Otherwise one mark, for a temperature.
 */
@Composable
fun RangeBar(value: Double?, scale: ClosedFloatingPointRange<Double>, attention: ClosedFloatingPointRange<Double>, filled: Boolean, modifier: Modifier = Modifier) {
    fun part(v: Double) = ((v - scale.start) / (scale.endInclusive - scale.start)).coerceIn(0.0, 1.0).toFloat()
    // Glides from the last real value to the newest one, and never past it.
    val at by animateFloatAsState(value?.let(::part) ?: 0f, tween(600), label = "bar")
    val colors = MaterialTheme.colorScheme
    val inside = value != null && value in attention
    Canvas(modifier.fillMaxWidth().height(28.dp)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(colors.surfaceContainerHighest, cornerRadius = round)
        val from = part(attention.start) * size.width
        val to = part(attention.endInclusive) * size.width
        if (filled) {
            if (value != null) {
                drawRoundRect(if (inside) colors.tertiary else colors.primary, size = Size(maxOf(at * size.width, size.height), size.height), cornerRadius = round)
            }
            drawLine(colors.onSurface, Offset(to, 0f), Offset(to, size.height), 3.dp.toPx())
        } else {
            drawRoundRect(colors.tertiary.copy(alpha = 0.35f), Offset(from, 0f), Size(to - from, size.height), round)
            if (value != null) {
                val x = (at * size.width).coerceIn(size.height / 2, size.width - size.height / 2)
                drawCircle(colors.surfaceContainer, size.height / 2 + 4.dp.toPx(), Offset(x, size.height / 2))
                drawCircle(if (inside) colors.tertiary else colors.primary, size.height / 2, Offset(x, size.height / 2))
            }
        }
    }
}

/** A value over the time of a trip. Shaded where an alert was active. Touching it reads one moment. */
@Composable
fun TrendChart(title: String, lines: List<Stretch>, unit: (Double) -> String, alerts: List<TripAlert> = emptyList(), fromZero: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    var touched by remember(lines) { mutableStateOf<Long?>(null) }
    val all = remember(lines) { lines.flatten() }
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = colors.onSurface, fontSize = body, fontWeight = FontWeight.SemiBold)
            val nearest = touched?.let { time -> all.minByOrNull { abs(it.first - time) } }
            Text(
                if (nearest == null) (if (all.isEmpty()) "" else stringResource(R.string.chart_hint)) else "${clock(nearest.first)}   ${unit(nearest.second)}",
                color = if (nearest == null) colors.onSurfaceVariant else colors.onSurface, fontSize = body,
            )
        }
        if (all.isEmpty()) {
            Text(stringResource(R.string.chart_empty), Modifier.padding(vertical = 16.dp), color = colors.onSurfaceVariant, fontSize = body)
            return@Column
        }
        val first = all.first().first
        val last = maxOf(all.last().first, first + 1)
        val steps = remember(all) { steps(if (fromZero) 0.0 else all.minOf { it.second }, all.maxOf { it.second }) }
        val measurer = rememberTextMeasurer()
        val style = TextStyle(color = colors.onSurfaceVariant, fontSize = body)
        val marks = steps.map { measurer.measure(unit(it), style) }
        val times = listOf(first, (first + last) / 2, last).map { measurer.measure(clock(it), style) }
        val left = marks.maxOf { it.size.width }
        val spoken = stringResource(R.string.chart_spoken, title, unit(all.minOf { it.second }), unit(all.maxOf { it.second }))
        Canvas(
            Modifier.fillMaxWidth().height(260.dp).padding(top = 12.dp).semantics { contentDescription = spoken }
                .pointerInput(first, last, left) {
                    val gap = 16.dp.toPx()
                    fun time(x: Float) = first + ((x - left - gap) / (size.width - left - gap) * (last - first)).toLong().coerceIn(0, last - first)
                    detectTapGestures { touched = time(it.x) }
                }
                .pointerInput(first, last, left) {
                    val gap = 16.dp.toPx()
                    detectHorizontalDragGestures { change, _ ->
                        touched = first + ((change.position.x - left - gap) / (size.width - left - gap) * (last - first)).toLong().coerceIn(0, last - first)
                    }
                },
        ) {
            val x0 = left + 16.dp.toPx()
            val y0 = marks[0].size.height / 2f
            val y1 = size.height - times[0].size.height - 18.dp.toPx()
            fun x(time: Long) = x0 + (time - first).toFloat() / (last - first) * (size.width - x0)
            fun y(value: Double) = y1 - ((value - steps.first()) / (steps.last() - steps.first())).toFloat() * (y1 - y0)
            steps.forEachIndexed { i, step ->
                drawLine(colors.surfaceContainerHighest, Offset(x0, y(step)), Offset(size.width, y(step)), 1.dp.toPx())
                drawText(marks[i], topLeft = Offset((left - marks[i].size.width).toFloat(), y(step) - marks[i].size.height / 2f))
            }
            for (alert in alerts) {
                val from = x(alert.from.coerceIn(first, last))
                val width = maxOf(x(alert.to.coerceIn(first, last)) - from, 4.dp.toPx())
                drawRect(colors.tertiary.copy(alpha = 0.28f), Offset(from, y0), Size(width, y1 - y0))
                drawRect(colors.tertiary, Offset(from, y0), Size(width, 4.dp.toPx()))
            }
            for (line in lines) {
                if (line.size == 1) {
                    drawCircle(colors.primary, 2.dp.toPx(), Offset(x(line[0].first), y(line[0].second)))
                    continue
                }
                val path = Path()
                line.forEachIndexed { i, (time, value) -> if (i == 0) path.moveTo(x(time), y(value)) else path.lineTo(x(time), y(value)) }
                drawPath(path, colors.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            touched?.let { time -> all.minByOrNull { abs(it.first - time) } }?.let {
                drawLine(colors.onSurface, Offset(x(it.first), y0), Offset(x(it.first), y1), 2.dp.toPx())
                drawCircle(colors.surfaceContainer, 10.dp.toPx(), Offset(x(it.first), y(it.second)))
                drawCircle(colors.primary, 7.dp.toPx(), Offset(x(it.first), y(it.second)))
            }
            val below = size.height - times[0].size.height
            drawText(times[0], topLeft = Offset(x0, below))
            // The middle only where it doesn't touch its neighbours.
            val middle = (x0 + size.width - times[1].size.width) / 2
            if (middle > x0 + times[0].size.width + 24.dp.toPx()) drawText(times[1], topLeft = Offset(middle, below))
            drawText(times[2], topLeft = Offset(size.width - times[2].size.width, below))
        }
    }
}

/** Three to five round numbers that hold all values. */
internal fun steps(low: Double, high: Double): List<Double> {
    val span = maxOf(high - low, 1.0)
    val rough = span / 3
    val power = 10.0.pow(floor(log10(rough)))
    val step = maxOf(listOf(1.0, 2.0, 5.0, 10.0).first { it * power >= rough } * power, 1.0)
    val from = floor(low / step).toInt()
    val to = maxOf(ceil(high / step).toInt(), from + 1)
    return (from..to).map { it * step }
}

@Composable
fun clock(time: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(time))
