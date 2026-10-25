package com.ytshort2long.video

import android.graphics.Color
import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoFrameProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ytshort2long.MainActivity
import com.ytshort2long.R
import com.ytshort2long.model.CanvasTransform
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.OutputSize
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class PreviewPlayerTest {
    @Test fun pausedPreviewRedrawsAfterRepeatedCanvasChanges() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val work = File(context.cacheDir, "preview-test-${UUID.randomUUID()}").apply { mkdirs() }
        var player: ExoPlayer? = null
        try {
            val source = VideoTestFixtures.makePortraitSource(context, work)
            val settings = AtomicReference(EditorSettings(landscape = true, canvasColor = Color.BLUE))
            val error = AtomicReference<PlaybackException?>(null)
            val firstFrame = CompletableDeferred<Unit>()
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                lateinit var view: PlayerView
                try {
                    activity.onActivity {
                        view = LayoutInflater.from(it).inflate(R.layout.video_player, null) as PlayerView
                        it.setContentView(view)
                        player = ExoPlayer.Builder(it, PreviewRenderersFactory(it)).build().apply {
                            addListener(object : Player.Listener {
                                override fun onRenderedFirstFrame() { firstFrame.complete(Unit) }
                                override fun onPlayerError(exception: PlaybackException) { error.set(exception) }
                            })
                            setVideoEffects(listOf(CanvasEffect(OutputSize(640, 360)) { settings.get() }))
                            setMediaItem(MediaItem.fromUri(source.uri))
                            view.player = this
                            prepare()
                        }
                    }
                    withTimeout(15_000) { firstFrame.await() }
                    for ((index, color) in listOf(Color.MAGENTA, Color.CYAN, Color.rgb(70, 100, 145)).withIndex()) {
                        settings.set(settings.get().copy(canvasColor = color,
                            transform = CanvasTransform(zoom = 1f + index * 0.1f)))
                        activity.onActivity { player!!.setVideoEffects(VideoFrameProcessor.REDRAW) }
                        withTimeout(5_000) {
                            var actual = Color.TRANSPARENT
                            while (actual != color) {
                                delay(50)
                                assertNull("Redraw caused a player error", error.get())
                                activity.onActivity {
                                    val frame = (view.videoSurfaceView as TextureView).bitmap
                                    if (frame != null) {
                                        // Left band is outside the fitted portrait video.
                                        val pixel = frame.getPixel(frame.width / 10, frame.height / 2)
                                        if (kotlin.math.abs(Color.red(pixel) - Color.red(color)) < 20 &&
                                            kotlin.math.abs(Color.green(pixel) - Color.green(color)) < 20 &&
                                            kotlin.math.abs(Color.blue(pixel) - Color.blue(color)) < 20) actual = color
                                        frame.recycle()
                                    }
                                }
                            }
                        }
                    }
                    activity.onActivity { assertEquals(Player.STATE_READY, player!!.playbackState) }
                } finally {
                    activity.onActivity { view.player = null; player?.release(); player = null }
                }
            }
        } finally { work.deleteRecursively() }
    }
}
