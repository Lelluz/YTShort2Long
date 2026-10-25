package com.ytshort2long.video

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Transformer

@OptIn(UnstableApi::class)
object ExportEngine {
    fun builder(context: Context): Transformer.Builder = Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
        // Bound surface submissions so the GL thread cannot fill the hardware encoder's
        // BufferQueue while the muxer waits for the other track (observed on Pixel 7a/API 37).
        // This also lets Media3 track drained frames when an encoder omits its final EOS buffer.
        .experimentalSetMaxFramesInEncoder(3)
        .setMaxDelayBetweenMuxerSamplesMs(60_000)
}
