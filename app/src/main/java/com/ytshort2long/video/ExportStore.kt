package com.ytshort2long.video

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.VideoSource
import java.io.File
import java.io.Serializable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ExportPhase { IDLE, PREPARING, RENDERING, COMPLETE, CANCELLED, ERROR }

data class ExportState(
    val phase: ExportPhase = ExportPhase.IDLE,
    val progress: Int? = null,
    val remainingSeconds: Long? = null,
    val file: File? = null,
    val error: String? = null,
) {
    val active: Boolean get() = phase == ExportPhase.PREPARING || phase == ExportPhase.RENDERING
}

data class ExportRequest(val source: VideoSource, val settings: EditorSettings) : Serializable

object ExportStore {
    private val mutableState = MutableStateFlow(ExportState())
    val state = mutableState.asStateFlow()

    fun start(context: Context, source: VideoSource, settings: EditorSettings) {
        if (mutableState.value.active) return
        mutableState.value = ExportState(phase = ExportPhase.PREPARING)
        try {
            ContextCompat.startForegroundService(context, Intent(context, ExportService::class.java)
                .putExtra(ExportService.REQUEST, ExportRequest(source, settings.validated())))
        } catch (error: Exception) {
            update(ExportState(phase = ExportPhase.ERROR, error = "Impossibile avviare l'esportazione: ${error.localizedMessage}"))
        }
    }

    fun cancel(context: Context) {
        if (mutableState.value.active) {
            context.startService(Intent(context, ExportService::class.java).setAction(ExportService.CANCEL))
        }
    }

    internal fun update(state: ExportState) { mutableState.value = state }
}
