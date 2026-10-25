package com.ytshort2long.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ytshort2long.data.VideoFiles
import com.ytshort2long.R
import com.ytshort2long.model.CanvasTransform
import com.ytshort2long.model.EditorSettings
import com.ytshort2long.model.PaddingSegment
import com.ytshort2long.model.TextPosition
import com.ytshort2long.model.VideoSource
import com.ytshort2long.model.colorHex
import com.ytshort2long.model.formatDuration
import com.ytshort2long.model.parseHexColor
import com.ytshort2long.video.ExportPhase
import com.ytshort2long.video.ExportState
import java.util.Locale

@Composable
fun EditorScreen(viewModel: EditorViewModel) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val export by viewModel.exportState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importVideo)
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.export() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val source = ui.draft.source
    val settings = ui.draft.settings
    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(it); viewModel.message(null) }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(painterResource(R.drawable.app_logo), "Logo YTShort2Long", Modifier.size(64.dp))
                    Column(Modifier.weight(1f)) {
                        Text("YTShort2Long", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("VIDEO STUDIO  /  TUTTO SUL TUO DISPOSITIVO", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (source == null) {
                    EmptyEditor(importing = ui.importing, onImport = { picker.launch(arrayOf("video/*")) })
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            Text("${source.width} × ${source.height}  ·  ${formatDuration(source.durationMs)}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { picker.launch(arrayOf("video/*")) }, enabled = !export.active && !ui.importing) {
                            Text(if (ui.importing) "Importazione…" else "Cambia video")
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            if (export.active) {
                                // Unmount the player to release its decoder and GL textures before export.
                                Text("Anteprima sospesa durante l'esportazione", Modifier.fillMaxWidth().padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium)
                            } else {
                                VideoPreview(source, settings, editable = !ui.importing,
                                    showHandles = tab == 1, onTransform = viewModel::transform, onError = viewModel::message)
                            }
                        }
                    }
                    DurationSummary(source, settings)
                    // Read-only controls while rendering keep the visible draft aligned with the export snapshot.
                    if (!export.active) {
                        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent, divider = {}) {
                            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Padding e durata") })
                            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Formato e canvas") })
                        }
                        if (tab == 0) {
                            PaddingControls("Intro", settings.intro) { value -> viewModel.edit { it.copy(intro = value) } }
                            PaddingControls("Outro", settings.outro) { value -> viewModel.edit { it.copy(outro = value) } }
                            OutlinedButton(onClick = { viewModel.edit { it.extendToThreeMinutes(source) } }, Modifier.fillMaxWidth()) {
                                Text("Estendi ad almeno 3:01")
                            }
                        } else {
                            CanvasControls(settings, viewModel::edit)
                        }
                    }
                    ExportPanel(export, ui.saving, ui.savedFile, onExport = {
                        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else viewModel.export()
                    }, onCancel = viewModel::cancelExport, onSave = { export.file?.let(viewModel::save) }, onShare = {
                        export.file?.let { file ->
                            try {
                                val files = VideoFiles(context)
                                try { context.startActivity(files.shareIntent(file, youtube = true)) }
                                catch (_: ActivityNotFoundException) {
                                    context.startActivity(Intent.createChooser(files.shareIntent(file, youtube = false), "Condividi video"))
                                }
                            } catch (_: Exception) { viewModel.message("Impossibile condividere il video. Prova a salvarlo in Galleria.") }
                        }
                    }, enabled = !ui.importing)
                }
                Text("Creato per dare più spazio ai tuoi video.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

@Composable
private fun EmptyEditor(importing: Boolean, onImport: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Da verticale\na tutto schermo.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("Trasforma il tuo video in 16:9, aggiungi un'intro o estendi la durata. Un solo spazio per creare il tuo prossimo video.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(Modifier.size(70.dp, 124.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Movie, null, tint = MaterialTheme.colorScheme.secondary) }
                Text("→", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                Box(Modifier.size(148.dp, 84.dp).border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(46.dp, 82.dp).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Movie, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Button(onClick = onImport, enabled = !importing, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            if (importing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.FileUpload, null)
            Spacer(Modifier.width(10.dp))
            Text(if (importing) "Lettura del video…" else "Importa video")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Elaborazione locale · Nessun caricamento online", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DurationSummary(source: VideoSource, settings: EditorSettings) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("DURATA FINALE", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(formatDuration(settings.totalDurationMs(source)), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Text("${formatDuration(settings.intro.durationMs)} intro  +  ${formatDuration(source.durationMs)} video  +  ${formatDuration(settings.outro.durationMs)} outro",
                style = MaterialTheme.typography.bodySmall)
            Text("Il formato 16:9 o una durata oltre 3 minuti aiutano a preparare un video tradizionale. La classificazione finale è gestita da YouTube.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun PaddingControls(title: String, value: PaddingSegment, onChange: (PaddingSegment) -> Unit) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    var duration by rememberSaveable(title) { mutableStateOf(secondsText(value.durationMs)) }
    LaunchedEffect(value.durationMs) {
        if (duration.replace(',', '.').toDoubleOrNull()?.times(1000)?.toLong() != value.durationMs) duration = secondsText(value.durationMs)
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "Espanso" else "Compresso" }
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(if (value.durationMs == 0L) "Disattivata" else formatDuration(value.durationMs),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            if (expanded) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val number = duration.replace(',', '.').toDoubleOrNull()
                    val valid = number != null && number.isFinite() && number in 0.0..600.0
                    OutlinedTextField(value = duration, onValueChange = {
                        if (it.length <= 8) {
                            duration = it
                            it.replace(',', '.').toDoubleOrNull()?.takeIf { n -> n.isFinite() && n in 0.0..600.0 }
                                ?.let { n -> onChange(value.copy(durationMs = (n * 1000).toLong())) }
                        }
                    }, label = { Text("Durata $title (secondi)") }, isError = !valid, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = { Text(if (valid) "0 disattiva l'intervallo · massimo 600 s" else "Inserisci 0–600 s. Il valore non è stato applicato.") },
                        modifier = Modifier.fillMaxWidth())
                    ColorControl("Colore sfondo $title", value.color) { onChange(value.copy(color = it)) }
                    OutlinedTextField(value.text, onValueChange = { onChange(value.copy(text = it.take(500))) },
                        label = { Text("Testo $title (facoltativo)") }, minLines = 2, maxLines = 5,
                        supportingText = { Text("${value.text.length}/500 · Visibile solo nell'intervallo aggiunto") }, modifier = Modifier.fillMaxWidth())
                    if (value.text.isNotBlank()) {
                        ColorControl("Colore testo $title", value.textColor) { onChange(value.copy(textColor = it)) }
                        ColorControl("Colore box $title", value.boxColor) { onChange(value.copy(boxColor = it)) }
                        LabeledSlider("Opacità box $title", value.boxOpacity, 0f..1f, "${(value.boxOpacity * 100).toInt()}%") {
                            onChange(value.copy(boxOpacity = it))
                        }
                        LabeledSlider("Dimensione testo $title", value.fontSize, 24f..120f, "${value.fontSize.toInt()} px") {
                            onChange(value.copy(fontSize = it))
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((position, label) in listOf(TextPosition.TOP to "Alto", TextPosition.CENTER to "Centro", TextPosition.BOTTOM to "Basso")) {
                                FilterChip(value.position == position, onClick = { onChange(value.copy(position = position)) }, label = { Text(label) },
                                    modifier = Modifier.semantics { contentDescription = "Allineamento $title: $label" })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasControls(settings: EditorSettings, edit: ((EditorSettings) -> EditorSettings) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Canvas orizzontale 16:9", style = MaterialTheme.typography.titleMedium)
                    Text("1920 × 1080 · Il video resta proporzionato", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(settings.landscape, onCheckedChange = { checked -> edit { it.copy(landscape = checked) } },
                    modifier = Modifier.semantics { contentDescription = "Attiva formato orizzontale 16:9" })
            }
            ColorControl("Colore canvas", settings.canvasColor) { color -> edit { it.copy(canvasColor = color) } }
            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Pizzica per ingrandire, trascina per spostare.\nLe maniglie ridimensionano dai quattro angoli.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LabeledSlider("Zoom", settings.transform.zoom, 0.25f..6f, String.format(Locale.ROOT, "%.2f×", settings.transform.zoom)) { zoom ->
                edit { it.copy(transform = it.transform.copy(zoom = zoom)) }
            }
            LabeledSlider("Posizione orizzontale", settings.transform.offsetX, -1f..1f, "${(settings.transform.offsetX * 100).toInt()}%") { x ->
                edit { it.copy(transform = it.transform.copy(offsetX = x)) }
            }
            LabeledSlider("Posizione verticale", settings.transform.offsetY, -1f..1f, "${(settings.transform.offsetY * 100).toInt()}%") { y ->
                edit { it.copy(transform = it.transform.copy(offsetY = y)) }
            }
            OutlinedButton(onClick = { edit { it.copy(transform = CanvasTransform()) } }, Modifier.fillMaxWidth()) { Text("Ripristina centratura e dimensioni") }
            Text("Tutto ciò che supera i bordi del canvas viene ritagliato nell'esportazione.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ColorControl(label: String, color: Int, onChange: (Int) -> Unit) {
    var text by remember(color) { mutableStateOf(colorHex(color)) }
    val valid = parseHexColor(text) != null
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(38.dp).background(Color(color), RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)))
        OutlinedTextField(text, onValueChange = { input ->
            if (input.length <= 7) { text = input; parseHexColor(input)?.let(onChange) }
        }, label = { Text(label) }, singleLine = true, isError = !valid,
            supportingText = { Text(if (valid) "Hex #RRGGBB" else "Hex non valido: colore non applicato") }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: String, change: (Float) -> Unit) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(display, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value, onValueChange = change, valueRange = range,
            modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun ExportPanel(state: ExportState, saving: Boolean, savedFile: String?, onExport: () -> Unit,
    onCancel: () -> Unit, onSave: () -> Unit, onShare: () -> Unit, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider()
        Text("Esportazione", style = MaterialTheme.typography.titleLarge)
        Text("MP4 · H.264 / AAC · fino a 1080p · 30 fps", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.active) {
            val completing = state.progress == 99
            Text(when {
                state.phase == ExportPhase.PREPARING -> "Preparazione della timeline…"
                completing -> "Completamento del video…"
                else -> "Rendering ${state.progress?.let { "$it%" } ?: "in corso…"}"
            })
            state.progress?.takeUnless { completing }?.let { LinearProgressIndicator(progress = { it / 100f }, Modifier.fillMaxWidth()) }
                ?: LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (completing) "Attendi il completamento del file."
                else state.remainingSeconds?.let { "Tempo rimanente stimato: ${formatDuration(it * 1000)}" } ?: "Calcolo del tempo rimanente…",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onCancel, Modifier.fillMaxWidth()) { Text("Annulla esportazione") }
        } else {
            if (state.phase == ExportPhase.ERROR) Text(state.error ?: "Esportazione non riuscita", color = MaterialTheme.colorScheme.error)
            if (state.phase == ExportPhase.CANCELLED) Text("Esportazione annullata. Puoi continuare a modificare il video.")
            if (state.phase == ExportPhase.COMPLETE && state.file != null) {
                Text("Ultima esportazione pronta", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                val saved = savedFile == state.file.absolutePath
                OutlinedButton(onClick = onSave, enabled = !saving && !saved, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.SaveAlt, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (saving) "Salvataggio…" else if (saved) "Salvato in Galleria" else "Salva in Galleria")
                }
                OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Condividi su YouTube")
                }
            }
            Button(onClick = onExport, enabled = enabled && !saving, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text(if (state.phase == ExportPhase.COMPLETE) "Esporta versione attuale" else "Esporta video")
            }
        }
    }
}

private fun secondsText(ms: Long): String = if (ms % 1000 == 0L) (ms / 1000).toString() else (ms / 1000.0).toString()
