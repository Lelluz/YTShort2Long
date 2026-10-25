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

@OptIn(UnstableApi::class)
internal object VideoTestFixtures {
    suspend fun makePortraitSource(context: Context, work: File): VideoSource {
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
        export(context, Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item))).build(), video)
        return VideoSource(Uri.fromFile(video).toString(), video.name, 1200, 360, 640)
    }

    suspend fun export(context: Context, composition: Composition, output: File) = withTimeout(120_000) {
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

}
