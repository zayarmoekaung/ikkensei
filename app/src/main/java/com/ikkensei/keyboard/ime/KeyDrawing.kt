package com.ikkensei.keyboard.ime

import android.animation.ObjectAnimator
import android.animation.StateListAnimator
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View

private const val REPEAT_MILLIS = 50L

internal fun View.rounded(color: Int) = GradientDrawable().apply {
    cornerRadius = 8 * resources.displayMetrics.density
    setColor(color)
}

internal fun View.keyBackground(color: Int, pressed: Int) =
    RippleDrawable(ColorStateList.valueOf(pressed), rounded(color), rounded(-1))

/**
 * Gives a key its look, with a touch showing in the same shape. Keys that stand out sink in while pressed.
 * @param rowPercent height of the key's row, see [KeyboardStyle.rowPercent]
 */
internal fun View.showLook(look: KeyLook, pressed: Int, rowPercent: Int = 100, seed: Int = 0) {
    val dp = resources.displayMetrics.density
    val inRow = KeyDrawable.inRow(look, rowPercent)
    background = RippleDrawable(
        ColorStateList.valueOf(pressed), KeyDrawable(inRow, dp, seed), KeyDrawable(inRow, dp, maskOnly = true),
    )
    stateListAnimator = if (look.depth == 0) null else StateListAnimator().apply {
        fun slide(to: Float) = ObjectAnimator.ofFloat(this@showLook, "translationY", to).setDuration(40)
        addState(intArrayOf(android.R.attr.state_pressed), slide(look.depth * dp * KeyDrawable.SINK))
        addState(intArrayOf(), slide(0f))
    }
}

/** Runs [action] now and then repeatedly until the finger lifts or slides off the key. */
internal fun repeatWhilePressed(view: View, action: () -> Unit) {
    action()
    view.postDelayed({ if (view.isPressed && view.isAttachedToWindow) repeatWhilePressed(view, action) }, REPEAT_MILLIS)
}

/** Shows where a sign goes on its letter, as in ◌ี. Burmese fonts already do this by themselves. */
internal fun withCircle(name: String): String {
    val needsCircle = name.firstOrNull()?.category == CharCategory.NON_SPACING_MARK && name[0] !in '\u1000'..'\u109F'
    return if (needsCircle) "◌$name" else name
}
