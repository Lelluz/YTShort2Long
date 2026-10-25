package com.ytshort2long.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.ytshort2long.data.VideoFiles
import com.ytshort2long.model.CanvasTransform
import com.ytshort2long.model.EditorDraft
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.video.ExportStore
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val draft: EditorDraft = EditorDraft(),
    val importing: Boolean = false,
    val saving: Boolean = false,
    val savedFile: String? = null,
    val message: String? = null,
)

class EditorViewModel(application: Application, private val savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val files = VideoFiles(application)
    private val mutableState = MutableStateFlow(EditorUiState(draft = savedState["draft"] ?: EditorDraft()))
    val state = mutableState.asStateFlow()
    val exportState = ExportStore.state

    fun importVideo(uri: Uri) {
        if (mutableState.value.importing || ExportStore.state.value.active) return
        viewModelScope.launch {
            mutableState.update { it.copy(importing = true, message = null) }
            try {
                val source = files.inspect(uri)
                val draft = EditorDraft(source)
                savedState["draft"] = draft
                mutableState.update { it.copy(draft = draft, importing = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update { it.copy(importing = false,
                    message = "Impossibile importare il video. ${error.localizedMessage ?: "Seleziona un altro file."}") }
            }
        }
    }

    fun edit(update: (EditorSettings) -> EditorSettings) {
        if (ExportStore.state.value.active) return
        val draft = mutableState.value.draft.let { it.copy(settings = update(it.settings).validated()) }
        savedState["draft"] = draft
        mutableState.update { it.copy(draft = draft) }
    }

    fun transform(value: CanvasTransform) = edit { it.copy(transform = value) }

    fun export() {
        val draft = mutableState.value.draft
        draft.source?.let { ExportStore.start(getApplication(), it, draft.settings) }
    }

    fun cancelExport() = ExportStore.cancel(getApplication())

    fun save(file: File) {
        if (mutableState.value.saving || mutableState.value.savedFile == file.absolutePath) return
        viewModelScope.launch {
            mutableState.update { it.copy(saving = true) }
            try {
                files.saveToGallery(file)
                mutableState.update { it.copy(saving = false, savedFile = file.absolutePath,
                    message = "Video salvato in Galleria · Movies/YTShort2Long") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.update { it.copy(saving = false, message = "Salvataggio non riuscito: ${error.localizedMessage}") }
            }
        }
    }

    fun message(text: String?) { mutableState.update { it.copy(message = text) } }
}
