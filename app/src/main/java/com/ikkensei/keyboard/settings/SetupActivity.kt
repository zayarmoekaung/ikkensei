package com.ikkensei.keyboard.settings

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.ikkensei.keyboard.R

/** First-run setup: enable the keyboard, then select it. Phase 2 turns this into a proper onboarding + settings screen. */
class SetupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            addView(TextView(this@SetupActivity).apply { setText(R.string.setup_intro); textSize = 16f })
            addView(Button(this@SetupActivity).apply {
                setText(R.string.setup_enable)
                setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            })
            addView(Button(this@SetupActivity).apply {
                setText(R.string.setup_select)
                setOnClickListener { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
            })
        })
    }
}
