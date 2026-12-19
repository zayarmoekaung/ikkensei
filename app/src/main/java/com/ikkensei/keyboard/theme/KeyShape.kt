package com.ikkensei.keyboard.theme

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The outline of a key.
 * @param filling whether it reaches into the corners, where small labels are
 * @param wide whether it still looks right when stretched, as on the space bar. The others become a pill there.
 * @param labelDrop how far the middle of the label is below the middle of the key, as a part of the height
 */
enum class KeyShape(val filling: Boolean = false, private val wide: Boolean = true, val labelDrop: Float = 0f) {
    ROUNDED(filling = true),
    SQUARE(filling = true),
    SOFT(filling = true),
    PILL,
    CIRCLE(wide = false),
    CUT(filling = true),
    HEXAGON,
    DIAMOND(wide = false),
    TICKET,
    CAT(labelDrop = 0.1f),
    GHOST(labelDrop = -0.02f),
    CLOUD(labelDrop = 0.08f),
    HEART(wide = false, labelDrop = -0.04f),
    STAR(wide = false, labelDrop = 0.03f),
    FLOWER(wide = false);

    /** @param dp pixels in a dp */
    fun path(box: RectF, dp: Float): Path {
        val w = box.width()
        val h = box.height()
        val path = Path()
        if (w <= 0 || h <= 0) return path
        if (!wide && w > h * 1.5f) return PILL.path(box, dp)

        fun x(part: Float) = box.left + w * part
        fun y(part: Float) = box.top + h * part
        fun round(radius: Float) = path.addRoundRect(box, radius, radius, Path.Direction.CW)
        fun polygon(vararg points: Pair<Float, Float>) {
            points.forEachIndexed { i, (a, b) -> if (i == 0) path.moveTo(a, b) else path.lineTo(a, b) }
            path.close()
        }
        // For shapes that only look right when they are as wide as they are high
        val r = min(w, h) / 2
        val cx = box.centerX()
        val cy = box.centerY()
        fun around(degrees: Int, radius: Float) =
            cx + (cos(degrees * PI / 180) * radius).toFloat() to cy + (sin(degrees * PI / 180) * radius).toFloat()

        when (this) {
            ROUNDED -> round(min(8 * dp, r))
            SQUARE -> round(min(1.5f * dp, r))
            SOFT -> round(min(14 * dp, r))
            PILL -> round(r)
            CIRCLE -> path.addCircle(cx, cy, r, Path.Direction.CW)
            CUT -> {
                val c = min(8 * dp, r * 0.6f)
                polygon(
                    box.left + c to box.top, box.right - c to box.top, box.right to box.top + c, box.right to box.bottom - c,
                    box.right - c to box.bottom, box.left + c to box.bottom, box.left to box.bottom - c, box.left to box.top + c,
                )
            }
            HEXAGON -> if (w > h * 1.2f) {
                val c = h * 0.28f
                polygon(
                    box.left + c to box.top, box.right - c to box.top, box.right to cy,
                    box.right - c to box.bottom, box.left + c to box.bottom, box.left to cy,
                )
            } else {
                polygon(
                    cx to box.top, box.right to y(0.22f), box.right to y(0.78f),
                    cx to box.bottom, box.left to y(0.78f), box.left to y(0.22f),
                )
            }
            DIAMOND -> polygon(cx to box.top, box.right to cy, cx to box.bottom, box.left to cy)
            TICKET -> {
                val c = min(7 * dp, r * 0.5f)
                fun bite(a: Float, b: Float, from: Float) = path.arcTo(RectF(a - c, b - c, a + c, b + c), from, -90f)
                path.moveTo(box.left + c, box.top)
                bite(box.right, box.top, 180f)
                bite(box.right, box.bottom, 270f)
                bite(box.left, box.bottom, 0f)
                bite(box.left, box.top, 90f)
                path.close()
            }
            CAT -> {
                val ear = min(w * 0.38f, h * 0.5f)
                val brow = y(0.2f)
                val c = min(min(w, h * 0.8f) * 0.42f, 18 * dp)
                path.moveTo(box.left, brow + c)
                path.lineTo(box.left + ear * 0.08f, box.top)
                path.lineTo(box.left + ear, brow)
                path.lineTo(box.right - ear, brow)
                path.lineTo(box.right - ear * 0.08f, box.top)
                path.lineTo(box.right, brow + c)
                path.lineTo(box.right, box.bottom - c)
                path.quadTo(box.right, box.bottom, box.right - c, box.bottom)
                path.lineTo(box.left + c, box.bottom)
                path.quadTo(box.left, box.bottom, box.left, box.bottom - c)
                path.close()
            }
            GHOST -> {
                val c = min(w / 2, h * 0.5f)
                val waves = (w / h * 4).toInt().coerceAtLeast(3)
                val step = w / waves
                path.moveTo(box.left, y(0.9f))
                path.lineTo(box.left, box.top + c)
                path.quadTo(box.left, box.top, box.left + c, box.top)
                path.lineTo(box.right - c, box.top)
                path.quadTo(box.right, box.top, box.right, box.top + c)
                path.lineTo(box.right, y(0.9f))
                for (i in 0 until waves) {
                    val from = box.right - i * step
                    path.quadTo(from - step * 0.25f, y(1.08f), from - step * 0.5f, y(0.91f))
                    path.quadTo(from - step * 0.75f, y(0.78f), from - step, y(0.9f))
                }
                path.close()
            }
            CLOUD -> {
                path.moveTo(x(0.2f), box.bottom)
                path.cubicTo(x(-0.06f), box.bottom, x(-0.06f), y(0.42f), x(0.17f), y(0.4f))
                path.cubicTo(x(0.14f), y(0.02f), x(0.46f), y(-0.1f), x(0.55f), y(0.2f))
                path.cubicTo(x(0.74f), y(0.02f), x(0.92f), y(0.18f), x(0.86f), y(0.42f))
                path.cubicTo(x(1.06f), y(0.46f), x(1.04f), box.bottom, x(0.8f), box.bottom)
                path.close()
            }
            HEART -> {
                path.moveTo(cx, y(0.95f))
                path.cubicTo(x(-0.3f), y(0.52f), x(0.06f), y(-0.12f), cx, y(0.2f))
                path.cubicTo(x(0.94f), y(-0.12f), x(1.3f), y(0.52f), cx, y(0.95f))
                path.close()
            }
            // Fat, so that a letter fits
            STAR -> polygon(*Array(10) { i -> around(-90 + i * 36, if (i % 2 == 0) r * 1.15f else r * 0.72f) })
            FLOWER -> {
                path.addCircle(cx, cy, r * 0.62f, Path.Direction.CW)
                for (i in 0 until 6) {
                    val (a, b) = around(-90 + i * 60, r * 0.62f)
                    path.op(Path().apply { addCircle(a, b, r * 0.4f, Path.Direction.CW) }, Path.Op.UNION)
                }
            }
        }
        return path
    }
}
