package com.ikkensei.keyboard.ime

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
    RippleDrawable(ColorStateList.valueOf(pressed), rounded(color), rounded(color))

/** Runs [action] now and then repeatedly until the finger lifts or slides off the key. */
internal fun repeatWhilePressed(view: View, action: () -> Unit) {
    action()
    view.postDelayed({ if (view.isPressed && view.isAttachedToWindow) repeatWhilePressed(view, action) }, REPEAT_MILLIS)
}
