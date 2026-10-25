package com.ytshort2long.model

import java.io.Serializable
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

data class VideoSource(
    val uri: String,
    val name: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
) : Serializable

enum class TextPosition { TOP, CENTER, BOTTOM }

data class PaddingSegment(
    val durationMs: Long = 0,
    val color: Int = 0xFF000000.toInt(),
    val text: String = "",
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val boxColor: Int = 0xFF000000.toInt(),
    val boxOpacity: Float = 0.5f,
    // Font size in pixels at an output height of 1080, scaled for other outputs.
    val fontSize: Float = 56f,
    val position: TextPosition = TextPosition.CENTER,
) : Serializable {
    fun validated() = copy(
        durationMs = durationMs.coerceIn(0, MAX_PADDING_MS),
        text = text.take(500),
        boxOpacity = boxOpacity.finiteOr(0.5f).coerceIn(0f, 1f),
        fontSize = fontSize.finiteOr(56f).coerceIn(24f, 120f),
    )

    companion object { const val MAX_PADDING_MS = 600_000L }
}

data class CanvasTransform(
    val zoom: Float = 1f,
    // Offsets are fractions of the full output dimensions, positive down/right.
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) : Serializable {
    fun validated() = copy(
        zoom = zoom.finiteOr(1f).coerceIn(0.25f, 6f),
        offsetX = offsetX.finiteOr(0f).coerceIn(-1f, 1f),
        offsetY = offsetY.finiteOr(0f).coerceIn(-1f, 1f),
    )
}

data class EditorSettings(
    val intro: PaddingSegment = PaddingSegment(),
    val outro: PaddingSegment = PaddingSegment(),
    val landscape: Boolean = false,
    val canvasColor: Int = 0xFF000000.toInt(),
    val transform: CanvasTransform = CanvasTransform(),
) : Serializable {
    fun validated() = copy(intro = intro.validated(), outro = outro.validated(), transform = transform.validated())
    fun totalDurationMs(source: VideoSource) = intro.durationMs + source.durationMs + outro.durationMs
    fun extendToThreeMinutes(source: VideoSource): EditorSettings = copy(
        outro = outro.copy(durationMs = (181_000L - source.durationMs - intro.durationMs).coerceAtLeast(outro.durationMs)),
    ).validated()
}

data class EditorDraft(val source: VideoSource? = null, val settings: EditorSettings = EditorSettings()) : Serializable

data class OutputSize(val width: Int, val height: Int) {
    val aspectRatio: Float get() = width.toFloat() / height

    companion object {
        fun forSource(source: VideoSource, landscape: Boolean): OutputSize {
            if (landscape) return OutputSize(1920, 1080)
            val scale = min(1f, min(1920f / source.width, 1080f / source.height))
            fun even(value: Float) = ((value.roundToInt() / 2) * 2).coerceAtLeast(2)
            return OutputSize(even(source.width * scale), even(source.height * scale))
        }
    }
}

data class ContentBounds(val left: Float, val top: Float, val width: Float, val height: Float)

object CanvasGeometry {
    fun bounds(inputWidth: Int, inputHeight: Int, output: OutputSize, transform: CanvasTransform): ContentBounds {
        require(inputWidth > 0 && inputHeight > 0 && output.width > 0 && output.height > 0)
        val safe = transform.validated()
        val fit = min(output.width.toFloat() / inputWidth, output.height.toFloat() / inputHeight)
        val width = inputWidth * fit * safe.zoom / output.width
        val height = inputHeight * fit * safe.zoom / output.height
        return ContentBounds(0.5f + safe.offsetX - width / 2, 0.5f + safe.offsetY - height / 2, width, height)
    }

    fun resizeFromCorner(
        source: VideoSource, output: OutputSize, transform: CanvasTransform,
        signX: Float, signY: Float, deltaX: Float, deltaY: Float,
    ): CanvasTransform {
        val bounds = bounds(source.width, source.height, output, transform)
        val diagonalX = signX * bounds.width * output.width
        val diagonalY = signY * bounds.height * output.height
        val factor = 1 + (deltaX * diagonalX + deltaY * diagonalY) /
            (diagonalX * diagonalX + diagonalY * diagonalY)
        val zoom = (transform.zoom * factor).coerceIn(0.25f, 6f)
        val ratio = zoom / transform.zoom
        return CanvasTransform(
            zoom,
            transform.offsetX + signX * bounds.width * (ratio - 1) / 2,
            transform.offsetY + signY * bounds.height * (ratio - 1) / 2,
        ).validated()
    }
}

enum class TimelineSegment { INTRO, VIDEO, OUTRO }

fun EditorSettings.segmentAt(positionMs: Long, source: VideoSource): TimelineSegment = when {
    positionMs < intro.durationMs -> TimelineSegment.INTRO
    positionMs < intro.durationMs + source.durationMs -> TimelineSegment.VIDEO
    outro.durationMs > 0 -> TimelineSegment.OUTRO
    else -> TimelineSegment.VIDEO
}

fun formatDuration(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

fun parseHexColor(text: String): Int? = text.removePrefix("#").takeIf {
    it.length == 6 && it.all { c -> c in '0'..'9' || c.lowercaseChar() in 'a'..'f' }
}?.toLongOrNull(16)?.let { (it or 0xFF000000).toInt() }

fun colorHex(color: Int): String = String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

private fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
