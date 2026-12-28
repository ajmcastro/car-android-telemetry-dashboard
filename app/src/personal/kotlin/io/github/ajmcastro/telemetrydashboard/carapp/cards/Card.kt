package io.github.ajmcastro.telemetrydashboard.carapp.cards

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import kotlin.math.cos
import kotlin.math.sin

/** What a card is about. Each has its own colour, and amber is kept for warnings. */
enum class Tone(internal val ink: Int) {
    CAR(0xFF5CC8E8.toInt()), RAIN(0xFF6BA6FF.toInt()), WIND(0xFF6FE3C1.toInt()), AIR(0xFFB9ABFF.toInt()), HEAT(0xFFFFD98A.toInt()),
}

/** The picture on a card. Parts and heights go from 0 to 1. */
sealed interface Art {
    /** The canopy of the app's sign as a scale. @property mark where a warning begins. */
    data class Dial(val part: Float?, val mark: Float? = null) : Art

    /** A line over time. Null where nothing is known. */
    data class Trace(val heights: List<Float?>, val mark: Float? = null) : Art
    data class Columns(val heights: List<Float?>, val mark: Float? = null) : Art

    /** A straight scale. */
    data class Scale(val part: Float?, val mark: Float? = null, val warm: Boolean = false) : Art

    /** @property needle degrees, clockwise from the top. */
    data class Compass(val needle: Int?) : Art

    /** The car from above. @property from where the wind meets it, in degrees clockwise from its front. */
    data class Wind(val from: Int?) : Art

    /** @property curve the temperature at the left edge, in the middle and at the right edge, so that cards side by side form one line. */
    data class Weather(val sky: Sky?, val night: Boolean, val curve: List<Float>? = null, val celsius: List<Float> = emptyList()) : Art
    data class Gear(val lever: Int?) : Art
    data class Notice(val good: Boolean?) : Art
}

