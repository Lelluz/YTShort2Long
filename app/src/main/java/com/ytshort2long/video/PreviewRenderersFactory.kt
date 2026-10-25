package com.ytshort2long.video

import android.content.Context
import android.annotation.SuppressLint
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.PlaybackVideoGraphWrapper
import androidx.media3.exoplayer.video.VideoFrameReleaseControl
import androidx.media3.exoplayer.video.VideoRendererEventListener

/** Media3 1.9.3 requires an explicit replay cache for VideoFrameProcessor.REDRAW. */
@OptIn(UnstableApi::class)
class PreviewRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val builder = MediaCodecVideoRenderer.Builder(context)
            .setCodecAdapterFactory(codecAdapterFactory)
            .setMediaCodecSelector(mediaCodecSelector)
            .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
            .setEnableDecoderFallback(true)
            .setEventHandler(eventHandler)
            .setEventListener(eventListener)
            .setMaxDroppedFramesToNotify(50)
        out += object : MediaCodecVideoRenderer(builder) {
            // Media3 1.9.3 exposes redraw publicly but restricts the cache configuration.
            // Keep this workaround local to the renderer while that dependency is pinned.
            @SuppressLint("RestrictedApi")
            override fun createPlaybackVideoGraphWrapper(
                context: Context,
                videoFrameReleaseControl: VideoFrameReleaseControl,
            ): PlaybackVideoGraphWrapper = PlaybackVideoGraphWrapper.Builder(context, videoFrameReleaseControl)
                .setEnablePlaylistMode(true)
                .setEnableReplayableCache(true)
                .setClock(clock)
                .build().apply {
                    // The editor and the H.264 export both display SDR, including Pixel HLG sources.
                    setRequestOpenGlToneMapping(true)
                }
        }
    }
}
