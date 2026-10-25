package com.ytshort2long.video

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.ytshort2long.model.CanvasGeometry
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.OutputSize
import kotlin.math.pow

/** The same shader and normalized geometry are used for preview and export. */
@OptIn(UnstableApi::class)
class CanvasEffect(
    private val output: OutputSize,
    private val settings: () -> EditorSettings,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        CanvasProgram(context, output, settings, useHdr)
}

@OptIn(UnstableApi::class)
private class CanvasProgram(
    context: Context,
    private val output: OutputSize,
    private val settings: () -> EditorSettings,
    useHdr: Boolean,
) : BaseGlShaderProgram(useHdr, 1) {
    private val program = try {
        GlProgram(context, "shaders/canvas.vert", "shaders/canvas.frag").apply {
            setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), 4)
        }
    } catch (error: Exception) {
        throw VideoFrameProcessingException(error)
    }
    private var inputWidth = 1
    private var inputHeight = 1

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth
        this.inputHeight = inputHeight
        return Size(output.width, output.height)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val current = settings()
            val bounds = CanvasGeometry.bounds(inputWidth, inputHeight, output, current.transform)
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatsUniform("uContentSize", floatArrayOf(bounds.width, bounds.height))
            program.setFloatsUniform("uOffset", floatArrayOf(current.transform.offsetX, -current.transform.offsetY))
            // Media3 intermediate SDR textures use linear RGB BT.709.
            fun linear(shift: Int): Float {
                val srgb = ((current.canvasColor ushr shift) and 255) / 255f
                return if (srgb <= 0.04045f) srgb / 12.92f else ((srgb + 0.055f) / 1.055f).pow(2.4f)
            }
            program.setFloatsUniform("uBackground", floatArrayOf(linear(16), linear(8), linear(0)))
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error, presentationTimeUs)
        }
    }

    override fun release() {
        try { program.delete() } finally { super.release() }
    }
}
