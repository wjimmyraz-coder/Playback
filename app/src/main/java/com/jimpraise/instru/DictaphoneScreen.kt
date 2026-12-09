package com.jimpraise.instru

import android.Manifest
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mpilalao ny fandraisana (MediaPlayer, misaraka amin'ny ExoPlayer an'ny Baiboly sy ny Playback).
 * Mangataka audio focus rehefa mihaino fandraisana: mijanona ho azy ny Baiboly/Playback (izay mitandrina ny focus),
 * ary mijanona ity raha misy mpilalao hafa mandray ny focus.
 */
class DictaPlayer(ctx: Context) {
    private val app = ctx.applicationContext
    private val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var mp: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null

    var playingPath by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableStateOf(0L)
    var durationMs by mutableStateOf(0L)

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
    }

    private val ticker = object : Runnable {
        override fun run() {
            val p = mp ?: return
            if (isPlaying) {
                try { positionMs = p.currentPosition.toLong() } catch (_: Exception) {}
                handler.postDelayed(this, 200L)
            }
        }
    }

    private fun requestFocus(): Boolean {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focus = req
        return am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        focus?.let { try { am.abandonAudioFocusRequest(it) } catch (_: Exception) {} }
        focus = null
    }

    /** true = tsy nisy olana. */
    fun toggle(r: Rec): Boolean {
        val path = r.file.absolutePath
        if (playingPath == path && mp != null) {
            if (isPlaying) pause() else resume()
            return true
        }
        release()
        return try {
            val p = MediaPlayer()
            p.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            p.setDataSource(path)
            p.prepare()
            p.setOnCompletionListener {
                isPlaying = false
                positionMs = 0L
                abandonFocus()
                try { it.seekTo(0) } catch (_: Exception) {}
            }
            p.setOnErrorListener { _, _, _ -> release(); true }
            mp = p
            playingPath = path
            durationMs = p.duration.toLong()
            positionMs = 0L
            resume()
            true
        } catch (_: Exception) {
            release()
            false
        }
    }

    fun resume() {
        val p = mp ?: return
        requestFocus()
        try {
            p.start()
            isPlaying = true
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        } catch (_: Exception) { release() }
    }

    fun pause() {
        val p = mp ?: return
        try { if (p.isPlaying) p.pause() } catch (_: Exception) {}
        isPlaying = false
        try { positionMs = p.currentPosition.toLong() } catch (_: Exception) {}
        handler.removeCallbacks(ticker)
        abandonFocus()
    }

    fun seekTo(ms: Long) {
        val p = mp ?: return
        try { p.seekTo(ms.toInt()); positionMs = ms } catch (_: Exception) {}
    }

    fun release() {
        handler.removeCallbacks(ticker)
        try { mp?.release() } catch (_: Exception) {}
        mp = null
        playingPath = null
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
        abandonFocus()
    }
}

