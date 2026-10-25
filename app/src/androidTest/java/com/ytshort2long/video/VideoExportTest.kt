package com.ytshort2long.video

import android.content.Context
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
import androidx.test.platform.app.InstrumentationRegistry
import com.ytshort2long.model.CanvasTransform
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
            val source = makePortraitSource(work)
            val settings = EditorSettings(
                intro = PaddingSegment(1000, color = Color.BLUE, text = "INTRO", boxOpacity = 0f),
                outro = PaddingSegment(1000, color = Color.YELLOW, text = "FINE", boxOpacity = 0f),
                canvasColor = Color.MAGENTA,
            )
            val result = File(work, "padded.mp4")
            export(CompositionFactory.create(source, settings, work), result)
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(result.absolutePath)
                assertEquals("1920", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
                assertEquals("1080", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
                assertTrue("Duration was $duration", abs(duration - 3200) < 120)
                assertEquals("yes", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                frame(retriever, 500_000) { assertColor(Color.BLUE, it.getPixel(50, 50)) }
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
            val source = makePortraitSource(work)
            val settings = EditorSettings(canvasColor = Color.MAGENTA,
                transform = CanvasTransform(zoom = 2f, offsetX = 0.2f, offsetY = 0.2f))
            val result = File(work, "zoomed.mp4")
            export(CompositionFactory.create(source, settings, work), result)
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

    private suspend fun makePortraitSource(work: File): VideoSource {
        val image = File(work, "source.png")
        val bitmap = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.RED)
        canvas.drawRect(0f, 320f, 360f, 640f, Paint().apply { color = Color.GREEN })
        image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(Uri.fromFile(image))
            .setImageDurationMs(1200).build()).setDurationUs(1_200_000).setFrameRate(30).build()
        val video = File(work, "source.mp4")
        export(Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item))).build(), video)
        return VideoSource(Uri.fromFile(video).toString(), video.name, 1200, 360, 640)
    }

    private suspend fun export(composition: Composition, output: File) = withTimeout(120_000) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val engine = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (continuation.isActive) continuation.resume(Unit)
                        }
                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            if (continuation.isActive) continuation.resumeWithException(exportException)
                        }
                    }).build()
                continuation.invokeOnCancellation { Handler(Looper.getMainLooper()).post { engine.cancel() } }
                engine.start(composition, output.absolutePath)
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
