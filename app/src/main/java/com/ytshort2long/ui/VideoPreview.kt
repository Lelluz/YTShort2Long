package com.ytshort2long.ui

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoFrameProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.PlayerView
import com.ytshort2long.R
import com.ytshort2long.model.CanvasGeometry
import com.ytshort2long.model.CanvasTransform
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.OutputSize
import com.ytshort2long.model.TimelineSegment
import com.ytshort2long.model.VideoSource
import com.ytshort2long.model.formatDuration
import com.ytshort2long.model.segmentAt
import com.ytshort2long.video.CanvasEffect
import com.ytshort2long.video.PaddingRenderer
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
@Composable
fun VideoPreview(
    source: VideoSource,
    settings: EditorSettings,
    editable: Boolean,
    showHandles: Boolean,
    onTransform: (CanvasTransform) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val output = OutputSize.forSource(source, settings.landscape)
    val settingsRef = remember { AtomicReference(settings) }
    val currentSettings by rememberUpdatedState(settings)
    val currentTransformCallback by rememberUpdatedState(onTransform)
    val currentError by rememberUpdatedState(onError)
    var playing by rememberSaveable(source.uri) { mutableStateOf(false) }
    var position by rememberSaveable(source.uri) { mutableFloatStateOf(0f) }
    val total = settings.totalDurationMs(source)
    val segment = settings.segmentAt(position.toLong(), source)
    val player = remember(source.uri, output) {
        ExoPlayer.Builder(context).build().apply {
            setVideoEffects(listOf(CanvasEffect(output) { settingsRef.get() }))
            setSeekParameters(SeekParameters.EXACT)
            setMediaItem(MediaItem.fromUri(source.uri))
            prepare()
        }
    }
    DisposableEffect(player, owner) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playing = false
                currentError("Anteprima non disponibile: ${error.errorCodeName}. Prova un altro video.")
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                playing = false
                player.pause()
            }
        }
        player.addListener(listener)
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(settings, player) {
        settingsRef.set(settings)
        player.setVideoEffects(VideoFrameProcessor.REDRAW)
        position = position.coerceIn(0f, total.toFloat())
    }
    LaunchedEffect(player) {
        player.seekTo((position.toLong() - settings.intro.durationMs).coerceIn(0, source.durationMs))
    }
    LaunchedEffect(editable) {
        if (!editable) { playing = false; player.pause() }
    }
    LaunchedEffect(playing, segment, player) {
        if (playing && segment == TimelineSegment.VIDEO) {
            player.seekTo((position.toLong() - settings.intro.durationMs).coerceIn(0, source.durationMs))
            player.play()
        } else {
            player.pause()
        }
    }
    LaunchedEffect(playing, player) {
        var last = SystemClock.elapsedRealtime()
        while (playing) {
            delay(33)
            val now = SystemClock.elapsedRealtime()
            val liveSettings = settingsRef.get()
            val liveTotal = liveSettings.totalDurationMs(source)
            val activeSegment = liveSettings.segmentAt(position.toLong(), source)
            position = if (activeSegment == TimelineSegment.VIDEO) {
                when (player.playbackState) {
                    Player.STATE_ENDED -> (liveSettings.intro.durationMs + source.durationMs).toFloat()
                    Player.STATE_READY -> (liveSettings.intro.durationMs + player.currentPosition).toFloat()
                    else -> position
                }
            } else {
                (position + (now - last)).coerceAtMost(
                    if (activeSegment == TimelineSegment.INTRO) liveSettings.intro.durationMs.toFloat() else liveTotal.toFloat())
            }
            if (position >= liveTotal) { position = liveTotal.toFloat(); playing = false }
            last = now
        }
    }
    val padding = when (segment) {
        TimelineSegment.INTRO -> settings.intro
        TimelineSegment.OUTRO -> settings.outro
        TimelineSegment.VIDEO -> null
    }
    val paddingBitmap by produceState<Bitmap?>(null, padding, output) {
        value = if (padding == null) null else withContext(Dispatchers.Default) {
            val previewHeight = 540
            PaddingRenderer.render(padding, OutputSize((previewHeight * output.aspectRatio).toInt(), previewHeight))
        }
    }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val accent = MaterialTheme.colorScheme.primary
    Column {
        Box(Modifier.fillMaxWidth().aspectRatio(output.aspectRatio).clipToBounds().background(Color(settings.canvasColor))
            .onSizeChanged { canvasSize = it }
            .semantics { contentDescription = "Anteprima video. Usa zoom e posizione nella scheda Formato e Canvas." }) {
            AndroidView(
                factory = { LayoutInflater.from(it).inflate(R.layout.video_player, null) as PlayerView },
                update = {
                    it.player = player
                    it.visibility = if (segment == TimelineSegment.VIDEO) android.view.View.VISIBLE else android.view.View.INVISIBLE
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
            if (padding != null) {
                Box(Modifier.fillMaxSize().background(Color(padding.color)))
                paddingBitmap?.let { Image(it.asImageBitmap(), "Anteprima ${if (segment == TimelineSegment.INTRO) "intro" else "outro"}",
                    Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            }
            if (editable && showHandles && segment == TimelineSegment.VIDEO) {
                Canvas(Modifier.fillMaxSize()
                    .pointerInput(source.uri, output) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val live = CanvasGeometry.bounds(source.width, source.height, output, currentSettings.transform)
                            val corner = listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f).firstOrNull { (sx, sy) ->
                                val point = Offset((live.left + if (sx > 0) live.width else 0f) * size.width,
                                    (live.top + if (sy > 0) live.height else 0f) * size.height)
                                (down.position - point).getDistance() <= 24.dp.toPx()
                            }
                            down.consume()
                            do {
                                val event = awaitPointerEvent()
                                val old = currentSettings.transform
                                if (corner != null && event.changes.count { it.pressed } == 1) {
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change != null && change.pressed) {
                                        val delta = change.position - change.previousPosition
                                        currentTransformCallback(CanvasGeometry.resizeFromCorner(source, output, old,
                                            corner.first, corner.second, delta.x * output.width / size.width,
                                            delta.y * output.height / size.height))
                                    }
                                } else if (event.changes.any { it.pressed }) {
                                    val pan = event.calculatePan()
                                    currentTransformCallback(old.copy(zoom = old.zoom * event.calculateZoom(),
                                        offsetX = old.offsetX + pan.x / size.width,
                                        offsetY = old.offsetY + pan.y / size.height))
                                }
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }) {
                    val b = CanvasGeometry.bounds(source.width, source.height, output, settings.transform)
                    drawRect(accent, Offset(b.left * size.width, b.top * size.height),
                        Size(b.width * size.width, b.height * size.height), style = Stroke(1.dp.toPx()))
                    for ((sx, sy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
                        val center = Offset((b.left + if (sx > 0) b.width else 0f) * size.width,
                            (b.top + if (sy > 0) b.height else 0f) * size.height)
                        drawCircle(accent, 6.dp.toPx(), center)
                        drawCircle(Color(0xFF142214), 3.dp.toPx(), center)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = {
                if (position >= total) position = 0f
                playing = !playing
            }, enabled = editable, modifier = Modifier.size(48.dp)) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pausa" else "Riproduci")
            }
            Text(formatDuration(position.toLong()), style = MaterialTheme.typography.labelMedium)
            Slider(value = position.coerceIn(0f, total.toFloat()), onValueChange = {
                playing = false
                player.pause()
                position = it
                player.seekTo((it.toLong() - settings.intro.durationMs).coerceIn(0, source.durationMs))
            }, valueRange = 0f..total.toFloat(), enabled = editable,
                modifier = Modifier.weight(1f).semantics { contentDescription = "Posizione nella timeline completa" })
            Text(formatDuration(total), style = MaterialTheme.typography.labelMedium)
        }
        val name = when (segment) { TimelineSegment.INTRO -> "INTRO"; TimelineSegment.VIDEO -> "VIDEO"; TimelineSegment.OUTRO -> "OUTRO" }
        Text("$name  ·  ${output.width} × ${output.height}  ·  ${if (showHandles) "Trascina o pizzica per regolare" else "Anteprima della timeline"}",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp))
    }
}
