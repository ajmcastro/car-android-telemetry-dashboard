package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import kotlin.math.cos
import kotlin.math.sin

/**
 * The instruments in one picture: the canopy of the app's sign is the fuel gauge, and below its horizon stand three more values.
 *
 * Dark by day too, like the dials of a car, so it brings its own background.
 */
data class Panel(val fuel: Dial, val others: List<Value>) {
    /** @property part of the scale from 0 to 1, or null to leave the scale empty. */
    data class Dial(val name: String, val number: String, val note: String, val part: Float?, val warning: Boolean)
    data class Value(val name: String, val number: String, val unit: String = "", val warning: Boolean = false)

    fun draw(): Bitmap {
        val picture = createBitmap(SIZE, SIZE)
        val canvas = Canvas(picture)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val whole = SIZE.toFloat()

        fill.shader = LinearGradient(0f, 0f, 0f, whole, intArrayOf(SKY, NIGHT, NIGHT), floatArrayOf(0f, 0.68f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, whole, whole, CORNER, CORNER, fill)
        // Light behind the horizon.
        val light = if (fuel.warning) AMBER else CYAN
        fill.shader = RadialGradient(MIDDLE, HORIZON, 210f, light and 0x00FFFFFF or 0x40000000, light and 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, whole, HORIZON, fill)

        canopy(canvas)
        write(canvas, fuel.number, MIDDLE, 238f, 128f, if (fuel.warning) AMBER else WHITE, 230f, bold = true)
        write(canvas, fuel.name, MIDDLE, 120f, 32f, GREY, 240f)
        write(canvas, fuel.note, MIDDLE, 282f, 34f, GREY, 240f)

        fill.shader = LinearGradient(24f, 0f, whole - 24f, 0f, intArrayOf(light and 0x00FFFFFF, light, light and 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        canvas.drawRect(24f, HORIZON - 1.5f, whole - 24f, HORIZON + 1.5f, fill)

        others.forEachIndexed { i, value ->
            val x = whole * (2 * i + 1) / (2 * others.size)
            write(canvas, value.name, x, 360f, 30f, GREY, 150f)
            write(canvas, value.number, x, 420f, 62f, if (value.warning) AMBER else WHITE, 150f, bold = true)
            write(canvas, value.unit, x, 456f, 30f, GREY, 150f)
        }
        return picture
    }

    private fun canopy(canvas: Canvas) {
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        fun arc(sweep: Float, width: Float) {
            line.strokeWidth = width
            canvas.drawArc(MIDDLE - RADIUS, CENTER - RADIUS, MIDDLE + RADIUS, CENTER + RADIUS, START, sweep, false, line)
        }
        line.color = TRACK
        arc(SWEEP, 24f)
        val part = fuel.part?.coerceIn(0f, 1f) ?: return
        val (from, to) = if (fuel.warning) AMBER_DEEP to AMBER else CYAN_DEEP to CYAN
        // Many faint lines make the glow. A blur would need more time than all the rest.
        line.color = to and 0x00FFFFFF or 0x07000000
        for (width in 26..60 step 3) arc(SWEEP * part, width.toFloat())
        line.color = WHITE
        line.shader = LinearGradient(MIDDLE - RADIUS, 0f, MIDDLE + RADIUS, 0f, from, to, Shader.TileMode.CLAMP)
        arc(SWEEP * part, 24f)
        line.shader = null

        val end = Math.toRadians((START + SWEEP * part).toDouble())
        line.style = Paint.Style.FILL
        line.color = WHITE
        canvas.drawCircle(MIDDLE + RADIUS * cos(end).toFloat(), CENTER + RADIUS * sin(end).toFloat(), 8f, line)

        // Quarters of the tank.
        line.style = Paint.Style.STROKE
        line.strokeWidth = 3f
        line.color = GREY and 0x00FFFFFF or 0x90000000.toInt()
        for (i in 0..4) {
            val angle = Math.toRadians((START + SWEEP * i / 4).toDouble())
            val x = cos(angle).toFloat()
            val y = sin(angle).toFloat()
            canvas.drawLine(MIDDLE + (RADIUS - 32) * x, CENTER + (RADIUS - 32) * y, MIDDLE + (RADIUS - 22) * x, CENTER + (RADIUS - 22) * y, line)
        }
    }

    private fun write(canvas: Canvas, words: String, x: Float, y: Float, size: Float, ink: Int, room: Float, bold: Boolean = false) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textAlign = Paint.Align.CENTER
            textSize = size
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        }
        val width = paint.measureText(words)
        if (width > room) paint.textSize *= room / width
        canvas.drawText(words, x, y, paint)
    }

    private companion object {
        /** Pixels. The most a host shows beside rows. */
        const val SIZE = 480
        const val CORNER = 36f
        const val MIDDLE = SIZE / 2f
        const val HORIZON = 318f

        // The canopy. Degrees go clockwise from three o'clock.
        const val CENTER = 236f
        const val RADIUS = 188f
        const val START = 170f
        const val SWEEP = 200f

        // As on the parked screens at night.
        const val SKY = 0xFF1C3546.toInt()
        const val NIGHT = 0xFF0B1620.toInt()
        const val TRACK = 0xFF2B4252.toInt()
        const val WHITE = 0xFFF2F6F8.toInt()
        const val GREY = 0xFFA9BBC6.toInt()
        const val CYAN = 0xFF5CC8E8.toInt()
        const val CYAN_DEEP = 0xFF1F7FA6.toInt()
        const val AMBER = 0xFFFFB454.toInt()
        const val AMBER_DEEP = 0xFFC46A1A.toInt()
    }
}
