package com.jimpraise.instru

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Soratra amin'ny 3 fiteny ho an'ny Mini Studio. */
object Stu {
    val title get() = "Mini Studio"
    val tileSub get() = tr("Multipiste · offline", "Multipiste · hors ligne", "Multitrack · offline")
    val newProject get() = tr("Tetikasa vaovao", "Nouveau projet", "New project")
    val noProjects get() = tr(
        "Tsy mbola misy tetikasa. Tsindrio « Tetikasa vaovao » mba hanombohana.",
        "Aucun projet. Touchez « Nouveau projet » pour commencer.",
        "No projects yet. Tap “New project” to start."
    )
    val importInstru get() = tr("Hampiditra instrumental", "Importer instrumental", "Import instrumental")
    val addVocal get() = tr("Piste vocale", "Piste vocale", "Vocal track")
    val instrumental get() = tr("Instrumental", "Instrumental", "Instrumental")
    val voice get() = tr("Feo", "Voix", "Voice")
    val cut get() = tr("Tapaho", "Couper", "Split")
    val duplicate get() = tr("Avereno", "Dupliquer", "Duplicate")
    val delete get() = tr("Fafao", "Supprimer", "Delete")
    val undo get() = tr("Hanafoana", "Annuler", "Undo")
    val redo get() = tr("Averina", "Rétablir", "Redo")
    val play get() = tr("Alefaso", "Lecture", "Play")
    val pauseL get() = tr("Ajanony", "Pause", "Pause")
    val stopL get() = tr("Atsaharo", "Arrêter", "Stop")
    val zoomIn get() = tr("Hanalehibe", "Zoom +", "Zoom in")
    val zoomOut get() = tr("Hanamaivana", "Zoom −", "Zoom out")
    val back get() = tr("Hiverina", "Retour", "Back")
    val cancel get() = tr("Aoka ihany", "Annuler", "Cancel")
    val ok get() = tr("Eny", "OK", "OK")
    val rename get() = tr("Ovay ny anarana", "Renommer", "Rename")
    val importing get() = tr("Mampiditra sy mamadika ny audio…", "Import et conversion de l'audio…", "Importing and converting audio…")
    val importFailed get() = tr(
        "Tsy azo novakiana io rakitra io. Andramo MP3 na WAV hafa.",
        "Impossible de lire ce fichier. Essayez un autre MP3 ou WAV.",
        "Could not read this file. Try another MP3 or WAV."
    )
    val selectClip get() = tr("Misafidiana clip aloha (tsindrio ny lahatsoratra eo amin'ny piste).", "Sélectionnez d'abord un clip (touchez-le sur la piste).", "Select a clip first (tap it on the track).")
    val cutHere get() = tr("Ny playhead dia tsy ao anatin'ny clip voafidy.", "Le curseur de lecture n'est pas dans le clip sélectionné.", "The playhead is not inside the selected clip.")
    val emptyHint get() = tr(
        "Ampidiro ny instrumental (MP3 / WAV) hanombohana.",
        "Importez un instrumental (MP3 / WAV) pour commencer.",
        "Import an instrumental (MP3 / WAV) to begin."
    )
    val tone get() = tr("Tonalité", "Tonalité", "Key")
    val volShort get() = tr("Vol", "Vol", "Vol")
    val panShort get() = tr("Pan", "Pan", "Pan")
    val deleteTrackQ get() = tr("Fafana ve ity piste ity?", "Supprimer cette piste ?", "Delete this track?")
    val deleteProjectQ get() = tr("Fafana ve ity tetikasa?", "Supprimer ce projet ?", "Delete this project?")
    val deleteProjectNote get() = tr(
        "Ny rakitra audio ao anatin'ity tetikasa ity ihany no fafana.",
        "Seuls les fichiers audio de ce projet Mini Studio sont supprimés.",
        "Only the audio files of this Mini Studio project are deleted."
    )
    val sendToStudio get() = tr("Alefa any amin'ny Mini Studio", "Envoyer vers Mini Studio", "Send to Mini Studio")
    val sendConcertBtn get() = tr("Alefa ny Concert any amin'ny Mini Studio", "Envoyer le Concert vers Mini Studio", "Send Concert to Mini Studio")
    val sendTitle get() = tr("Alefa any amin'ny Mini Studio", "Envoyer vers Mini Studio", "Send to Mini Studio")
    val sendConcertTitle get() = tr("Alefa ny Concert", "Envoyer le Concert", "Send the Concert")
    fun sendConcertInfo(n: Int) = tr("$n playback araka ny ordre", "$n playbacks dans l'ordre du Concert", "$n playbacks in Concert order")
    val addToProject get() = tr("Na ampio amin'ny tetikasa:", "Ou ajouter au projet :", "Or add to project:")
    val sending get() = tr("Fanomanana ho an'ny Mini Studio…", "Préparation pour Mini Studio…", "Preparing for Mini Studio…")
    val background get() = tr("Ao ambadika", "En arrière-plan", "In background")
    val concertTrack get() = tr("Concert", "Concert", "Concert")
    fun sendFailed(title: String) = tr(
        "Tsy nahomby ny fanomanana: $title",
        "Échec de la préparation : $title",
        "Could not prepare: $title"
    )
    fun tracks(n: Int) = tr("$n piste", "$n piste(s)", "$n track(s)")
}

