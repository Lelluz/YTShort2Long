package com.ytshort2long.data

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.ytshort2long.model.VideoSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VideoFiles(private val context: Context) {
    suspend fun inspect(uri: Uri): VideoSource = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "Video importato"
        MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(context, uri)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull() ?: 0
            val duration = number(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val rotation = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION).toInt()
            require(duration > 0 && width > 0 && height > 0) { "Il file non contiene un video leggibile." }
            VideoSource(uri.toString(), name, duration,
                if (rotation % 180 == 0) width else height,
                if (rotation % 180 == 0) height else width)
        }
    }

    suspend fun saveToGallery(file: File): Uri = withContext(Dispatchers.IO) {
        require(file.exists() && file.length() > 0) { "Esportazione non disponibile. Esporta nuovamente il video." }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/YTShort2Long")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) {
            "Impossibile creare il video nella galleria."
        }
        try {
            requireNotNull(resolver.openOutputStream(uri)).use { output -> file.inputStream().use { it.copyTo(output) } }
            val published = resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            check(published == 1) { "Impossibile completare il salvataggio." }
            uri
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    fun shareIntent(file: File, youtube: Boolean): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Video", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (youtube) setPackage("com.google.android.youtube")
        }
    }
}
