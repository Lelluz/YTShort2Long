package com.ytshort2long.video

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.OutputSize
import com.ytshort2long.model.PaddingSegment
import com.ytshort2long.model.VideoSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
object CompositionFactory {
    suspend fun create(source: VideoSource, settings: EditorSettings, workDir: File): Composition = withContext(Dispatchers.IO) {
        val output = OutputSize.forSource(source, settings.landscape)
        val items = mutableListOf<EditedMediaItem>()
        fun padding(segment: PaddingSegment, name: String) {
            if (segment.durationMs == 0L) return
            val image = File(workDir, "$name.png")
            val bitmap = PaddingRenderer.render(segment, output)
            try {
                image.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
            items += EditedMediaItem.Builder(MediaItem.Builder()
                .setUri(Uri.fromFile(image))
                .setMimeType(MimeTypes.IMAGE_PNG)
                .setImageDurationMs(segment.durationMs)
                .build())
                .setDurationUs(segment.durationMs * 1000)
                .setFrameRate(30)
                .build()
        }
        padding(settings.intro, "intro")
        items += EditedMediaItem.Builder(MediaItem.fromUri(source.uri))
            .setFrameRate(30)
            .setEffects(Effects(emptyList(), listOf(CanvasEffect(output) { settings })))
            .build()
        padding(settings.outro, "outro")
        // Explicit audio+video sequence fills missing image/silent-source audio with silence.
        Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(items))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
    }
}