private val VocalColors = listOf(Color(0xFFFFB74D), Color(0xFFBA68C8), Color(0xFF81C784), Color(0xFFE57373), Color(0xFF4DB6AC))
private val InstruColor = Color(0xFF4FC3F7)

private fun trackColor(p: StudioProject, t: StudioTrack): Color {
    if (t.type == StudioTrackType.INSTRU) return InstruColor
    val idx = p.tracks.filter { it.type == StudioTrackType.VOCAL }.indexOfFirst { it.id == t.id }
    return VocalColors[max(0, idx) % VocalColors.size]
}

private fun fmtTime(frames: Long): String {
    val tenths = frames * 10 / STUDIO_SR
    val m = tenths / 600
    val s = (tenths / 10) % 60
    val t = tenths % 10
    return "%d:%02d.%d".format(m, s, t)
}

// =====================================================================
//  ENTRÉE: liste des projets <-> éditeur
// =====================================================================

@Composable
fun MiniStudioScreen() {
    val ctx = LocalContext.current
    val store = remember { StudioStore(ctx) }
    val initialId = remember { StudioBridge.openId }
    var openId by remember { mutableStateOf<String?>(initialId) }
    LaunchedEffect(Unit) { StudioBridge.openId = null }
    val id = openId
    if (id == null) {
        StudioProjectList(store) { openId = it }
    } else {
        StudioEditor(store, id) { openId = null }
    }
}

