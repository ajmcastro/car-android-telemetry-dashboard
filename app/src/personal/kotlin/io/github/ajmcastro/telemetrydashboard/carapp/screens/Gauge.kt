package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import kotlin.math.cos
import kotlin.math.sin

/** A number, inside a dial if it has a scale. Drawn in one colour, because the host puts its own over it. */
data class Gauge(val number: String, val scale: Scale? = null) {
    /** @property filled as a tank is, or else only a mark on the scale. */
    data class Scale(val part: Float, val filled: Boolean)

    fun draw(): Bitmap {
        val picture = createBitmap(SIZE, SIZE)
        val canvas = Canvas(picture)
        val middle = SIZE / 2f
        val radius = middle - STROKE
        if (scale != null) {
            val part = scale.part.coerceIn(0f, 1f)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = STROKE
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(FAINT, 255, 255, 255)
            }
            fun arc(sweep: Float) = canvas.drawArc(middle - radius, middle - radius, middle + radius, middle + radius, START, sweep, false, line)
            arc(SWEEP)
            line.color = Color.WHITE
            if (scale.filled) {
                if (part > 0) arc(SWEEP * part)
            } else {
                val angle = Math.toRadians((START + SWEEP * part).toDouble())
                line.style = Paint.Style.FILL
                canvas.drawCircle(middle + radius * cos(angle).toFloat(), middle + radius * sin(angle).toFloat(), STROKE, line)
            }
        }
        val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = SIZE * if (scale == null) 0.6f else 0.42f
        }
        val room = SIZE * if (scale == null) 0.98f else 0.66f
        val width = words.measureText(number)
        if (width > room) words.textSize *= room / width
        canvas.drawText(number, middle, middle - (words.ascent() + words.descent()) / 2, words)
        return picture
    }

    private companion object {
        /** Pixels. Six of them go to the host at once. */
        const val SIZE = 160
        const val STROKE = 13f
        const val FAINT = 80

        // Degrees, clockwise from three o'clock. Open at the bottom, like the dials of a car.
        const val START = 135f
        const val SWEEP = 270f
    }
}
