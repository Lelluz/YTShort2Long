package com.ytshort2long.video

import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.media3.common.VideoFrameProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.effect.DebugTraceUtil
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ytshort2long.MainActivity
import com.ytshort2long.data.VideoFiles
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.OutputSize
import com.ytshort2long.model.PaddingSegment
import com.ytshort2long.ui.EditorViewModel
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in local test. The private camera sample is never checked in or downloaded. */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class LocalVideoCompatibilityTest {
    @Test fun realCameraVideoPreviewsAndExportsThroughEditor() = runBlocking<Unit> {
        assumeTrue("Requires localVideo=true and camera-sample.mp4 in the app's external files directory",
            InstrumentationRegistry.getArguments().getString("localVideo") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val external = requireNotNull(context.getExternalFilesDir(null))
        val arguments = InstrumentationRegistry.getArguments()
        val useLatestGrant = arguments.getString("useLatestGrant") == "true"
        val landscape = arguments.getString("exportLandscape") != "false"
        val introMs = arguments.getString("introMs")?.toLong() ?: 1000L
        val files = VideoFiles(context)
        // Exercise a content URI, as with a document selected on the device.
        val uri = if (useLatestGrant) {
            requireNotNull(context.contentResolver.persistedUriPermissions.filter { it.isReadPermission }
                .maxByOrNull { it.persistedTime }?.uri) { "No previously selected video is available" }
        } else {
            val input = File(external, "camera-sample.mp4")
            require(input.isFile) { "Local camera sample is missing" }
            files.saveToGallery(input)
        }
        try {
            val source = files.inspect(uri)
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (index in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(index)
                    val keys = listOf(MediaFormat.KEY_MIME, MediaFormat.KEY_WIDTH, MediaFormat.KEY_HEIGHT,
                        MediaFormat.KEY_FRAME_RATE, MediaFormat.KEY_COLOR_STANDARD, MediaFormat.KEY_COLOR_TRANSFER,
                        MediaFormat.KEY_SAMPLE_RATE, MediaFormat.KEY_CHANNEL_COUNT)
                    println("CAMERA_TRACK " + keys.filter(format::containsKey).joinToString {
                        "$it=${if (it == MediaFormat.KEY_MIME) format.getString(it) else format.getNumber(it)}"
                    })
                }
            } finally { extractor.release() }
            println("CAMERA_SOURCE display=${source.width}x${source.height} durationMs=${source.durationMs}")
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                lateinit var model: EditorViewModel
                activity.onActivity {
                    it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    model = ViewModelProvider(it)[EditorViewModel::class.java]
                    model.importVideo(uri)
                }
                withTimeout(30_000) { while (model.state.value.draft.source == null) delay(50) }
                assertFalse(model.state.value.draft.settings.landscape)
                var preview = awaitReadyPreview(activity)
                savePreview(activity, preview, File(external, "camera-preview-original.png"))
                println("CAMERA_PREVIEW original=PASS")

                val originalPlayer = preview.player
                activity.onActivity { model.edit { it.copy(landscape = true) } }
                preview = awaitReadyPreview(activity, previous = originalPlayer)
                // Scrub inside the real file and redraw repeatedly while paused.
                activity.onActivity { preview.player!!.seekTo(source.durationMs / 2) }
                preview = awaitReadyPreview(activity)
                for (index in 0..3) {
                    activity.onActivity {
                        model.edit { it.copy(transform = it.transform.copy(zoom = 1f + index * 0.05f)) }
                        (preview.player as ExoPlayer).setVideoEffects(VideoFrameProcessor.REDRAW)
                    }
                    delay(100)
                }
                preview = awaitReadyPreview(activity)
                savePreview(activity, preview, File(external, "camera-preview-landscape.png"))
                println("CAMERA_PREVIEW landscape_seek_redraw=PASS")

                val settings = EditorSettings(landscape = landscape,
                    intro = PaddingSegment(introMs, text = "INTRO"),
                    outro = PaddingSegment(2000, text = "OUTRO")).extendToThreeMinutes(source)
                DebugTraceUtil.enableTracing = true
                DebugTraceUtil.reset()
                activity.onActivity { model.edit { settings }; model.export() }
                withTimeout(10_000) {
                    while (true) {
                        var detached = false
                        activity.onActivity { detached = findPlayer(it.window.decorView) == null }
                        if (detached) break
                        delay(50)
                    }
                }
                println("CAMERA_PREVIEW released_for_export=PASS")
                val result = withTimeout(900_000) {
                    while (ExportStore.state.value.active) {
                        val state = ExportStore.state.value
                        println("CAMERA_EXPORT phase=${state.phase} progress=${state.progress}")
                        delay(5000)
                    }
                    ExportStore.state.value
                }
                File(external, "camera-export-trace.json").writeText(DebugTraceUtil.generateTraceSummary())
                DebugTraceUtil.enableTracing = false
                println("CAMERA_EXPORT terminal=${result.phase} error=${result.error}")
                assertEquals(result.error, ExportPhase.COMPLETE, result.phase)
                val completed = requireNotNull(result.file)
                val output = File(external, "camera-compatibility-export.mp4")
                completed.copyTo(output, overwrite = true)
                try {
                    MediaMetadataRetriever().use { retriever ->
                        retriever.setDataSource(output.absolutePath)
                        val expected = OutputSize.forSource(source, settings.landscape)
                        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
                        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
                        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)!!.toInt()
                        assertEquals(expected.width, if (rotation % 180 == 0) width else height)
                        assertEquals(expected.height, if (rotation % 180 == 0) height else width)
                        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
                        assertTrue("Unexpected output duration: $duration", abs(duration - settings.totalDurationMs(source)) < 200)
                        assertEquals("yes", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                        for (time in listOf(500L, introMs + source.durationMs / 2, duration - 1000)) {
                            val frame = retriever.getFrameAtTime(time * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                            assertNotNull("No output frame at $time ms", frame)
                            frame?.recycle()
                        }
                        println("CAMERA_EXPORT complete=PASS display=${expected.width}x${expected.height} durationMs=$duration audio=yes bytes=${output.length()}")
                    }
                } finally { completed.delete() }
            }
        } finally {
            DebugTraceUtil.enableTracing = false
            if (!useLatestGrant) context.contentResolver.delete(uri, null, null)
        }
    }

    private suspend fun awaitReadyPreview(
        activity: ActivityScenario<MainActivity>, previous: Player? = null,
    ): PlayerView = withTimeout(30_000) {
        while (true) {
            var ready: PlayerView? = null
            activity.onActivity {
                val view = findPlayer(it.window.decorView)
                val player = view?.player
                check(player?.playerError == null) { "Preview failed: ${player?.playerError?.errorCodeName}" }
                if (player !== previous && player?.playbackState == Player.STATE_READY &&
                    (view?.videoSurfaceView as? TextureView)?.isAvailable == true) ready = view
            }
            ready?.let { return@withTimeout it }
            delay(50)
        }
        @Suppress("UNREACHABLE_CODE") error("Preview did not become ready")
    }

    private suspend fun savePreview(activity: ActivityScenario<MainActivity>, view: PlayerView, output: File) {
        withTimeout(10_000) {
            var saved = false
            while (!saved) {
                activity.onActivity {
                    check(view.player?.playerError == null) { "Preview failed before the first frame" }
                    val frame = (view.videoSurfaceView as TextureView).bitmap
                    if (frame != null) try {
                        var visiblePixels = 0
                        for (y in 0 until frame.height step 8) for (x in 0 until frame.width step 8) {
                            if ((frame.getPixel(x, y) and 0x00FFFFFF) > 0x101010) visiblePixels++
                        }
                        if (visiblePixels > 20) {
                            output.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            saved = true
                        }
                    } finally { frame.recycle() }
                }
                if (!saved) delay(50)
            }
        }
    }

    private fun findPlayer(view: View): PlayerView? {
        if (view is PlayerView) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) {
            findPlayer(view.getChildAt(index))?.let { return it }
        }
        return null
    }
}
