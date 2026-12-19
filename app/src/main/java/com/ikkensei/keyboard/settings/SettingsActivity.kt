package com.ikkensei.keyboard.settings

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commit
import com.google.android.material.appbar.MaterialToolbar
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.theme.Themes

/** The app's only screen: settings pages, with a field below them to try the keyboard in. */
class SettingsActivity : AppCompatActivity() {
    private lateinit var toolbar: MaterialToolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Themes(this).adoptOldSounds(KeyboardSettings(this))
        setContentView(R.layout.activity_settings)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime(),
            )
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        toolbar = findViewById(R.id.toolbar)
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        supportFragmentManager.addOnBackStackChangedListener(::updateToolbar)
        if (savedInstanceState == null) {
            supportFragmentManager.commit { replace(R.id.content, SettingsFragment()) }
            openRequestedPage(intent)
        }
        updateToolbar()
        showImagesInTryField()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedPage(intent)
    }

    /** Buttons in the keyboard lead to the pages where what they show can be changed. */
    private fun openRequestedPage(intent: Intent) {
        val kind = intent.getStringExtra(EXTRA_COLLECTION)
        val slot = intent.getIntExtra(EXTRA_LAUNCH_PAD_SLOT, -1)
        if (kind == null && slot < 0) return
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        if (kind != null) {
            openPage(CollectionPage.create(kind), R.string.collection)
        } else {
            openPage(LaunchPadPage.create(slot), R.string.launch_pad)
        }
    }

    /** Takes stickers and memes like a chat app does, so they can be tried here too. */
    private fun showImagesInTryField() {
        val picture = findViewById<ImageView>(R.id.try_image)
        ViewCompat.setOnReceiveContentListener(findViewById(R.id.try_field), arrayOf("image/*")) { _, content ->
            val parts = content.partition { it.uri != null }
            parts.first?.let {
                picture.setImageURI(it.clip.getItemAt(0).uri)
                picture.isVisible = true
            }
            parts.second
        }
    }

    fun openPage(page: Fragment, title: Int) = supportFragmentManager.commit {
        setReorderingAllowed(true)
        replace(R.id.content, page)
        addToBackStack(getString(title))
    }

    private fun updateToolbar() {
        val depth = supportFragmentManager.backStackEntryCount
        if (depth == 0) {
            toolbar.title = getString(R.string.app_name)
            toolbar.navigationIcon = null
        } else {
            toolbar.title = supportFragmentManager.getBackStackEntryAt(depth - 1).name
            toolbar.setNavigationIcon(R.drawable.ic_back)
            toolbar.setNavigationContentDescription(R.string.back)
        }
    }

    /** Android's keyboard chooser is a dialog over this screen, so coming back only changes window focus. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) (supportFragmentManager.findFragmentById(R.id.content) as? SettingsFragment)?.refresh()
    }

    companion object {
        /** Opens the stickers and memes page. Holds the name of a MediaKind. */
        const val EXTRA_COLLECTION = "collection"

        /** Opens the launch pad page with this button chosen. */
        const val EXTRA_LAUNCH_PAD_SLOT = "launch_pad_slot"
    }
}
