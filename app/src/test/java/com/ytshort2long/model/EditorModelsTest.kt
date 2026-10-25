package com.ytshort2long.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorModelsTest {
    private val source = VideoSource("content://test/video", "Portrait.mp4", 60_000, 1080, 1920)
    private val landscape = OutputSize(1920, 1080)

    @Test fun `portrait fits fully with equal side bands`() {
        val b = CanvasGeometry.bounds(1080, 1920, landscape, CanvasTransform())
        assertEquals(0.31640625f, b.width, 0.00001f)
        assertEquals(1f, b.height, 0.00001f)
        assertEquals((1 - b.width) / 2, b.left, 0.00001f)
        assertEquals(0f, b.top, 0.00001f)
    }

    @Test fun `landscape source fits with horizontal bands`() {
        val b = CanvasGeometry.bounds(2400, 1000, landscape, CanvasTransform())
        assertEquals(1f, b.width, 0.00001f)
        assertTrue(b.top > 0)
        assertEquals((1 - b.height) / 2, b.top, 0.00001f)
    }

    @Test fun `zoom preserves aspect ratio and exposes crop outside canvas`() {
        val original = CanvasGeometry.bounds(1080, 1920, landscape, CanvasTransform())
        val zoomed = CanvasGeometry.bounds(1080, 1920, landscape, CanvasTransform(zoom = 4f))
        assertEquals(original.width / original.height, zoomed.width / zoomed.height, 0.00001f)
        assertTrue(zoomed.left < 0)
        assertTrue(zoomed.top < 0)
    }

    @Test fun `positive translation moves down and right by full frame fractions`() {
        val start = CanvasGeometry.bounds(1080, 1920, landscape, CanvasTransform())
        val moved = CanvasGeometry.bounds(1080, 1920, landscape, CanvasTransform(offsetX = 0.2f, offsetY = 0.1f))
        assertEquals(start.left + 0.2f, moved.left, 0.00001f)
        assertEquals(start.top + 0.1f, moved.top, 0.00001f)
    }

    @Test fun `corner resize leaves opposite corner anchored for all handles`() {
        val before = CanvasGeometry.bounds(1080, 1920, landscape, CanvasTransform())
        for ((sx, sy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
            val changed = CanvasGeometry.resizeFromCorner(source, landscape, CanvasTransform(), sx, sy, sx * 60, sy * 100)
            val after = CanvasGeometry.bounds(1080, 1920, landscape, changed)
            fun anchorX(b: ContentBounds) = b.left + if (sx < 0) b.width else 0f
            fun anchorY(b: ContentBounds) = b.top + if (sy < 0) b.height else 0f
            assertTrue(changed.zoom > 1)
            assertEquals(anchorX(before), anchorX(after), 0.00001f)
            assertEquals(anchorY(before), anchorY(after), 0.00001f)
        }
    }

    @Test fun `corner drag cannot invert video`() {
        val result = CanvasGeometry.resizeFromCorner(source, landscape, CanvasTransform(), 1f, 1f, -100_000f, -100_000f)
        assertEquals(0.25f, result.zoom, 0f)
    }

    @Test fun `invalid transform numbers become finite bounded defaults`() {
        val result = CanvasTransform(Float.NaN, Float.POSITIVE_INFINITY, -20f).validated()
        assertEquals(1f, result.zoom, 0f)
        assertEquals(0f, result.offsetX, 0f)
        assertEquals(-1f, result.offsetY, 0f)
        assertEquals(6f, CanvasTransform(10f).validated().zoom, 0f)
    }

    @Test fun `original aspect output is bounded even and not upscaled`() {
        assertEquals(OutputSize(606, 1080), OutputSize.forSource(source, false))
        val small = source.copy(width = 401, height = 601)
        assertEquals(OutputSize(400, 600), OutputSize.forSource(small, false))
        assertEquals(landscape, OutputSize.forSource(source, true))
    }

    @Test fun `timeline uses exact boundaries between padding and source`() {
        val settings = EditorSettings(intro = PaddingSegment(2500), outro = PaddingSegment(4000))
        assertEquals(66_500L, settings.totalDurationMs(source))
        assertEquals(TimelineSegment.INTRO, settings.segmentAt(2499, source))
        assertEquals(TimelineSegment.VIDEO, settings.segmentAt(2500, source))
        assertEquals(TimelineSegment.VIDEO, settings.segmentAt(62_499, source))
        assertEquals(TimelineSegment.OUTRO, settings.segmentAt(62_500, source))
    }

    @Test fun `zero padding leaves all playback in source including final frame`() {
        val settings = EditorSettings()
        assertEquals(TimelineSegment.VIDEO, settings.segmentAt(0, source))
        assertEquals(TimelineSegment.VIDEO, settings.segmentAt(source.durationMs, source))
    }

    @Test fun `extend preset exceeds three minutes by a full second`() {
        val settings = EditorSettings(intro = PaddingSegment(5000)).extendToThreeMinutes(source)
        assertEquals(116_000L, settings.outro.durationMs)
        assertEquals(181_000L, settings.totalDurationMs(source))
    }

    @Test fun `extend preset never shortens existing video or padding`() {
        val settings = EditorSettings(outro = PaddingSegment(200_000))
        assertEquals(settings, settings.extendToThreeMinutes(source))
        assertEquals(0L, EditorSettings().extendToThreeMinutes(source.copy(durationMs = 200_000)).outro.durationMs)
    }

    @Test fun `padding sanitizes duration text opacity and font limits`() {
        val segment = PaddingSegment(-1, text = "x".repeat(700), boxOpacity = Float.NaN, fontSize = 999f).validated()
        assertEquals(0L, segment.durationMs)
        assertEquals(500, segment.text.length)
        assertEquals(0.5f, segment.boxOpacity, 0f)
        assertEquals(120f, segment.fontSize, 0f)
        assertEquals(600_000L, PaddingSegment(Long.MAX_VALUE).validated().durationMs)
    }

    @Test fun `hex parser accepts RGB only and round trips negative ARGB ints`() {
        assertEquals(0xFFBAF36B.toInt(), parseHexColor("#baf36b"))
        assertEquals(0xFF000000.toInt(), parseHexColor("000000"))
        assertEquals("#BAF36B", colorHex(0xFFBAF36B.toInt()))
        assertNull(parseHexColor("#GG0000"))
        assertNull(parseHexColor("#123"))
        assertNull(parseHexColor("#80123456"))
        assertNull(parseHexColor(" 123456"))
    }

    @Test fun `duration display handles long timelines and negative input`() {
        assertEquals("0:00", formatDuration(-1))
        assertEquals("3:01", formatDuration(181_999))
        assertEquals("90:05", formatDuration(5_405_000))
        assertFalse(formatDuration(6000).contains("-"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `geometry rejects zero dimensions`() {
        CanvasGeometry.bounds(0, 1920, landscape, CanvasTransform())
    }
}
