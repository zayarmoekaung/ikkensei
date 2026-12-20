package com.ikkensei.keyboard.performance

import android.app.Application
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.VideoView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.ikkensei.keyboard.R
import com.ikkensei.keyboard.media.ImageSender
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Makes the video of what was just recorded, plays it, and lets the user send or delete it. */
class PerformanceActivity : AppCompatActivity() {

    /** Keeps the video while the screen turns. */
    class Model(application: Application) : AndroidViewModel(application) {
        val progress = MutableLiveData(0)
        val video = MutableLiveData<Result<File>>()
        private val performance = Performance.ready.also { Performance.ready = null }
        val isEmpty get() = performance == null
        var sent = false

        init {
            if (performance != null) viewModelScope.launch {
                video.value = try {
                    Result.success(
                        withContext(Dispatchers.Default) {
                            PerformanceRenderer(application).render(performance) {
                                ensureActive()
                                progress.postValue((it * 100).toInt())
                            }
                        },
                    )
                } catch (e: IOException) {
                    Log.w("Ikkensei", "No video", e)
                    Result.failure(e)
                }
            }
        }

        /** A video that wasn't sent isn't kept. One that was may still be read by the other app, and is removed later. */
        override fun onCleared() {
            if (!sent) video.value?.getOrNull()?.delete()
        }
    }

    private val model by lazy { ViewModelProvider(this)[Model::class.java] }
    private lateinit var player: VideoView

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (model.isEmpty) return finish() // Android closed the app in between, and nothing was saved
        setContentView(R.layout.activity_performance)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        player = findViewById(R.id.video)
        val making = findViewById<TextView>(R.id.making)
        val bar = findViewById<LinearProgressIndicator>(R.id.progress)
        val send = findViewById<View>(R.id.send)
        findViewById<View>(R.id.delete).setOnClickListener {
            model.sent = false
            finish()
        }
        model.progress.observe(this) { bar.setProgressCompat(it, true) }
        model.video.observe(this) { result ->
            bar.isVisible = false
            making.isVisible = result.isFailure
            result.onSuccess { video ->
                play(video)
                send.isEnabled = true
                send.setOnClickListener {
                    model.sent = true
                    ImageSender(this).share(video, packageName = null)
                }
            }.onFailure { making.setText(R.string.performance_failed) }
        }
    }

    private fun play(video: File) {
        player.isVisible = true
        player.setOnPreparedListener { it.isLooping = true }
        player.setVideoPath(video.path)
        player.setOnClickListener { if (player.isPlaying) player.pause() else player.start() }
        player.start()
    }
}
