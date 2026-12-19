package com.ikkensei.keyboard.ime

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import com.ikkensei.keyboard.theme.KeyFont
import com.ikkensei.keyboard.theme.KeyShape
import com.ikkensei.keyboard.theme.Part
import com.ikkensei.keyboard.theme.Textures

/** Dark or white, whichever is easier to read on [color]. */
internal fun readableOn(color: Int) = if (ColorUtils.calculateLuminance(color or 0xFF000000.toInt()) > 0.4) 0xFF1E1F22.toInt() else -1

/**
 * Everything needed to draw one key, after the theme's styles have been put together.
 * @param shape null fills the whole area, as the keyboard's background does
 * @param picture the user's own picture, if that is the texture
 */
data class KeyLook(
    val color: Int,
    val color2: Int? = null,
    val text: Int = 0,
    val border: Int? = null,
    val borderWidth: Int = 0,
    val glow: Int? = null,
    val depth: Int = 0,
    val shape: KeyShape? = null,
    val texture: String? = null,
    val picture: Bitmap? = null,
    val strength: Int = DEFAULT_STRENGTH,
    val font: KeyFont = KeyFont.NORMAL,
    val textSize: Int = 100,
    val width: Int = 100,
    val height: Int = 100,
) {
    val typeface: Typeface
        get() = when (font) {
            KeyFont.NORMAL -> Typeface.DEFAULT
            KeyFont.BOLD -> Typeface.DEFAULT_BOLD
            KeyFont.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            KeyFont.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            KeyFont.HANDWRITING -> Typeface.create("casual", Typeface.BOLD)
        }

    companion object {
        const val DEFAULT_STRENGTH = 60
    }
}

/**
 * Draws a [KeyLook]: glow, side, face, texture and border.
 *
 * @param dp pixels in a dp. Less than the screen's makes a small copy for previews.
 * @param seed moves the texture, so that keys beside each other don't look like stamps
 * @param maskOnly draws just the outline filled in, which is where a touch shows
 */
class KeyDrawable(
    private val look: KeyLook,
    private val dp: Float,
    private val seed: Int = 0,
    private val maskOnly: Boolean = false,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var path = Path()
    private var face: Shader? = null
    private var pattern: Shader? = null
    private var pressed = false
    private val depth = look.depth * dp

    /** Where the face of the key is, inside the bounds. */
    private val box = RectF()

    override fun onBoundsChange(bounds: Rect) {
        box.set(bounds)
        if (look.shape != null) {
            val spare = bounds.height() - bounds.height() * look.height / ROW_PERCENT_IN_BOUNDS
            val edge = maxOf(look.borderWidth * dp / 2, if (look.glow != null) GLOW_DP * dp else 0f)
            box.inset(edge, edge + maxOf(0f, spare) / 2)
            box.bottom -= depth
        }
        path = look.shape?.path(box, dp) ?: Path().apply { addRect(box, Path.Direction.CW) }
        face = look.color2?.let { LinearGradient(0f, box.top, 0f, box.bottom, look.color, it, Shader.TileMode.CLAMP) }
        pattern = when {
            look.picture != null -> cropped(look.picture)
            look.texture == Textures.GLASS -> LinearGradient(
                0f, box.top, 0f, box.bottom, intArrayOf(0xB3FFFFFF.toInt(), 0x40FFFFFF, 0x00FFFFFF, 0x33000000), floatArrayOf(0f, 0.48f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            look.texture != null -> Textures.tile(look.texture)?.let { tile ->
                BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                    setLocalMatrix(
                        Matrix().apply {
                            setScale(dp / TILE_PIXELS_IN_DP, dp / TILE_PIXELS_IN_DP)
                            postTranslate(Math.floorMod(seed * 37, 64) * dp, Math.floorMod(seed * 23, 64) * dp)
                        },
                    )
                }
            }
            else -> null
        }
    }

    /** Fills the key with the middle of the picture. */
    private fun cropped(picture: Bitmap) = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        val scale = maxOf(box.width() / picture.width, box.height() / picture.height)
        setLocalMatrix(
            Matrix().apply {
                setScale(scale, scale)
                postTranslate(box.centerX() - picture.width * scale / 2, box.centerY() - picture.height * scale / 2)
            },
        )
    }

    override fun draw(canvas: Canvas) {
        if (maskOnly) return fill(canvas, -1, null)
        look.glow?.let { drawGlow(canvas, it) }
        // The whole key moves down when pressed (see sinkWhenPressed), which hides a part of its side
        val side = if (pressed) depth * (1 - SINK) else depth
        if (side > 0 && look.color ushr 24 != 0) {
            val color = ColorUtils.blendARGB(look.color2 ?: look.color, 0xFF000000.toInt(), 0.45f)
            var down = side
            while (down > 0) {
                canvas.translate(0f, down)
                fill(canvas, color, null)
                canvas.translate(0f, -down)
                down -= 2 * dp
            }
        }
        fill(canvas, look.color, face)
        pattern?.let {
            paint.alpha = 255
            fill(canvas, (look.strength * 255 / 100 shl 24) or 0xFFFFFF, it)
        }
        if (look.border != null && look.borderWidth > 0) stroke(canvas, look.border, look.borderWidth * dp)
    }

    private fun fill(canvas: Canvas, color: Int, shader: Shader?) {
        paint.style = Paint.Style.FILL
        paint.color = if (shader != null && shader === face) -1 else color
        paint.shader = shader
        canvas.drawPath(path, paint)
        paint.shader = null
    }

    private fun stroke(canvas: Canvas, color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = width
        paint.color = color
        canvas.drawPath(path, paint)
    }

    /** Wider and wider lines that can hardly be seen add up to a soft light. Blurring isn't possible on older phones. */
    private fun drawGlow(canvas: Canvas, color: Int) {
        for (step in GLOW_STEPS downTo 1) {
            stroke(canvas, ColorUtils.setAlphaComponent(color, 46), look.borderWidth * dp + 2 * GLOW_DP * dp * step / GLOW_STEPS)
        }
    }

    override fun isStateful() = depth > 0

    override fun onStateChange(state: IntArray): Boolean {
        val now = android.R.attr.state_pressed in state
        if (now == pressed) return false
        pressed = now
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    companion object {
        /** How much of its depth a key goes down when pressed. */
        const val SINK = 0.7f
        private const val GLOW_DP = 3f
        private const val GLOW_STEPS = 4
        private const val TILE_PIXELS_IN_DP = 2f
        private const val ROW_PERCENT_IN_BOUNDS = 100f

        /** [look] for a key in a row that is [rowPercent] high, so that a lower key is drawn in the middle of it. */
        fun inRow(look: KeyLook, rowPercent: Int) = look.copy(height = look.height * 100 / rowPercent)
    }
}

/** True for names that [Textures] can draw, as opposed to one of the user's pictures or none. */
internal fun isPattern(texture: String?) = texture != null && texture != Part.NO_TEXTURE && texture in Textures.NAMES
