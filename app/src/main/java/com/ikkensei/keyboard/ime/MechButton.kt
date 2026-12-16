package com.ikkensei.keyboard.ime

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.core.graphics.ColorUtils

/**
 * A round arcade-style push button: a domed, dished cap that sinks into a metal housing when pressed,
 * with a light in the gap around it.
 */
@SuppressLint("ViewConstructor")
class MechButton(context: Context, private val dark: Boolean) : FrameLayout(context) {
    private val housing = Paint(Paint.ANTI_ALIAS_FLAG)
    private val housingLip = Paint(Paint.ANTI_ALIAS_FLAG)
    private val well = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0C0D10.toInt() }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG)
    private val side = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cap = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dish = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gloss = Paint(Paint.ANTI_ALIAS_FLAG)

    private var color = 0
    private var lightColor = 0
    private var face: View? = null

    /** 0 when up, 1 when all the way down */
    private var pressed = 0f
    private var glow = 0f
    private var lit = false
    private var blinking = false
    private var release: ValueAnimator? = null
    private var blink: ValueAnimator? = null

    // Everything is measured from the size of the button
    private val middle get() = width / 2f
    private val wellRadius get() = width * 0.45f
    private val travel get() = width * 0.1f
    private val capRadius get() = width * 0.38f
    private val dishRadius get() = capRadius * 0.86f

    /** Where the middle of the cap is now */
    private val capY get() = middle - travel * 0.55f + travel * 0.95f * pressed

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    /** @param newFace what is on the cap */
    fun show(newColor: Int, newFace: View) {
        color = newColor
        // A light that can be seen against the dark gap, whatever the cap's colour is
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(newColor, hsl)
        lightColor = if (hsl[1] < 0.2f) 0xFF8FA0FF.toInt() else ColorUtils.HSLToColor(floatArrayOf(hsl[0], 1f, 0.65f))
        removeAllViews()
        face = newFace
        addView(newFace)
        makePaints()
        invalidate()
    }

    /** Turns the light on to mark the button, [blink]ing if it is waiting to be chosen. */
    fun light(on: Boolean, blink: Boolean) {
        lit = on
        blinking = on && blink
        updateBlink()
        invalidate()
    }

    /** Goes down at once, like a real switch, and springs back up. */
    fun press(down: Boolean) {
        release?.cancel()
        if (down) return setPressedTo(1f)
        release = ValueAnimator.ofFloat(pressed, 0f).apply {
            duration = 170
            interpolator = OvershootInterpolator(2.5f)
            addUpdateListener { setPressedTo(it.animatedValue as Float) }
            start()
        }
    }

    private fun setPressedTo(value: Float) {
        pressed = value
        placeFace()
        invalidate()
    }

    private fun updateBlink() {
        blink?.cancel()
        blink = null
        glow = if (lit) 1f else 0f
        if (!blinking || !isAttachedToWindow) return
        blink = ValueAnimator.ofFloat(0.25f, 1f).apply {
            duration = 380
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { glow = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateBlink()
    }

    override fun onDetachedFromWindow() {
        blink?.cancel()
        release?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        super.onMeasure(widthSpec, heightSpec)
        val size = MeasureSpec.makeMeasureSpec((measuredWidth * 0.38f * 0.86f * 2).toInt(), MeasureSpec.EXACTLY)
        face?.measure(size, size)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val face = face ?: return
        val at = (width - face.measuredWidth) / 2
        face.layout(at, at, at + face.measuredWidth, at + face.measuredHeight)
        placeFace()
    }

    private fun placeFace() {
        face?.translationY = capY - middle
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) = makePaints()

    private fun lighter(amount: Float) = ColorUtils.blendARGB(color, Color.WHITE, amount)
    private fun darker(amount: Float) = ColorUtils.blendARGB(color, Color.BLACK, amount)

    /** Light falls from above: what bulges is brighter at the top, and what is hollow at the bottom. */
    private fun vertical(radius: Float, top: Int, bottom: Int) =
        LinearGradient(0f, -radius, 0f, radius, top, bottom, Shader.TileMode.CLAMP)

    private fun makePaints() {
        if (width == 0) return
        val metalLight = if (dark) 0xFF7C818D.toInt() else 0xFFFDFDFF.toInt()
        val metalDark = if (dark) 0xFF1E2024.toInt() else 0xFF8D94A5.toInt()
        housing.shader = vertical(middle, metalLight, metalDark)
        housingLip.shader = vertical(wellRadius * 1.04f, metalDark, metalLight)
        light.shader = RadialGradient(
            0f, 0f, wellRadius,
            intArrayOf(lightColor, lightColor, ColorUtils.setAlphaComponent(lightColor, 90)),
            floatArrayOf(0f, 0.82f, 1f), Shader.TileMode.CLAMP,
        )
        side.shader = LinearGradient(
            -capRadius, 0f, capRadius, 0f,
            intArrayOf(darker(0.62f), darker(0.34f), darker(0.62f)), null, Shader.TileMode.CLAMP,
        )
        cap.shader = vertical(capRadius, lighter(0.34f), darker(0.16f))
        rim.strokeWidth = width * 0.016f
        rim.shader = vertical(capRadius, lighter(0.75f), darker(0.3f))
        dish.shader = vertical(dishRadius, darker(0.14f), lighter(0.16f))
        gloss.shader = vertical(dishRadius * 0.45f, 0x66FFFFFF, 0x00FFFFFF)
    }

    private inline fun Canvas.around(y: Float, draw: Canvas.() -> Unit) {
        save()
        translate(middle, y)
        draw()
        restore()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.around(middle) {
            drawCircle(0f, 0f, middle, housing)
            drawCircle(0f, 0f, wellRadius * 1.04f, housingLip)
            drawCircle(0f, 0f, wellRadius, well)
            light.alpha = (255 * maxOf(glow, pressed.coerceIn(0f, 1f) * 0.9f)).toInt()
            if (light.alpha > 0) drawCircle(0f, 0f, wellRadius, light)
        }
        // The side of the cap, seen below it until it has sunk in
        val top = capY
        val bottom = middle + travel * 0.5f
        canvas.around(bottom) {
            drawCircle(0f, 0f, capRadius, side)
            if (top < bottom) drawRect(-capRadius, top - bottom, capRadius, 0f, side)
        }
        canvas.around(top) {
            drawCircle(0f, 0f, capRadius, cap)
            drawCircle(0f, 0f, capRadius - rim.strokeWidth / 2, rim)
            drawCircle(0f, 0f, dishRadius, dish)
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        // A shine over the face, so that pictures look like they are under the plastic
        canvas.around(capY - dishRadius * 0.48f) {
            drawOval(-dishRadius * 0.7f, -dishRadius * 0.42f, dishRadius * 0.7f, dishRadius * 0.4f, gloss)
        }
    }
}
