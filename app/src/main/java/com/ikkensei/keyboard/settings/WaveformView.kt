package com.ikkensei.keyboard.settings

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.LinearInterpolator
import com.ikkensei.keyboard.R

/** Draws the shape of a sound as bars, and fills them from left to right while it plays. */
class WaveformView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strong = color(R.color.primary)
    private val faint = (strong and 0xFFFFFF) or 0x55000000
    private var peaks = FloatArray(BARS) // all zero draws a row of dots
    private var head = 1f
    private var animator: ValueAnimator? = null

    fun show(peaks: FloatArray) {
        this.peaks = peaks
        invalidate()
    }

    fun play(millis: Long) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = millis.coerceAtLeast(MIN_ANIMATION)
            interpolator = LinearInterpolator()
            addUpdateListener { head = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        head = 1f
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val margin = dp(16).toFloat()
        val step = (width - 2 * margin - paddingRight) / peaks.size
        val bar = step * 0.55f
        val tallest = height * 0.62f
        peaks.forEachIndexed { i, peak ->
            val x = margin + step * i + (step - bar) / 2
            val half = maxOf(bar, peak * tallest) / 2
            paint.color = if (i < head * peaks.size) strong else faint
            canvas.drawRoundRect(x, height / 2f - half, x + bar, height / 2f + half, bar / 2, bar / 2, paint)
        }
    }

    companion object {
        const val BARS = 17
        private const val MIN_ANIMATION = 250L
    }
}
