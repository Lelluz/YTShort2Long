package com.ytshort2long.video

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.ytshort2long.model.CanvasTransform
import com.ytshort2long.MainActivity
import com.ytshort2long.data.VideoFiles
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.PaddingSegment
import com.ytshort2long.model.VideoSource
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Device tests exercise actual codecs, image/video transitions, audio gaps and GPU output pixels. */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class VideoExportTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun paddingSourceAndAudioSurviveConcatenation() = runBlocking {
        withWorkspace { work ->
            val source = VideoTestFixtures.makePortraitSource(context, work)
            val settings = EditorSettings(
                landscape = true,
                intro = PaddingSegment(1000, color = Color.BLUE, text = "INTRO", boxOpacity = 0f),
                outro = PaddingSegment(1000, color = Color.YELLOW, text = "FINE", boxOpacity = 0f),
                canvasColor = Color.MAGENTA,
            )
            val result = File(work, "padded.mp4")
            VideoTestFixtures.export(context, CompositionFactory.create(source, settings, work), result)
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(result.absolutePath)
                assertEquals("1920", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
                assertEquals("1080", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
                assertTrue("Duration was $duration", abs(duration - 3200) < 120)
                assertEquals("yes", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                frame(retriever, 500_000) {
                    assertColor(Color.BLUE, it.getPixel(50, 50))
                    val pixels = IntArray(520 * 180)
                    it.getPixels(pixels, 0, 520, 700, 450, 520, 180)
                    assertTrue("Intro text was not rendered", pixels.count { pixel ->
                        Color.red(pixel) > 220 && Color.green(pixel) > 220 && Color.blue(pixel) > 220
                    } > 100)
                }
                frame(retriever, 1_500_000) {
                    assertColor(Color.MAGENTA, it.getPixel(100, 540))
                    assertColor(Color.RED, it.getPixel(960, 270))
                    assertColor(Color.GREEN, it.getPixel(960, 810))
                }
                frame(retriever, 2_700_000) { assertColor(Color.YELLOW, it.getPixel(50, 50)) }
            }
        }
    }

    @Test fun zoomAndPanUseTheSameNormalizedGeometryAsPreview() = runBlocking {
        withWorkspace { work ->
            val source = VideoTestFixtures.makePortraitSource(context, work)
            val settings = EditorSettings(landscape = true, canvasColor = Color.MAGENTA,
                transform = CanvasTransform(zoom = 2f, offsetX = 0.2f, offsetY = 0.2f))
            val result = File(work, "zoomed.mp4")
            VideoTestFixtures.export(context, CompositionFactory.create(source, settings, work), result)
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(result.absolutePath)
                frame(retriever, 500_000) {
                    assertColor(Color.MAGENTA, it.getPixel(192, 540))
                    assertColor(Color.RED, it.getPixel(1728, 216))
                    assertColor(Color.GREEN, it.getPixel(1728, 972))
                }
            }
        }
    }

    @Test fun originalPortraitAspectAndLongOutroExportWithAudio() = runBlocking {
        withWorkspace { work ->
            val source = VideoTestFixtures.makePortraitSource(context, work)
            val settings = EditorSettings(outro = PaddingSegment(12_000, color = Color.rgb(70, 100, 145)))
            val result = File(work, "portrait-outro.mp4")
            VideoTestFixtures.export(context, CompositionFactory.create(source, settings, work), result)
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(result.absolutePath)
                assertEquals("360", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
                assertEquals("640", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
                assertEquals("yes", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                assertTrue(abs(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() - 13_200) < 120)
                frame(retriever, 500_000) { assertColor(Color.RED, it.getPixel(180, 160)) }
                frame(retriever, 12_500_000) { assertColor(Color.rgb(70, 100, 145), it.getPixel(180, 320)) }
            }
        }
    }

    @Test fun foregroundExportCanBeSavedAndSharedThroughContentUris() = runBlocking {
        withWorkspace { work ->
            val source = VideoTestFixtures.makePortraitSource(context, work)
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                activity.onActivity { ExportStore.start(it, source, EditorSettings()) }
                val result = withTimeout(120_000) { ExportStore.state.first { !it.active } }
                assertEquals(result.error, ExportPhase.COMPLETE, result.phase)
                val file = requireNotNull(result.file)
                try {
                    val files = VideoFiles(context)
                    val uri = files.saveToGallery(file)
                    try {
                        assertEquals("video/mp4", context.contentResolver.getType(uri))
                        assertTrue(context.contentResolver.openInputStream(uri)!!.use { it.read() } >= 0)
                    } finally { context.contentResolver.delete(uri, null, null) }
                    val share = files.shareIntent(file, youtube = true)
                    assertEquals("com.google.android.youtube", share.`package`)
                    assertTrue(share.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
                    assertEquals("content", share.clipData!!.getItemAt(0).uri.scheme)
                } finally { file.delete() }
            }
        }
    }

    @Test fun cancellingForegroundExportRemovesPartialOutput() = runBlocking {
        withWorkspace { work ->
            val source = VideoTestFixtures.makePortraitSource(context, work)
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                activity.onActivity { ExportStore.start(it, source, EditorSettings(intro = PaddingSegment(600_000))) }
                withTimeout(30_000) { ExportStore.state.first { it.phase == ExportPhase.RENDERING || it.phase == ExportPhase.ERROR } }
                activity.onActivity { ExportStore.cancel(it) }
                val result = withTimeout(10_000) { ExportStore.state.first { !it.active } }
                assertEquals(result.error, ExportPhase.CANCELLED, result.phase)
                withTimeout(10_000) {
                    while (File(context.filesDir, "exports").listFiles()?.any { it.name.endsWith(".partial") } == true ||
                        context.cacheDir.listFiles()?.any { it.name.startsWith("render-") } == true) delay(50)
                }
            }
        }
    }

    private suspend fun withWorkspace(block: suspend (File) -> Unit) {
        val work = File(context.cacheDir, "test-${UUID.randomUUID()}").apply { mkdirs() }
        try { block(work) } finally { work.deleteRecursively() }
    }

    private fun frame(retriever: MediaMetadataRetriever, timeUs: Long, check: (Bitmap) -> Unit) {
        val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
        assertNotNull("No decoded frame at $timeUs", frame)
        try { check(frame!!) } finally { frame?.recycle() }
    }

    private fun assertColor(expected: Int, actual: Int) {
        assertTrue("Expected ${Integer.toHexString(expected)}, got ${Integer.toHexString(actual)}",
            abs(Color.red(expected) - Color.red(actual)) < 40 &&
                abs(Color.green(expected) - Color.green(actual)) < 40 &&
                abs(Color.blue(expected) - Color.blue(actual)) < 40)
    }
}
