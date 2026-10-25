package com.ytshort2long.video

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.ytshort2long.model.OutputSize
import com.ytshort2long.model.PaddingSegment
import com.ytshort2long.model.TextPosition

/** A single renderer avoids differences between padding preview and exported image inputs. */
object PaddingRenderer {
    fun render(segment: PaddingSegment, size: OutputSize): Bitmap {
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(segment.color)
        if (segment.text.isBlank()) return bitmap
        val unit = size.height / 1080f
        val margin = 48f * unit
        val inset = 24f * unit
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = segment.textColor
            textSize = segment.fontSize * unit
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        val textWidth = (size.width - 2 * margin - 2 * inset).toInt().coerceAtLeast(1)
        val maxLines = ((size.height - 2 * margin - 2 * inset) / (textPaint.fontSpacing * 1.1f)).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(segment.text, 0, segment.text.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.1f)
            .setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()
        val boxHeight = layout.height + 2 * inset
        val boxTop = when (segment.position) {
            TextPosition.TOP -> margin
            TextPosition.CENTER -> (size.height - boxHeight) / 2
            TextPosition.BOTTOM -> size.height - margin - boxHeight
        }
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = segment.boxColor
            alpha = (segment.boxOpacity * 255).toInt()
        }
        canvas.drawRoundRect(margin, boxTop, size.width - margin, boxTop + boxHeight, 12f * unit, 12f * unit, background)
        canvas.save()
        canvas.translate(margin + inset, boxTop + inset)
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }
}