/** One instrument, drawn as a picture. Two equal cards look the same, so an unchanged one isn't drawn again. */
data class Card(
    val name: String, val art: Art, val tone: Tone, val number: String = "", val unit: String = "", val note: String = "", val warning: Boolean = false,
) {
    private val accent get() = if (warning) AMBER else tone.ink

    fun draw(): Bitmap {
        val picture = createBitmap(SIZE, SIZE)
        val canvas = Canvas(picture)
        canvas.withClip(Path().apply { addRoundRect(0f, 0f, WHOLE, WHOLE, CORNER, CORNER, Path.Direction.CW) }) { inside(this) }
        // The edge again, smooth: a clip leaves steps.
        val edge = brush(if (warning) AMBER else accent.faint(0x38), if (warning) 4f else 2f)
        canvas.drawRoundRect(2f, 2f, WHOLE - 2, WHOLE - 2, CORNER - 2, CORNER - 2, edge)
        return picture
    }

    private fun inside(canvas: Canvas) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.shader = LinearGradient(0f, 0f, 0f, WHOLE, SKY, NIGHT, Shader.TileMode.CLAMP)
        canvas.drawPaint(fill)
        fill.shader = RadialGradient(MIDDLE, WHOLE, 190f, accent.faint(0x30), accent.faint(0), Shader.TileMode.CLAMP)
        canvas.drawPaint(fill)

        write(canvas, name, MIDDLE, 34f, 24f, GREY)
        val ink = if (warning) AMBER else WHITE
        when (art) {
            is Art.Dial -> {
                dial(canvas, art)
                write(canvas, number, MIDDLE, 146f, 62f, ink, 130f, bold = true)
                if (number != NOTHING) write(canvas, unit, MIDDLE, 174f, 24f, GREY, 130f)
                write(canvas, note, MIDDLE, 208f, 22f, GREY)
            }
            is Art.Trace -> {
                figure(canvas, 92f, ink)
                trace(canvas, art)
                write(canvas, note, MIDDLE, 122f, 22f, GREY)
            }
            is Art.Columns -> {
                figure(canvas, 92f, ink)
                columns(canvas, art)
                write(canvas, note, MIDDLE, 122f, 22f, GREY)
            }
            is Art.Scale -> {
                figure(canvas, 108f, ink)
                scale(canvas, art)
                write(canvas, note, MIDDLE, 200f, 23f, if (warning) AMBER else GREY)
            }
            is Art.Compass -> {
                compass(canvas, art)
                write(canvas, number, MIDDLE, 146f, 48f, ink, 90f, bold = true)
            }
            is Art.Wind -> {
                wind(canvas, art)
                figure(canvas, 207f, ink, 42f)
            }
            is Art.Weather -> {
                // Without a line below there is more room for the sky.
                val low = if (art.curve == null) 24f else 0f
                if (art.sky == null) {
                    write(canvas, number, MIDDLE, 106f + low, 52f, ink, bold = true)
                } else {
                    sky(canvas, art, 62f, 90f + low)
                    write(canvas, number, 156f, 106f + low, 52f, ink, 108f, bold = true)
                }
                if (art.sky == null) wrap(canvas, note, 156f) else write(canvas, note, MIDDLE, 148f + low * 1.5f, if (art.curve == null) 24f else 22f, WHITE)
                curve(canvas, art)
            }
            is Art.Gear -> {
                write(canvas, number, MIDDLE, 142f, 104f, ink, bold = true)
                lever(canvas, art)
            }
            is Art.Notice -> {
                notice(canvas, art)
                wrap(canvas, note, 164f)
            }
        }
    }

    /** The number with its unit behind it, both in the middle. */
    private fun figure(canvas: Canvas, y: Float, ink: Int, size: Float = 54f) {
        val unit = if (number == NOTHING) "" else unit
        val large = pen(size, ink, true)
        val small = pen(size * 0.44f, GREY, false)
        val space = if (unit.isEmpty()) 0f else 6f
        val factor = (ROOM / (large.measureText(number) + space + small.measureText(unit))).coerceAtMost(1f)
        large.textSize *= factor
        small.textSize *= factor
        val x = MIDDLE - (large.measureText(number) + space + small.measureText(unit)) / 2
        canvas.drawText(number, x, y, large)
        canvas.drawText(unit, x + large.measureText(number) + space, y, small)
    }

    private fun dial(canvas: Canvas, art: Art.Dial) {
        fun arc(from: Float, sweep: Float, brush: Paint) = canvas.drawArc(MIDDLE - 84, 56f, MIDDLE + 84, 224f, from, sweep, false, brush)
        arc(START, SWEEP, brush(TRACK, 14f))
        val part = art.part?.coerceIn(0f, 1f)
        if (part != null) {
            val glow = brush(accent.faint(0x0A), 0f)
            for (width in 16..40 step 4) arc(START, SWEEP * part, glow.apply { strokeWidth = width.toFloat() })
            val line = brush(WHITE, 14f)
            line.shader = LinearGradient(MIDDLE - 84, 0f, MIDDLE + 84, 0f, accent.deep(), accent, Shader.TileMode.CLAMP)
            arc(START, SWEEP * part, line)
            val end = Math.toRadians((START + SWEEP * part).toDouble())
            canvas.drawCircle(MIDDLE + 84 * cos(end).toFloat(), 140 + 84 * sin(end).toFloat(), 5f, solid(WHITE))
        }
        art.mark?.let { arc(START + SWEEP * it - 1.5f, 3f, brush(AMBER, 14f).apply { strokeCap = Paint.Cap.BUTT }) }
    }

    private fun trace(canvas: Canvas, art: Art.Trace) {
        if (art.heights.count { it != null } < 2) return base(canvas)
        val step = WHOLE / (art.heights.size - 1)
        val line = Path()
        val area = Path()
        var last: Pair<Float, Float>? = null
        fun close() = last?.let { area.lineTo(it.first, WHOLE); area.close() }
        art.heights.forEachIndexed { i, height ->
            if (height == null) {
                close()
                last = null
                return@forEachIndexed
            }
            val x = i * step
            val y = LOW - (LOW - HIGH) * height.coerceIn(0f, 1f)
            val before = last
            if (before == null) {
                line.moveTo(x, y)
                area.moveTo(x, WHOLE)
                area.lineTo(x, y)
            } else {
                val half = (before.first + x) / 2
                line.cubicTo(half, before.second, half, y, x, y)
                area.cubicTo(half, before.second, half, y, x, y)
            }
            last = x to y
        }
        close()
        canvas.drawPath(area, solid(WHITE).apply { shader = LinearGradient(0f, HIGH, 0f, WHOLE, accent.faint(0x70), accent.faint(0x08), Shader.TileMode.CLAMP) })
        canvas.drawPath(line, brush(accent, 4f))
        art.mark?.let { mark(canvas, LOW - (LOW - HIGH) * it) }
    }

    private fun columns(canvas: Canvas, art: Art.Columns) {
        val step = ROOM / art.heights.size
        val paint = solid(WHITE)
        art.heights.forEachIndexed { i, height ->
            val x = (WHOLE - ROOM) / 2 + i * step
            val top = LOW - (LOW - HIGH) * (height ?: 0f).coerceIn(0f, 1f)
            // Also nothing has a foot, so that one sees where time goes on.
            paint.shader = null
            paint.color = TRACK
            canvas.drawRoundRect(x + 2, LOW - 4, x + step - 2, LOW, 2f, 2f, paint)
            if (height != null && height > 0f) {
                paint.color = WHITE
                paint.shader = LinearGradient(0f, HIGH, 0f, LOW, accent, accent.deep(), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(x + 2, top.coerceAtMost(LOW - 6), x + step - 2, LOW, 4f, 4f, paint)
            }
        }
        art.mark?.let { mark(canvas, LOW - (LOW - HIGH) * it) }
    }

    private fun mark(canvas: Canvas, y: Float) {
        val paint = solid(AMBER)
        var x = 12f
        while (x < WHOLE - 12) {
            canvas.drawRoundRect(x, y - 1.5f, x + 8, y + 1.5f, 1.5f, 1.5f, paint)
            x += 14
        }
    }

    private fun base(canvas: Canvas) = canvas.drawRoundRect(12f, LOW - 4, WHOLE - 12, LOW, 2f, 2f, solid(TRACK))

    private fun scale(canvas: Canvas, art: Art.Scale) {
        val left = 20f
        val long = WHOLE - 2 * left
        val y = 146f
        fun bar(to: Float, paint: Paint) = canvas.drawRoundRect(left, y - 7, left + long * to, y + 7, 7f, 7f, paint)
        bar(1f, solid(TRACK))
        val part = art.part?.coerceIn(0f, 1f)
        if (art.warm) {
            bar(1f, solid(WHITE).apply { shader = LinearGradient(left, 0f, left + long, 0f, HEAT, null, Shader.TileMode.CLAMP) })
        } else if (part != null) {
            bar(part.coerceAtLeast(0.08f), solid(WHITE).apply { shader = LinearGradient(left, 0f, left + long, 0f, accent.deep(), accent, Shader.TileMode.CLAMP) })
        }
        art.mark?.let { canvas.drawRoundRect(left + long * it - 2, y - 14, left + long * it + 2, y + 14, 2f, 2f, solid(AMBER)) }
        if (part != null) {
            val x = left + long * part.coerceAtLeast(if (art.warm) 0f else 0.04f)
            canvas.drawCircle(x, y, 12f, solid(NIGHT))
            canvas.drawCircle(x, y, 9f, solid(WHITE))
        }
    }

    private fun ring(canvas: Canvas, y: Float, radius: Float) {
        canvas.drawCircle(MIDDLE, y, radius, brush(TRACK, 10f))
        for (i in 0 until 24) canvas.withRotation(i * 15f, MIDDLE, y) {
            drawLine(MIDDLE, y - radius + 9, MIDDLE, y - radius + if (i % 6 == 0) 18 else 13, brush(GREY.faint(0x90), 2f))
        }
    }

    private fun compass(canvas: Canvas, art: Art.Compass) {
        ring(canvas, 128f, 76f)
        if (art.needle == null) return
        // The car points up, so the rose turns.
        canvas.withRotation(-art.needle.toFloat(), MIDDLE, 128f) {
            drawPath(triangle(MIDDLE, 40f, 13f, 22f), solid(CORAL))
            write(this, "N", MIDDLE, 90f, 22f, WHITE, bold = true)
        }
    }

    private fun wind(canvas: Canvas, art: Art.Wind) {
        val y = 106f
        ring(canvas, y, 56f)
        canvas.drawRoundRect(MIDDLE - 12, y - 24, MIDDLE + 12, y + 24, 10f, 10f, solid(WHITE))
        canvas.drawRoundRect(MIDDLE - 8, y - 12, MIDDLE + 8, y - 4, 3f, 3f, solid(NIGHT))
        canvas.drawRoundRect(MIDDLE - 8, y + 10, MIDDLE + 8, y + 16, 3f, 3f, solid(NIGHT))
        if (art.from == null) return
        canvas.withRotation(art.from.toFloat(), MIDDLE, y) {
            val arc = brush(accent, 10f)
            drawArc(MIDDLE - 56, y - 56, MIDDLE + 56, y + 56, 245f, 50f, false, arc)
            withRotation(180f, MIDDLE, y - 41) { drawPath(triangle(MIDDLE, y - 52, 13f, 24f), solid(accent)) }
        }
    }

    private fun triangle(x: Float, top: Float, half: Float, high: Float) =
        Path().apply { moveTo(x, top); lineTo(x + half, top + high); lineTo(x, top + high * 0.75f); lineTo(x - half, top + high); close() }

    private fun curve(canvas: Canvas, art: Art.Weather) {
        val curve = art.curve ?: return
        val (left, middle, right) = curve.map { 208f - 40f * it.coerceIn(0f, 1f) }
        val line = Path().apply {
            moveTo(0f, left)
            // Its edges lie half way to the neighbours, so the lines of two cards meet with the same slope.
            quadTo(MIDDLE, middle, WHOLE, right)
        }
        val inks = art.celsius.map(::heat).toIntArray()
        val area = Path(line).apply { lineTo(WHOLE, WHOLE); lineTo(0f, WHOLE); close() }
        canvas.drawPath(area, solid(WHITE).apply { shader = LinearGradient(0f, 0f, WHOLE, 0f, inks.map { it.faint(0x38) }.toIntArray(), null, Shader.TileMode.CLAMP) })
        canvas.drawPath(line, brush(WHITE, 5f).apply { strokeCap = Paint.Cap.BUTT; shader = LinearGradient(0f, 0f, WHOLE, 0f, inks, null, Shader.TileMode.CLAMP) })
        canvas.drawCircle(MIDDLE, (left + 2 * middle + right) / 4, 7f, solid(WHITE))
    }

    private fun lever(canvas: Canvas, art: Art.Gear) {
        "PRND".forEachIndexed { i, letter ->
            val x = 37f + i * 50
            if (i == art.lever) canvas.drawRoundRect(x - 21, 170f, x + 21, 208f, 14f, 14f, solid(accent))
            write(canvas, letter.toString(), x, 199f, 28f, if (i == art.lever) NIGHT else GREY, bold = true)
        }
    }

    private fun notice(canvas: Canvas, art: Art.Notice) {
        val y = 92f
        val ink = when (art.good) {
            true -> GREEN
            false -> AMBER
            null -> GREY
        }
        canvas.drawCircle(MIDDLE, y, 40f, solid(ink.faint(0x28)))
        canvas.drawCircle(MIDDLE, y, 40f, brush(ink, 5f))
        val line = brush(ink, 8f)
        when (art.good) {
            true -> canvas.drawPath(Path().apply { moveTo(MIDDLE - 17, y + 1); lineTo(MIDDLE - 5, y + 14); lineTo(MIDDLE + 18, y - 13) }, line)
            false -> {
                canvas.drawLine(MIDDLE, y - 19, MIDDLE, y + 4, line)
                canvas.drawCircle(MIDDLE, y + 19, 5f, solid(ink))
            }
            null -> for (i in -1..1) canvas.drawCircle(MIDDLE + i * 15, y, 5f, solid(ink))
        }
    }

    // The sky, small and in colour.

    private fun sky(canvas: Canvas, art: Art.Weather, x: Float, y: Float) {
        when (art.sky) {
            null -> Unit
            Sky.CLEAR -> if (art.night) moon(canvas, x, y, 28f) else sun(canvas, x, y, 19f)
            Sky.PARTLY_CLOUDY -> {
                if (art.night) moon(canvas, x + 14, y - 14, 18f) else sun(canvas, x + 14, y - 14, 13f)
                cloud(canvas, x - 4, y + 8, 0.85f)
            }
            Sky.CLOUDY -> {
                cloud(canvas, x + 12, y - 10, 0.65f, dim = true)
                cloud(canvas, x - 4, y + 6, 0.9f)
            }
            Sky.FOG -> {
                cloud(canvas, x, y - 12, 0.8f)
                for (i in 0..2) canvas.drawLine(x - 28 + i * 6, y + 12 + i * 10, x + 28 - i * 4, y + 12 + i * 10, brush(CLOUD, 5f))
            }
            else -> {
                cloud(canvas, x, y - 12, 0.85f, dim = art.sky == Sky.HEAVY_RAIN || art.sky == Sky.THUNDERSTORM)
                when (art.sky) {
                    Sky.SNOW -> for (i in -1..1) canvas.drawCircle(x + i * 17, y + if (i == 0) 29 else 20, 5f, solid(WHITE))
                    Sky.THUNDERSTORM -> canvas.drawPath(
                        Path().apply { moveTo(x + 6, y + 4); lineTo(x - 10, y + 24); lineTo(x - 1, y + 24); lineTo(x - 7, y + 42); lineTo(x + 13, y + 17); lineTo(x + 3, y + 17); close() },
                        solid(SUN),
                    )
                    else -> {
                        val drops = if (art.sky == Sky.DRIZZLE) 2 else 3
                        val long = if (art.sky == Sky.HEAVY_RAIN) 20 else if (art.sky == Sky.DRIZZLE) 7 else 13
                        for (i in 0 until drops) {
                            val at = x + (i - (drops - 1) / 2f) * 17
                            canvas.drawLine(at + 3, y + 15, at + 3 - long * 0.35f, y + 15 + long, brush(Tone.RAIN.ink, 5f))
                        }
                        if (art.sky == Sky.FREEZING_RAIN) canvas.drawCircle(x, y + 38, 4f, solid(WHITE))
                    }
                }
            }
        }
    }

    private fun sun(canvas: Canvas, x: Float, y: Float, radius: Float) {
        canvas.drawCircle(x, y, radius * 2.2f, solid(WHITE).apply { shader = RadialGradient(x, y, radius * 2.2f, SUN.faint(0x60), SUN.faint(0), Shader.TileMode.CLAMP) })
        for (i in 0 until 8) canvas.withRotation(i * 45f, x, y) { drawLine(x, y - radius * 1.4f, x, y - radius * 1.75f, brush(SUN, radius / 4.5f)) }
        canvas.drawCircle(x, y, radius, solid(SUN))
    }

    private fun moon(canvas: Canvas, x: Float, y: Float, radius: Float) {
        val shadow = Path().apply { addCircle(x + radius * 0.5f, y - radius * 0.35f, radius * 0.85f, Path.Direction.CW) }
        canvas.drawPath(Path().apply { addCircle(x, y, radius, Path.Direction.CW); op(shadow, Path.Op.DIFFERENCE) }, solid(MOON))
    }

    private fun cloud(canvas: Canvas, x: Float, y: Float, scale: Float, dim: Boolean = false) {
        val shape = Path().apply {
            addCircle(x - 18 * scale, y + 6 * scale, 15 * scale, Path.Direction.CW)
            addCircle(x + 2 * scale, y - 6 * scale, 21 * scale, Path.Direction.CW)
            addCircle(x + 22 * scale, y + 7 * scale, 14 * scale, Path.Direction.CW)
            addRoundRect(x - 33 * scale, y + 2 * scale, x + 36 * scale, y + 21 * scale, 10 * scale, 10 * scale, Path.Direction.CW)
        }
        val (top, low) = if (dim) 0xFF9FB1BD.toInt() to 0xFF6C808D.toInt() else 0xFFF2F6F8.toInt() to 0xFFB4C5CF.toInt()
        canvas.drawPath(shape, solid(WHITE).apply { shader = LinearGradient(0f, y - 26 * scale, 0f, y + 21 * scale, top, low, Shader.TileMode.CLAMP) })
    }

    // Words

    private fun wrap(canvas: Canvas, words: String, from: Float) {
        val paint = pen(22f, WHITE, false)
        val lines = mutableListOf("")
        for (word in words.split(' ')) {
            val longer = (lines.last() + " " + word).trim()
            if (paint.measureText(longer) <= ROOM) lines[lines.lastIndex] = longer else lines += word
        }
        lines.take(3).forEachIndexed { i, line -> write(canvas, line, MIDDLE, from + i * 24, 22f, WHITE) }
    }

    private fun write(canvas: Canvas, words: String, x: Float, y: Float, size: Float, ink: Int, room: Float = ROOM, bold: Boolean = false) {
        val paint = pen(size, ink, bold).apply { textAlign = Paint.Align.CENTER }
        val width = paint.measureText(words)
        if (width > room) paint.textSize *= room / width
        canvas.drawText(words, x, y, paint)
    }

    private fun pen(size: Float, ink: Int, bold: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = size
        typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
    }

    private fun solid(ink: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }

    private fun brush(ink: Int, width: Float) = solid(ink).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = width
    }

    companion object {
        /** Pixels. As large as the car shows it, eight in a row. */
        const val SIZE = 224

        /** Stands for a missing number. It has no unit. */
        const val NOTHING = "–"
        private const val WHOLE = SIZE.toFloat()
        private const val MIDDLE = WHOLE / 2
        private const val ROOM = 200f
        private const val CORNER = 28f

        // The canopy. Degrees go clockwise from three o'clock.
        private const val START = 160f
        private const val SWEEP = 220f

        // Where charts begin and end.
        private const val HIGH = 134f
        private const val LOW = 206f

        // As on the parked screens at night.
        private const val SKY = 0xFF1C3546.toInt()
        private const val NIGHT = 0xFF0B1620.toInt()
        private const val TRACK = 0xFF2B4252.toInt()
        private const val WHITE = 0xFFF2F6F8.toInt()
        private const val GREY = 0xFFA9BBC6.toInt()
        private const val CLOUD = 0xFFC9D6DE.toInt()
        private const val AMBER = 0xFFFFB454.toInt()
        private const val GREEN = 0xFF74DDA8.toInt()
        private const val CORAL = 0xFFFF8A7A.toInt()
        private const val SUN = 0xFFFFD25E.toInt()
        private const val MOON = 0xFFDCE4F5.toInt()

        /** From -10 to 40 °C in five steps. */
        private val HEAT = intArrayOf(0xFF8FA8FF.toInt(), 0xFF62C4F5.toInt(), 0xFF74DDA8.toInt(), 0xFFFFD98A.toInt(), 0xFFFF8A7A.toInt())

        private fun heat(celsius: Float): Int {
            val at = ((celsius + 10) / 50 * (HEAT.size - 1)).coerceIn(0f, HEAT.size - 1.001f)
            val low = HEAT[at.toInt()]
            val high = HEAT[at.toInt() + 1]
            val part = at - at.toInt()
            fun mix(shift: Int) = ((low shr shift and 0xFF) + ((high shr shift and 0xFF) - (low shr shift and 0xFF)) * part).toInt() shl shift
            return 0xFF000000.toInt() or mix(16) or mix(8) or mix(0)
        }

        private fun Int.faint(alpha: Int) = this and 0x00FFFFFF or (alpha shl 24)

        /** The darker end of a gradient. */
        private fun Int.deep(): Int = 0xFF000000.toInt() or ((this shr 16 and 0xFF) * 9 / 20 shl 16) or ((this shr 8 and 0xFF) * 12 / 20 shl 8) or ((this and 0xFF) * 14 / 20)
    }
}
