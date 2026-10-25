package com.ytshort2long.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Build
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.ytshort2long.MainActivity
import com.ytshort2long.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class ExportService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var transformer: Transformer? = null
    private var preparation: Job? = null
    private var progressJob: Job? = null
    private var workDir: File? = null
    private var partial: File? = null
    private var finished = false

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.export_channel), NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == CANCEL) {
            finish(ExportState(phase = ExportPhase.CANCELLED))
            return START_NOT_STICKY
        }
        if (preparation != null) return START_NOT_STICKY
        val request = intent?.let { IntentCompat.getSerializableExtra(it, REQUEST, ExportRequest::class.java) }
        if (request == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            val serviceType = if (Build.VERSION.SDK_INT >= 35) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
                else ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            // minSdk is 29. The platform API preserves the Android 15 mediaProcessing bit,
            // which older ServiceCompat implementations mask out as an unknown type.
            startForeground(NOTIFICATION_ID, notification(null), serviceType)
        } catch (error: Exception) {
            finish(ExportState(phase = ExportPhase.ERROR, error = "Servizio di esportazione non disponibile: ${error.localizedMessage}"))
            return START_NOT_STICKY
        }
        preparation = scope.launch {
            try {
                val renderDirectory = File(cacheDir, "render-${UUID.randomUUID()}")
                workDir = renderDirectory
                val target = withContext(Dispatchers.IO) {
                    // These directories are app-owned intermediates from interrupted previous processes.
                    cacheDir.listFiles()?.filter { it.isDirectory && it.name.startsWith("render-") && it != renderDirectory }
                        ?.forEach { it.deleteRecursively() }
                    check(renderDirectory.mkdirs()) { "Spazio di lavoro non disponibile." }
                    val exports = File(filesDir, "exports").apply { mkdirs() }
                    exports.listFiles()?.filter { it.name.endsWith(".partial") }?.forEach { it.delete() }
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())
                    File(exports, "YTShort2Long_${stamp}_${UUID.randomUUID().toString().take(6)}.mp4.partial")
                }
                partial = target
                val composition = CompositionFactory.create(request.source, request.settings, renderDirectory)
                val engine = Transformer.Builder(this@ExportService)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    // HDR decoder initialization and image/video transitions can exceed the
                    // physical-device default of 10 seconds. Keep a finite stall watchdog.
                    .setMaxDelayBetweenMuxerSamplesMs(60_000)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            val completed = File(target.parentFile, target.name.removeSuffix(".partial"))
                            if (!target.renameTo(completed)) {
                                finish(ExportState(phase = ExportPhase.ERROR, error = "Impossibile finalizzare il file MP4."))
                            } else {
                                partial = null
                                finish(ExportState(phase = ExportPhase.COMPLETE, progress = 100, file = completed))
                            }
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            val guidance = when (exportException.errorCode) {
                                ExportException.ERROR_CODE_MUXING_TIMEOUT ->
                                    "La scrittura del video si è bloccata. Riprova dopo aver chiuso le altre app video."
                                ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                                ExportException.ERROR_CODE_DECODER_INIT_FAILED ->
                                    "Il dispositivo non riesce a decodificare questo formato. Prova una copia MP4 H.264/SDR."
                                ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED,
                                ExportException.ERROR_CODE_ENCODER_INIT_FAILED ->
                                    "Encoder video non disponibile. Chiudi le altre app video e riprova."
                                else -> "Impossibile completare il video. Riprova o importa una copia MP4 H.264/SDR."
                            }
                            finish(ExportState(phase = ExportPhase.ERROR,
                                error = "$guidance (Codice ${exportException.errorCode})"))
                        }
                    }).build()
                transformer = engine
                engine.start(composition, target.absolutePath)
                ExportStore.update(ExportState(phase = ExportPhase.RENDERING))
                val started = SystemClock.elapsedRealtime()
                progressJob = scope.launch {
                    val holder = ProgressHolder()
                    while (isActive) {
                        val available = engine.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE
                        val progress = if (available) holder.progress.coerceIn(0, 99) else null
                        val remaining = progress?.takeIf { it >= 3 }?.let {
                            ((SystemClock.elapsedRealtime() - started) / 1000.0 * (100 - it) / it).toLong()
                        }
                        ExportStore.update(ExportState(phase = ExportPhase.RENDERING, progress = progress, remainingSeconds = remaining))
                        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(progress))
                        delay(500)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                finish(ExportState(phase = ExportPhase.ERROR, error = error.localizedMessage ?: "Impossibile elaborare il video."))
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(progress: Int?): Notification {
        val launch = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val cancel = PendingIntent.getService(this, 1, Intent(this, ExportService::class.java).setAction(CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("YTShort2Long · Esportazione")
            .setContentText(progress?.let { "Rendering $it%" } ?: "Preparazione video…")
            .setContentIntent(launch)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress ?: 0, progress == null)
            .addAction(0, "Annulla", cancel)
            .build()
    }

    private fun finish(state: ExportState) {
        if (finished) return
        finished = true
        progressJob?.cancel()
        transformer?.cancel()
        transformer = null
        preparation?.cancel()
        ExportStore.update(state)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        finish(ExportState(phase = ExportPhase.ERROR, error = "Tempo massimo di elaborazione raggiunto. Riprova con un video più breve."))
    }

    override fun onDestroy() {
        if (!finished && ExportStore.state.value.active) {
            ExportStore.update(ExportState(phase = ExportPhase.ERROR, error = "Esportazione interrotta. Riprova mantenendo l'app aperta."))
        }
        scope.cancel()
        transformer?.cancel()
        transformer = null
        // Both paths are private and exclusively owned by this service instance.
        val abandonedOutput = partial
        val abandonedWork = workDir
        CoroutineScope(Dispatchers.IO).launch {
            abandonedOutput?.delete()
            abandonedWork?.deleteRecursively()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val REQUEST = "export_request"
        const val CANCEL = "com.ytshort2long.CANCEL_EXPORT"
        private const val CHANNEL = "video_export"
        private const val NOTIFICATION_ID = 100
    }
}