@Composable
private fun StudioProjectList(store: StudioStore, onOpen: (String) -> Unit) {
    val s = LocalSkin.current
    var list by remember { mutableStateOf<List<StudioStore.Summary>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var toDelete by remember { mutableStateOf<StudioStore.Summary?>(null) }
    LaunchedEffect(reload) { list = withContext(Dispatchers.IO) { store.list() } }
    val df = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        JimButton(
            onClick = {
                val name = tr("Tetikasa", "Projet", "Project") + " " + SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                val p = store.create(name)
                onOpen(p.id)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            JimIcon(Icons.Default.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(Stu.newProject, color = s.onButton)
        }
        if (list.isEmpty()) {
            Text(Stu.noProjects, color = s.text.copy(alpha = 0.75f), fontSize = 14.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.id }) { it ->
                    JimCard(Modifier.fillMaxWidth().clickable { onOpen(it.id) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            JimIcon(Icons.Default.MusicNote, null, Modifier.size(28.dp), s.icon)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(it.name, color = s.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = buildString {
                                    append(df.format(Date(it.updated)))
                                    append(" · "); append(Stu.tracks(it.tracks))
                                    if (it.key >= 0) { append(" · "); append(StudioKey.label(it.key)) }
                                    if (it.bpm > 0) { append(" · "); append(it.bpm); append(" BPM") }
                                }
                                Text(sub, color = s.text.copy(alpha = 0.7f), fontSize = 12.sp)
                            }
                            IconButton(onClick = { toDelete = it }) { JimIcon(Icons.Default.Delete, Stu.delete, tint = s.icon) }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { d ->
        JimAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(Stu.deleteProjectQ) },
            text = { Text("${d.name}\n${Stu.deleteProjectNote}") },
            confirmButton = {
                JimButton(onClick = { store.delete(d.id); toDelete = null; reload++ }) { Text(Stu.delete, color = s.onButton) }
            },
            dismissButton = { JimOutlinedButton(onClick = { toDelete = null }) { Text(Stu.cancel, color = s.text) } }
        )
    }
}

// =====================================================================
//  ÉDITEUR MULTIPISTE
// =====================================================================

@Composable
private fun StudioEditor(store: StudioStore, projectId: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val s = LocalSkin.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()

    val loaded = remember(projectId) { store.load(projectId) }
    if (loaded == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val session = remember(projectId) { StudioSession(loaded) }
    val projDir = remember(projectId) { store.dir(projectId) }
    val engine = remember(projectId) { StudioEngine(projDir) }
    val project = session.project
    SideEffect { engine.project = project }

    // Sauvegarde automatique (debounce) + sauvegarde finale à la sortie
    LaunchedEffect(session) {
        snapshotFlow { session.project }.collectLatest { p ->
            delay(700)
            withContext(Dispatchers.IO) { store.save(p) }
        }
    }
    DisposableEffect(session) {
        onDispose {
            engine.release()
            try { store.save(session.project) } catch (_: Throwable) {}
        }
    }

    BackHandler { onClose() }

    // Waveform peaks
    val peaks = remember(projectId) { mutableStateMapOf<String, ByteArray>() }
    val sources = project.tracks.flatMap { t -> t.clips.map { it.source } }.toSet()
    LaunchedEffect(sources) {
        for (src in sources) {
            if (!peaks.containsKey(src)) {
                val pk = withContext(Dispatchers.IO) { StudioMedia.peaksFor(projDir, src) }
                if (pk != null) peaks[src] = pk
            }
        }
    }

    var sel by remember { mutableStateOf<Pair<String, String>?>(null) } // trackId to clipId
    var pxPerSec by remember { mutableStateOf(60f * density) }
    var scrollPx by remember { mutableStateOf(0f) }
    var viewportW by remember { mutableStateOf(0f) }
    var msg by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var importProgress by remember { mutableStateOf(0f) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteTrackId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(msg) { if (msg != null) { delay(4000); msg = null } }

    val ppsU by rememberUpdatedState(pxPerSec)
    val scrollU by rememberUpdatedState(scrollPx)
    val vwU by rememberUpdatedState(viewportW)

    fun maxScroll(): Float {
        val fpp = STUDIO_SR / pxPerSec.toDouble()
        return max(0f, (session.project.totalFrames / fpp).toFloat() - vwU * 0.25f)
    }
    fun scrollBy(dx: Float) { scrollPx = (scrollPx + dx).coerceIn(0f, maxScroll()) }

    // Suivi du playhead pendant la lecture
    LaunchedEffect(engine) {
        snapshotFlow { engine.position }.collect { pos ->
            if (engine.playing && vwU > 0f) {
                val fpp = STUDIO_SR / ppsU.toDouble()
                val x = (pos / fpp).toFloat() - scrollU
                if (x > vwU * 0.92f || x < 0f) scrollPx = max(0f, (pos / fpp).toFloat() - vwU * 0.1f)
            }
        }
    }

    fun startImport(uri: android.net.Uri) {
        scope.launch {
            importing = true
            importProgress = 0f
            val res = withContext(Dispatchers.IO) {
                val r = StudioMedia.importToPcm(ctx, uri, store.mediaDir(projectId)) { importProgress = it }
                if (r == null) null else {
                    val an = try { StudioMedia.analyze(java.io.File(projDir, r.relPath)) } catch (_: Throwable) { StudioMedia.Analysis(-1, 0) }
                    r to an
                }
            }
            importing = false
            if (res == null) { msg = Stu.importFailed; return@launch }
            val (imp, an) = res
            val clip = StudioClip(StudioIds.newId("c"), imp.relPath, imp.frames, 0L, 0L, imp.frames)
            session.edit { p ->
                val n = p.tracks.count { it.type == StudioTrackType.INSTRU }
                val track = StudioTrack(
                    StudioIds.newId("t"),
                    if (n == 0) Stu.instrumental else "${Stu.instrumental} ${n + 1}",
                    StudioTrackType.INSTRU,
                    clips = listOf(clip)
                )
                val withTrack = StudioOps.addTrack(p, track)
                // La tonalité / BPM sont ceux du premier instrumental du projet.
                if (n == 0) withTrack.copy(key = an.key, bpm = an.bpm) else withTrack
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startImport(uri)
    }

    Column(Modifier.fillMaxSize()) {
        // ---------------- barre du haut
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onClose() }) { JimIcon(Icons.AutoMirrored.Filled.ArrowBack, Stu.back, tint = s.icon) }
            Column(Modifier.weight(1f).clickable { renameOpen = true }) {
                Text(project.name, color = s.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val info = buildString {
                    append(Stu.tone); append(": "); append(StudioKey.label(project.key))
                    if (project.bpm > 0) { append(" · "); append(project.bpm); append(" BPM") }
                }
                Text(info, color = s.text.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
            }
            IconButton(onClick = { session.undo() }, enabled = session.canUndo) {
                JimIcon(Icons.Default.Undo, Stu.undo, tint = if (session.canUndo) s.icon else s.icon.copy(alpha = 0.3f))
            }
            IconButton(onClick = { session.redo() }, enabled = session.canRedo) {
                JimIcon(Icons.Default.Redo, Stu.redo, tint = if (session.canRedo) s.icon else s.icon.copy(alpha = 0.3f))
            }
        }

        // ---------------- transport
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { engine.stop() }) { JimIcon(Icons.Default.Stop, Stu.stopL, tint = s.icon) }
            IconButton(onClick = { if (engine.playing) engine.pause() else engine.play() }) {
                JimIcon(if (engine.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (engine.playing) Stu.pauseL else Stu.play, Modifier.size(32.dp), s.icon)
            }
            TimeText(engine, project.totalFrames)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                val np = max(8f * density, pxPerSec / 1.4f)
                scrollPx = (scrollPx * np / pxPerSec); pxPerSec = np
            }) { JimIcon(Icons.Default.ZoomOut, Stu.zoomOut, tint = s.icon) }
            IconButton(onClick = {
                val np = min(600f * density, pxPerSec * 1.4f)
                scrollPx = (scrollPx * np / pxPerSec); pxPerSec = np
            }) { JimIcon(Icons.Default.ZoomIn, Stu.zoomIn, tint = s.icon) }
        }

        // ---------------- règle (ruler) alignée sur les lanes
        Row(Modifier.fillMaxWidth().height(24.dp)) {
            Spacer(Modifier.width(HEADER_W))
            Ruler(
                pxPerSec = pxPerSec,
                scrollPx = { scrollPx },
                color = s.text,
                modifier = Modifier.weight(1f).fillMaxSize().onSizeChanged { viewportW = it.width.toFloat() },
                onScroll = { scrollBy(it) },
                onSeek = { f -> engine.seek(f) }
            )
        }

        // ---------------- pistes
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (project.tracks.isEmpty()) {
                Text(
                    Stu.emptyHint, color = s.text.copy(alpha = 0.7f), fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                project.tracks.forEach { t ->
                    val col = trackColor(project, t)
                    Row(Modifier.fillMaxWidth().height(TRACK_H)) {
                        TrackHeader(t, col, session, onDelete = { deleteTrackId = t.id })
                        TrackLane(
                            track = t, color = col, selClipId = sel?.takeIf { it.first == t.id }?.second,
                            scrollPx = { scrollPx }, pxPerSec = pxPerSec, peaks = peaks, engine = engine,
                            onScroll = { scrollBy(it) },
                            onSelect = { cid -> sel = if (cid == null) null else t.id to cid },
                            onSeek = { f -> engine.seek(f) },
                            onMove = { cid, ns -> session.edit { StudioOps.moveClip(it, t.id, cid, ns) } },
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }

        // ---------------- message / progression
        if (importing) {
            Text(
                "${Stu.importing} ${(importProgress * 100).toInt()}%",
                color = s.text, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        } else if (msg != null) {
            Text(msg!!, color = s.text, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
        }

        // ---------------- actions
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JimButton(onClick = { if (!importing) picker.launch(arrayOf("audio/*")) }, enabled = !importing) {
                JimIcon(Icons.Default.UploadFile, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(Stu.importInstru, color = s.onButton, fontSize = 13.sp)
            }
            JimOutlinedButton(onClick = {
                session.edit { p ->
                    val n = p.tracks.count { it.type == StudioTrackType.VOCAL } + 1
                    StudioOps.addTrack(p, StudioTrack(StudioIds.newId("t"), "${Stu.voice} $n", StudioTrackType.VOCAL))
                }
            }) {
                JimIcon(Icons.Default.Mic, null, Modifier.size(18.dp), s.icon)
                Spacer(Modifier.width(6.dp))
                Text(Stu.addVocal, color = s.text, fontSize = 13.sp)
            }
            JimOutlinedButton(onClick = {
                val sl = sel
                if (sl == null) { msg = Stu.selectClip } else {
                    val c = session.project.tracks.firstOrNull { it.id == sl.first }?.clips?.firstOrNull { it.id == sl.second }
                    val at = engine.position
                    if (c == null) msg = Stu.selectClip
                    else if (at <= c.start || at >= c.end) msg = Stu.cutHere
                    else session.edit { StudioOps.splitClip(it, sl.first, sl.second, at) }
                }
            }) {
                JimIcon(Icons.Default.ContentCut, null, Modifier.size(18.dp), s.icon)
                Spacer(Modifier.width(6.dp))
                Text(Stu.cut, color = s.text, fontSize = 13.sp)
            }
            JimOutlinedButton(onClick = {
                val sl = sel
                if (sl == null) msg = Stu.selectClip else {
                    var newId: String? = null
                    session.edit { p -> val (np, nid) = StudioOps.duplicateClip(p, sl.first, sl.second); newId = nid; np }
                    newId?.let { sel = sl.first to it }
                }
            }) {
                JimIcon(Icons.Default.ContentCopy, null, Modifier.size(18.dp), s.icon)
                Spacer(Modifier.width(6.dp))
                Text(Stu.duplicate, color = s.text, fontSize = 13.sp)
            }
            JimOutlinedButton(onClick = {
                val sl = sel
                if (sl == null) msg = Stu.selectClip else {
                    session.edit { StudioOps.deleteClip(it, sl.first, sl.second) }
                    sel = null
                }
            }) {
                JimIcon(Icons.Default.Delete, null, Modifier.size(18.dp), s.icon)
                Spacer(Modifier.width(6.dp))
                Text(Stu.delete, color = s.text, fontSize = 13.sp)
            }
        }
    }

    if (renameOpen) {
        var text by remember { mutableStateOf(project.name) }
        JimAlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text(Stu.rename) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(60) }, singleLine = true) },
            confirmButton = {
                JimButton(onClick = {
                    val n = text.trim()
                    if (n.isNotEmpty()) session.edit { it.copy(name = n) }
                    renameOpen = false
                }) { Text(Stu.ok, color = s.onButton) }
            },
            dismissButton = { JimOutlinedButton(onClick = { renameOpen = false }) { Text(Stu.cancel, color = s.text) } }
        )
    }

    deleteTrackId?.let { tid ->
        JimAlertDialog(
            onDismissRequest = { deleteTrackId = null },
            title = { Text(Stu.deleteTrackQ) },
            confirmButton = {
                JimButton(onClick = {
                    session.edit { StudioOps.removeTrack(it, tid) }
                    if (sel?.first == tid) sel = null
                    deleteTrackId = null
                }) { Text(Stu.delete, color = s.onButton) }
            },
            dismissButton = { JimOutlinedButton(onClick = { deleteTrackId = null }) { Text(Stu.cancel, color = s.text) } }
        )
    }
}

private val HEADER_W = 132.dp
private val TRACK_H = 104.dp

@Composable
private fun TimeText(engine: StudioEngine, total: Long) {
    val s = LocalSkin.current
    Text(
        "${fmtTime(engine.position)} / ${fmtTime(total)}",
        color = s.text, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp)
    )
}

// ---------------------------------------------------------------------
//  En-tête de piste: nom, Mute, Solo, Volume, Pan
// ---------------------------------------------------------------------

@Composable
private fun TrackHeader(t: StudioTrack, col: Color, session: StudioSession, onDelete: () -> Unit) {
    val s = LocalSkin.current
    Column(
        Modifier
            .width(HEADER_W)
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .background(s.surface.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .border(1.dp, col.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name, color = s.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box(Modifier.size(22.dp).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                JimIcon(Icons.Default.Close, Stu.delete, Modifier.size(14.dp), s.icon)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToggleChip("M", t.mute, Color(0xFFE57373)) {
                session.edit { p -> StudioOps.mapTrack(p, t.id) { it.copy(mute = !it.mute) } }
            }
            ToggleChip("S", t.solo, Color(0xFFFFD54F)) {
                session.edit { p -> StudioOps.mapTrack(p, t.id) { it.copy(solo = !it.solo) } }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Stu.volShort, color = s.text.copy(alpha = 0.8f), fontSize = 9.sp, modifier = Modifier.width(22.dp))
            MiniSlider(
                value = t.volume, lo = 0f, hi = 1.5f, color = col, centerMark = 1f / 1.5f,
                onStart = { session.checkpoint() },
                onChange = { v -> session.live { p -> StudioOps.mapTrack(p, t.id) { it.copy(volume = v) } } }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Stu.panShort, color = s.text.copy(alpha = 0.8f), fontSize = 9.sp, modifier = Modifier.width(22.dp))
            MiniSlider(
                value = t.pan, lo = -1f, hi = 1f, color = col, centerMark = 0.5f, snapCenter = true,
                onStart = { session.checkpoint() },
                onChange = { v -> session.live { p -> StudioOps.mapTrack(p, t.id) { it.copy(pan = v) } } }
            )
        }
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onColor: Color, onClick: () -> Unit) {
    val s = LocalSkin.current
    Box(
        Modifier
            .size(width = 34.dp, height = 22.dp)
            .background(if (on) onColor else s.surface.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
            .border(1.dp, if (on) onColor else s.border2, RoundedCornerShape(6.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (on) Color.Black else s.text, fontSize = 12.sp)
    }
}

/** Slider compact dessiné à la main (hauteur 22dp), geste = 1 entrée Undo. */
@Composable
private fun MiniSlider(
    value: Float, lo: Float, hi: Float, color: Color,
    centerMark: Float, snapCenter: Boolean = false,
    onStart: () -> Unit, onChange: (Float) -> Unit
) {
    val s = LocalSkin.current
    val onStartU by rememberUpdatedState(onStart)
    val onChangeU by rememberUpdatedState(onChange)
    fun valueFor(x: Float, w: Float): Float {
        val f = (x / max(1f, w)).coerceIn(0f, 1f)
        var v = lo + f * (hi - lo)
        if (snapCenter && kotlin.math.abs(v) < 0.06f) v = 0f
        return v
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    onStartU()
                    onChangeU(valueFor(off.x, size.width.toFloat()))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off -> onStartU(); onChangeU(valueFor(off.x, size.width.toFloat())) }
                ) { change, _ ->
                    change.consume()
                    onChangeU(valueFor(change.position.x, size.width.toFloat()))
                }
            }
    ) {
        val h = size.height
        val w = size.width
        val cy = h / 2f
        drawRoundRect(s.text.copy(alpha = 0.18f), Offset(0f, cy - 2f), Size(w, 4f), CornerRadius(2f, 2f))
        val f = ((value - lo) / (hi - lo)).coerceIn(0f, 1f)
        val cx = centerMark * w
        drawRoundRect(
            color.copy(alpha = 0.85f),
            Offset(kotlin.math.min(cx, f * w), cy - 2f), Size(kotlin.math.abs(f * w - cx), 4f), CornerRadius(2f, 2f)
        )
        drawLine(s.text.copy(alpha = 0.45f), Offset(cx, cy - 6f), Offset(cx, cy + 6f), 1.5f)
        drawCircle(color, 9f, Offset(f * w, cy))
    }
}

// ---------------------------------------------------------------------
//  Règle (secondes)
// ---------------------------------------------------------------------

@Composable
private fun Ruler(
    pxPerSec: Float, scrollPx: () -> Float, color: Color, modifier: Modifier,
    onScroll: (Float) -> Unit, onSeek: (Long) -> Unit
) {
    val ppsU by rememberUpdatedState(pxPerSec)
    val scrU by rememberUpdatedState(scrollPx)
    val paint = remember {
        android.graphics.Paint().apply { isAntiAlias = true; textSize = 24f }
    }
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val f = ((off.x + scrU()) * (STUDIO_SR / ppsU.toDouble())).toLong()
                    onSeek(max(0L, f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dx -> change.consume(); onScroll(-dx) }
            }
    ) {
        val sc = scrollPx()
        paint.color = android.graphics.Color.argb(220, (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt())
        val steps = intArrayOf(1, 2, 5, 10, 15, 30, 60, 120, 300)
        val stepSec = steps.firstOrNull { it * pxPerSec >= 70f } ?: 600
        val firstSec = (sc / pxPerSec).toInt() / stepSec * stepSec
        var t = firstSec
        while (true) {
            val x = t * pxPerSec - sc
            if (x > size.width) break
            if (x >= -50f) {
                drawLine(color.copy(alpha = 0.6f), Offset(x, size.height - 8f), Offset(x, size.height), 2f)
                drawContext.canvas.nativeCanvas.drawText("%d:%02d".format(t / 60, t % 60), x + 4f, size.height - 10f, paint)
            }
            t += stepSec
        }
    }
}

// ---------------------------------------------------------------------
//  Lane d'une piste: clips + waveform + playhead + gestes
// ---------------------------------------------------------------------

@Composable
private fun TrackLane(
    track: StudioTrack, color: Color, selClipId: String?,
    scrollPx: () -> Float, pxPerSec: Float, peaks: Map<String, ByteArray>, engine: StudioEngine,
    onScroll: (Float) -> Unit, onSelect: (String?) -> Unit, onSeek: (Long) -> Unit,
    onMove: (String, Long) -> Unit, modifier: Modifier
) {
    val s = LocalSkin.current
    val trackU by rememberUpdatedState(track)
    val scrU by rememberUpdatedState(scrollPx)
    val ppsU by rememberUpdatedState(pxPerSec)
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragDx by remember { mutableStateOf(0f) }
    val labelPaint = remember { android.graphics.Paint().apply { isAntiAlias = true; textSize = 26f } }

    fun fppNow(): Double = STUDIO_SR / ppsU.toDouble()
    fun hit(x: Float): StudioClip? {
        val f = (x + scrU()) * fppNow()
        return trackU.clips.firstOrNull { f >= it.start && f < it.end }
    }

    Canvas(
        modifier
            .padding(vertical = 3.dp)
            .background(color.copy(alpha = 0.07f), RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val c = hit(off.x)
                    if (c != null) onSelect(c.id) else {
                        onSelect(null)
                        onSeek(max(0L, ((off.x + scrU()) * fppNow()).toLong()))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off ->
                        val c = hit(off.x)
                        dragId = c?.id
                        dragDx = 0f
                        if (c != null) onSelect(c.id)
                    },
                    onDragEnd = {
                        val id = dragId
                        if (id != null) {
                            val c = trackU.clips.firstOrNull { it.id == id }
                            if (c != null && dragDx != 0f) onMove(id, max(0L, (c.start + dragDx * fppNow()).toLong()))
                        }
                        dragId = null; dragDx = 0f
                    },
                    onDragCancel = { dragId = null; dragDx = 0f }
                ) { change, dx ->
                    change.consume()
                    if (dragId != null) dragDx += dx else onScroll(-dx)
                }
            }
    ) {
        val sc = scrollPx()
        val fpp = STUDIO_SR / pxPerSec.toDouble()
        val w = size.width
        val h = size.height
        track.clips.forEach { c ->
            val shift = if (c.id == dragId) dragDx else 0f
            val x0 = (c.start / fpp).toFloat() - sc + shift
            val x1 = (c.end / fpp).toFloat() - sc + shift
            if (x1 < 0f || x0 > w) return@forEach
            drawRoundRect(color.copy(alpha = 0.20f), Offset(x0, 2f), Size(x1 - x0, h - 4f), CornerRadius(8f, 8f))
            val pk = peaks[c.source]
            if (pk != null) {
                val from = max(0f, x0).toInt()
                val to = min(w, x1).toInt()
                for (px in from until to) {
                    val tl = (px + sc - shift) * fpp
                    val srcF = max(c.offset.toDouble(), c.offset + (tl - c.start))
                    val b0 = (srcF / STUDIO_PEAK_BLOCK).toInt()
                    val b1 = max(b0, ((srcF + fpp) / STUDIO_PEAK_BLOCK).toInt())
                    var m = 0
                    var b = b0
                    while (b <= b1 && b < pk.size) {
                        val v = pk[b].toInt() and 0xFF
                        if (v > m) m = v
                        b++
                    }
                    val amp = (m / 255f) * (h * 0.42f)
                    drawLine(color, Offset(px.toFloat(), h / 2f - amp), Offset(px.toFloat(), h / 2f + amp), 1f)
                }
            }
            if (c.label.isNotEmpty() && x1 - x0 > 80f) {
                labelPaint.color = android.graphics.Color.WHITE
                val info = c.label + (if (c.key >= 0) " · " + StudioKey.label(c.key) else "") + (if (c.bpm > 0) " · ${c.bpm}" else "")
                val tx = max(x0, 0f) + 8f
                val room = (min(x1, w) - tx - 6f)
                if (room > 40f) {
                    val n = labelPaint.breakText(info, true, room, null)
                    drawContext.canvas.nativeCanvas.drawText(info, 0, n, tx, 26f, labelPaint)
                }
            }
            val selected = c.id == selClipId
            drawRoundRect(
                if (selected) Color.White else color.copy(alpha = 0.9f),
                Offset(x0, 2f), Size(x1 - x0, h - 4f), CornerRadius(8f, 8f),
                style = Stroke(if (selected) 3f else 1.5f)
            )
        }
        // playhead
        val px = (engine.position / fpp).toFloat() - sc
        if (px >= 0f && px <= w) drawLine(Color(0xFFFF5252), Offset(px, 0f), Offset(px, h), 2f)
    }
}
