package dev.orbit.launcher.data

import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

object IconShapes {

    fun path(shape: IconShape, s: Float): Path = Path().apply {
        when (shape) {
            IconShape.SYSTEM, IconShape.CIRCLE -> addCircle(s / 2, s / 2, s / 2, Path.Direction.CW)
            IconShape.SQUARE -> addRect(0f, 0f, s, s, Path.Direction.CW)
            IconShape.ROUNDED_SQUARE -> addRoundRect(0f, 0f, s, s, s * 0.22f, s * 0.22f, Path.Direction.CW)
            IconShape.SQUIRCLE -> superellipse(this, s, 4.2)
            IconShape.TEARDROP -> corners(this, s, 0.5f, 0.5f, 0.12f, 0.5f)
            IconShape.PEBBLE -> corners(this, s, 0.46f, 0.30f, 0.46f, 0.30f)
            IconShape.LEAF -> corners(this, s, 0.12f, 0.5f, 0.12f, 0.5f)
            IconShape.HEXAGON -> {
                for (i in 0 until 6) {
                    val a = PI / 3 * i - PI / 2
                    val x = (s / 2 + s / 2 * cos(a)).toFloat()
                    val y = (s / 2 + s / 2 * sin(a)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
    }

    /** Corner radii as fractions of size: top-left, top-right, bottom-right, bottom-left. */
    private fun corners(p: Path, s: Float, tl: Float, tr: Float, br: Float, bl: Float) {
        val radii = floatArrayOf(tl * s, tl * s, tr * s, tr * s, br * s, br * s, bl * s, bl * s)
        p.addRoundRect(RectF(0f, 0f, s, s), radii, Path.Direction.CW)
    }

    private fun superellipse(p: Path, s: Float, n: Double) {
        val r = s / 2.0
        val steps = 160
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val c = cos(t)
            val sn = sin(t)
            val x = (r + r * sign(c) * abs(c).pow(2 / n)).toFloat()
            val y = (r + r * sign(sn) * abs(sn).pow(2 / n)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }
}

/** Compose [Shape] matching the icon mask, for previews and highlights. */
fun IconShape.toComposeShape(): Shape =
    if (this == IconShape.SYSTEM || this == IconShape.CIRCLE) CircleShape
    else GenericShape { size, _ ->
        addPath(IconShapes.path(this@toComposeShape, size.minDimension).asComposePath())
    }