private val RecRed = Color(0xFFE53935)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictaphoneScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val skin = LocalSkin.current
    val status = DictaState.status
    val busy = status != RecStatus.IDLE

    val snack = remember { SnackbarHostState() }
    fun say(msg: String) { scope.launch { snack.showSnackbar(msg) } }

    var recs by remember { mutableStateOf(emptyList<Rec>()) }
    val version = DictaState.version
    LaunchedEffect(version) { recs = withContext(Dispatchers.IO) { DictaStore.list(ctx) } }

    val player = remember { DictaPlayer(ctx) }
    DisposableEffect(Unit) { onDispose { player.release() } }

    LaunchedEffect(DictaState.message) {
        DictaState.message?.let { snack.showSnackbar(it); DictaState.message = null }
    }

    var format by remember { mutableStateOf(DictaSettings.format(ctx)) }
    var quality by remember { mutableStateOf(DictaSettings.quality(ctx)) }
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Rec?>(null) }
    var deleteTarget by remember { mutableStateOf<Rec?>(null) }
    var exportTarget by remember { mutableStateOf<Rec?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) DictaphoneService.start(ctx) else say(Dicta.micDenied)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val r = exportTarget
        exportTarget = null
        if (uri != null && r != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { DictaStore.exportTo(ctx, r, uri) }
            say(if (ok) Dicta.exported else Dicta.exportFailed)
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val n = withContext(Dispatchers.IO) { DictaStore.backupTo(ctx, uri) }
            say(if (n >= 0) Dicta.backedUp(n) else Dicta.backupFailed)
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val n = withContext(Dispatchers.IO) { DictaStore.restoreFrom(ctx, uri) }
            say(if (n >= 0) Dicta.restored(n) else Dicta.restoreFailed)
        }
    }

    fun startRec() {
        player.release()
        if (DictaphoneService.hasMicPermission(ctx)) {
            DictaphoneService.start(ctx)
        } else {
            vm.skipNextLock = true
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val shown = remember(recs, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) recs else recs.filter { it.baseName.lowercase(Locale.ROOT).contains(q) }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 720.dp).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---------------- Panneau d'enregistrement ----------------
            item {
                JimCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            when (status) {
                                RecStatus.IDLE -> Dicta.ready
                                RecStatus.RECORDING -> Dicta.recording
                                RecStatus.PAUSED -> Dicta.paused
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (status == RecStatus.RECORDING) RecRed else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            Dicta.fmtDur(DictaState.elapsedMs),
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        Waveform(DictaState.levels, status == RecStatus.RECORDING, Modifier.fillMaxWidth().height(84.dp))
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                            when (status) {
                                RecStatus.IDLE -> BigRoundButton(RecRed, Icons.Default.Mic, Dicta.record) { startRec() }
                                RecStatus.RECORDING -> {
                                    JimFilledIconButton(
                                        onClick = { DictaphoneService.send(ctx, DictaphoneService.ACTION_PAUSE) },
                                        modifier = Modifier.size(64.dp)
                                    ) { JimIcon(Icons.Default.Pause, Dicta.pause, Modifier.size(30.dp)) }
                                    BigRoundButton(RecRed, Icons.Default.Stop, Dicta.stop) {
                                        DictaphoneService.send(ctx, DictaphoneService.ACTION_STOP)
                                    }
                                }
                                RecStatus.PAUSED -> {
                                    JimFilledIconButton(
                                        onClick = { DictaphoneService.send(ctx, DictaphoneService.ACTION_RESUME) },
                                        modifier = Modifier.size(64.dp)
                                    ) { JimIcon(Icons.Default.Mic, Dicta.resume, Modifier.size(30.dp)) }
                                    BigRoundButton(RecRed, Icons.Default.Stop, Dicta.stop) {
                                        DictaphoneService.send(ctx, DictaphoneService.ACTION_STOP)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            Dicta.bgHint + "\n" + Dicta.offlineNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // ---------------- Safidy: endrika sy kalitao ----------------
            item {
                JimCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(Dicta.format, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = format == 0, enabled = !busy,
                                onClick = { format = 0; DictaSettings.setFormat(ctx, 0) },
                                label = { Text("M4A (AAC)") }
                            )
                            FilterChip(
                                selected = format == 1, enabled = !busy,
                                onClick = { format = 1; DictaSettings.setFormat(ctx, 1) },
                                label = { Text("WAV") }
                            )
                        }
                        Text(Dicta.quality, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(Dicta.qLow, Dicta.qStd, Dicta.qHigh).forEachIndexed { i, label ->
                                FilterChip(
                                    selected = quality == i, enabled = !busy,
                                    onClick = { quality = i; DictaSettings.setQuality(ctx, i) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text(Dicta.qNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // ---------------- Lisitry ny fandraisana ----------------
            item {
                Text(
                    Dicta.myRecordings + " (" + recs.size + ")",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (recs.isNotEmpty()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text(Dicta.search) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        Dicta.empty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(shown, key = { it.file.absolutePath }) { r ->
                    RecRow(
                        r = r,
                        player = player,
                        canPlay = !busy,
                        onPlay = { if (!player.toggle(r)) say(Dicta.playError) },
                        onRename = { renameTarget = r },
                        onShare = {
                            vm.skipNextLock = true
                            try { ctx.startActivity(DictaStore.shareIntent(ctx, r)) } catch (_: Exception) { say(Dicta.exportFailed) }
                        },
                        onExport = {
                            vm.skipNextLock = true
                            exportTarget = r
                            exportLauncher.launch(r.fileName)
                        },
                        onDelete = { deleteTarget = r }
                    )
                }
            }

            // ---------------- Sauvegarde et restauration ----------------
            item {
                JimCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(Dicta.backupTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(Dicta.backupInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            JimOutlinedButton(
                                onClick = {
                                    if (recs.isEmpty()) say(Dicta.nothingToBackup) else {
                                        vm.skipNextLock = true
                                        backupLauncher.launch(
                                            "jim-dictaphone-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".zip"
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                JimIcon(Icons.Default.Backup, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(Dicta.backupDo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            JimOutlinedButton(
                                onClick = {
                                    vm.skipNextLock = true
                                    restoreLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                JimIcon(Icons.Default.Restore, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(Dicta.backupRestore, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }

        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }

    // ---------------- Dialogs ----------------
    renameTarget?.let { r ->
        var text by remember(r) { mutableStateOf(r.baseName) }
        JimAlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(Dicta.rename) },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, label = { Text(Dicta.name) })
            },
            confirmButton = {
                TextButton(onClick = {
                    val wasPlaying = player.playingPath == r.file.absolutePath
                    if (wasPlaying) player.release()
                    if (!DictaStore.rename(ctx, r, text)) say(Dicta.renameFailed)
                    renameTarget = null
                }) { Text(Dicta.ok) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(Dicta.cancel) } }
        )
    }
    deleteTarget?.let { r ->
        JimAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(Dicta.deleteTitle) },
            text = { Text(r.baseName + "\n\n" + Dicta.deleteWarn) },
            confirmButton = {
                TextButton(onClick = {
                    if (player.playingPath == r.file.absolutePath) player.release()
                    DictaStore.delete(r)
                    deleteTarget = null
                }) { Text(Dicta.delete, color = RecRed) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(Dicta.cancel) } }
        )
    }
}

@Composable
private fun BigRoundButton(color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    val skin = LocalSkin.current
    Box(
        Modifier
            .size(84.dp)
            .shadow(14.dp, CircleShape, ambientColor = color.copy(alpha = 0.4f), spotColor = color.copy(alpha = 0.8f))
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(lighten(color, 0.30f), color, darken(color, 0.35f))))
            .border(2.dp, skin.borderBrush(), CircleShape)
            .clickable(onClickLabel = desc, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(icon, desc, Modifier.size(40.dp), Color.White)
    }
}

@Composable
private fun Waveform(levels: FloatArray, active: Boolean, modifier: Modifier) {
    val skin = LocalSkin.current
    val barColor = if (active) RecRed else skin.glow
    Canvas(modifier) {
        val barW = 4.dp.toPx()
        val gap = 3.dp.toPx()
        val step = barW + gap
        val maxBars = (size.width / step).toInt().coerceAtLeast(1)
        val mid = size.height / 2f
        // ligne centrale fixe
        drawLine(barColor.copy(alpha = 0.25f), Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1.dp.toPx())
        val data = if (levels.size > maxBars) levels.copyOfRange(levels.size - maxBars, levels.size) else levels
        // dessiné de droite à gauche: le plus récent à droite
        data.forEachIndexed { i, v ->
            val x = size.width - (data.size - i) * step
            val h = (v.coerceIn(0f, 1f) * size.height * 0.95f).coerceAtLeast(3.dp.toPx())
            drawLine(
                barColor.copy(alpha = 0.35f + 0.65f * (i.toFloat() / data.size.coerceAtLeast(1))),
                Offset(x + barW / 2f, mid - h / 2f),
                Offset(x + barW / 2f, mid + h / 2f),
                strokeWidth = barW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun RecRow(
    r: Rec,
    player: DictaPlayer,
    canPlay: Boolean,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val current = player.playingPath == r.file.absolutePath
    var menu by remember { mutableStateOf(false) }
    JimCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JimFilledIconButton(onClick = onPlay, enabled = canPlay, modifier = Modifier.size(48.dp)) {
                    JimIcon(
                        if (current && player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        Dicta.play, Modifier.size(26.dp)
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(r.baseName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        Dicta.details(r) + " · " + r.ext.uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    androidx.compose.material3.IconButton(onClick = { menu = true }) {
                        JimIcon(Icons.Default.MoreVert, null)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(Dicta.rename) },
                            leadingIcon = { JimIcon(Icons.Default.Edit, null) },
                            onClick = { menu = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text(Dicta.share) },
                            leadingIcon = { JimIcon(Icons.Default.Share, null) },
                            onClick = { menu = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text(Dicta.export) },
                            leadingIcon = { JimIcon(Icons.Default.Download, null) },
                            onClick = { menu = false; onExport() }
                        )
                        DropdownMenuItem(
                            text = { Text(Dicta.delete, color = RecRed) },
                            leadingIcon = { JimIcon(Icons.Default.Delete, null, tint = RecRed) },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
            }
            if (current) {
                val dur = player.durationMs.coerceAtLeast(1L)
                Slider(
                    value = player.positionMs.coerceIn(0L, dur).toFloat(),
                    onValueChange = { player.seekTo(it.toLong()) },
                    valueRange = 0f..dur.toFloat()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Dicta.fmtDur(player.positionMs), style = MaterialTheme.typography.bodySmall)
                    Text(Dicta.fmtDur(player.durationMs), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
