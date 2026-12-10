package com.jimpraise.instru

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * « ENVOYER VERS MINI STUDIO » — Playback complet / Concert.
 *
 *  - Ny fichier original ao amin'ny Bibliothèque dia vakiana ihany (tsy ovaina, tsy afindra, tsy fafana).
 *  - Ny audio dia alamina ho PCM 44.1k ao amin'ny cache iraisana `ministudio/_cache/` (fichier iray ho an'ny hira + vitesse + transposition iray,
 *    ampiasaina indray raha alefa indray na amin'ny tetikasa hafa -> tsy misy duplication tsy ilaina).
 *    Ny cache tsy ampiasain'ny tetikasa mivoaka dia fafana ho azy rehefa mamafa projet na rehefa vita ny fandefasana.
 *  - Tazomina ny tonalité, BPM, vitesse ary transposition (vitesse = tempo ; transposition = pitch fotsiny, toy ny lecteur).
 *  - Asa ao ambadika amin'ny thread priorité ambany -> tsy mampihena ny UI na ny lecteur.
 */

/** Toetran'ny hira iray raha alefa: avy amin'ny AppViewModel.studioSource(). */
class StudioSource(
    val id: String,
    val title: String,
    val file: File,
    val key: Int,
    val bpm: Int,
    val speed: Float,
    val semis: Int
)

/** Fifandraisana kely amin'ny MiniStudioScreen: tetikasa hosokafana avy hatrany aorian'ny fandefasana. */
object StudioBridge {
    var openId by mutableStateOf<String?>(null)
}

object StudioSend {
    var running by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0f)
        private set
    var status by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
    var doneToken by mutableStateOf(0)
        private set
    var lastProjectId by mutableStateOf<String?>(null)
        private set

    @Volatile private var cancelFlag = false
    fun cancel() { cancelFlag = true }

    private val exec = Executors.newSingleThreadExecutor { r ->
        Thread(r, "MiniStudioSend").apply { priority = Thread.NORM_PRIORITY - 2; isDaemon = true }
    }
    private val scope = CoroutineScope(SupervisorJob() + exec.asCoroutineDispatcher())

    private class Prepared(val rel: String, val frames: Long, val key: Int, val bpm: Int)

    /**
     * @param concert true = clips misesy ao amin'ny piste « Concert » araka ny ordre; false = fandefasana mahazatra (clip iray na maromaro misesy).
     * @param existingId tetikasa efa misy hampiana azy (null = tetikasa vaovao).
     */
    fun send(ctx: Context, sources: List<StudioSource>, projectName: String, concert: Boolean, existingId: String?) {
        if (running || sources.isEmpty()) return
        running = true
        cancelFlag = false
        error = null
        progress = 0f
        status = ""
        val app = ctx.applicationContext
        scope.launch {
            val store = StudioStore(app)
            try {
                val n = sources.size
                val clips = ArrayList<StudioClip>()
                val gap = STUDIO_SR.toLong() * 3 / 2   // 1,5 s eo anelanelan'ny playbacks (azo ovaina)
                var cursor = 0L
                for ((i, s) in sources.withIndex()) {
                    status = "${i + 1}/$n · ${s.title}"
                    val prep = prepare(app, store, s) { p -> progress = ((i + p) / n).coerceIn(0f, 1f) }
                    if (cancelFlag) return@launch
                    if (prep == null) { error = Stu.sendFailed(s.title); return@launch }
                    clips.add(
                        StudioClip(
                            StudioIds.newId("c"), prep.rel, prep.frames, cursor, 0L, prep.frames,
                            s.title, prep.key, prep.bpm
                        )
                    )
                    cursor += prep.frames + gap
                }
                var p = (if (existingId != null) store.load(existingId) else null) ?: store.create(projectName)
                val trackName = when {
                    concert -> Stu.concertTrack
                    sources.size == 1 -> sources.first().title.take(40)
                    else -> projectName.take(40)
                }
                p = StudioOps.addTrack(p, StudioTrack(StudioIds.newId("t"), trackName, StudioTrackType.INSTRU, clips = clips))
                val first = clips.first()
                if (p.key < 0 && first.key >= 0) p = p.copy(key = first.key)
                if (p.bpm <= 0 && first.bpm > 0) p = p.copy(bpm = first.bpm)
                store.save(p)
                lastProjectId = p.id
                progress = 1f
                doneToken++
            } catch (t: Throwable) {
                error = Stu.sendFailed(sources.firstOrNull()?.title ?: "")
            } finally {
                try { store.cleanCache() } catch (_: Throwable) {}
                running = false
            }
        }
    }

    private fun prepare(ctx: Context, store: StudioStore, s: StudioSource, onProgress: (Float) -> Unit): Prepared? {
        val neutral = abs(s.speed - 1f) < 0.005f && s.semis == 0
        val cache = store.cacheDir()
        val name = if (neutral) s.id else "${s.id}_s${(s.speed * 1000).roundToInt()}_p${s.semis}"
        val finalPcm = File(cache, "$name.pcm")
        val finalPk = File(cache, "$name.pk")
        val rel = "../_cache/$name.pcm"
        val part = File(cache, "$name.part")
        val basePart = File(cache, "${s.id}.part")
        try {
            if (!(finalPcm.exists() && finalPcm.length() >= 4 && finalPk.exists())) {
                val basePcm = File(cache, "${s.id}.pcm")
                if (!s.file.exists()) return null
                if (!(basePcm.exists() && basePcm.length() >= 4)) {
                    val target = if (neutral) part else basePart
                    val w = if (neutral) 0.9f else 0.45f
                    val fr = StudioMedia.decodeToFile(ctx, Uri.fromFile(s.file), target) { if (!cancelFlag) onProgress(it * w) }
                    if (cancelFlag) { target.delete(); return null }
                    if (fr <= 0L) { target.delete(); return null }
                    if (!target.renameTo(basePcm)) { target.delete(); return null }
                } else {
                    onProgress(0.1f)
                }
                if (neutral) {
                    // ny cache base no vokatra farany
                    StudioMedia.writePeaks(basePcm, finalPk)
                } else {
                    val fr = StudioDsp.render(basePcm, part, s.speed, s.semis, { cancelFlag }) { onProgress(0.45f + it * 0.5f) }
                    if (cancelFlag || fr <= 0L) { part.delete(); return null }
                    if (!part.renameTo(finalPcm)) { part.delete(); return null }
                    StudioMedia.writePeaks(finalPcm, finalPk)
                }
            }
            if (cancelFlag) return null
            val frames = finalPcm.length() / 4
            var key = if (s.key >= 0) Keys.shifted(s.key, s.semis) else -1
            var bpm = if (s.bpm > 0) (s.bpm * s.speed).roundToInt() else 0
            if (key < 0 || bpm <= 0) {
                // tsy mbola fantatra ao amin'ny Bibliothèque: ny PCM farany dia efa misy ny vitesse/transposition -> mivantana ny valiny
                val an = try { StudioMedia.analyze(finalPcm) } catch (_: Throwable) { StudioMedia.Analysis(-1, 0) }
                if (key < 0) key = an.key
                if (bpm <= 0) bpm = an.bpm
            }
            onProgress(1f)
            return Prepared(rel, frames, key, bpm)
        } catch (t: Throwable) {
            part.delete(); basePart.delete()
            return null
        } finally {
            if (!finalPcm.exists()) finalPk.delete()
        }
    }
}

// =====================================================================
//  UI: dialogues de destination / progression (ampiasaina ao amin'ny TrackListScreen fotsiny)
// =====================================================================

class StudioSendUi {
    class Pending(val sources: List<StudioSource>, val name: String, val concert: Boolean, val selectedOnly: Boolean)

    var pending by mutableStateOf<Pending?>(null)
    var waitingOpen by mutableStateOf(false)

    fun ask(sources: List<StudioSource>, name: String, concert: Boolean, selectedOnly: Boolean = false) {
        if (StudioSend.running || sources.isEmpty()) return
        pending = Pending(sources, name, concert, selectedOnly)
    }
}

@Composable
fun StudioSendHost(ui: StudioSendUi, onOpenStudio: () -> Unit) {
    val ctx = LocalContext.current
    val s = LocalSkin.current

    // Fandefasana vita -> sokafy ny Mini Studio (raha ity écran ity no nanao ny fangatahana)
    val token = StudioSend.doneToken
    LaunchedEffect(token) {
        if (ui.waitingOpen && token > 0) {
            ui.waitingOpen = false
            StudioBridge.openId = StudioSend.lastProjectId
            onOpenStudio()
        }
    }

    ui.pending?.let { pd ->
        var projects by remember { mutableStateOf<List<StudioStore.Summary>>(emptyList()) }
        LaunchedEffect(Unit) { projects = withContext(Dispatchers.IO) { StudioStore(ctx).list().take(4) } }
        fun go(existing: String?) {
            ui.pending = null
            ui.waitingOpen = true
            StudioSend.send(ctx, pd.sources, pd.name, pd.concert, existing)
        }
        JimAlertDialog(
            onDismissRequest = { ui.pending = null },
            title = { Text(if (pd.concert && !pd.selectedOnly) Stu.sendConcertTitle else Stu.sendTitle) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when {
                            pd.concert && !pd.selectedOnly -> Stu.sendConcertInfo(pd.sources.size)
                            pd.sources.size == 1 -> pd.sources.first().title
                            else -> T.selectedCount(pd.sources.size)
                        },
                        fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    JimButton(onClick = { go(null) }, modifier = Modifier.fillMaxWidth()) { Text(Stu.newProject, color = s.onButton) }
                    if (projects.isNotEmpty()) {
                        Text(Stu.addToProject, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        projects.forEach { p ->
                            JimOutlinedButton(onClick = { go(p.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text(p.name, color = s.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { JimOutlinedButton(onClick = { ui.pending = null }) { Text(Stu.cancel, color = s.text) } }
        )
    }

    if (StudioSend.running) {
        var hidden by remember { mutableStateOf(false) }
        if (!hidden) {
            JimAlertDialog(
                onDismissRequest = { hidden = true },
                title = { Text(Stu.sending) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(StudioSend.status, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        LinearProgressIndicator(progress = { StudioSend.progress }, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = { JimButton(onClick = { hidden = true }) { Text(Stu.background, color = s.onButton) } },
                dismissButton = {
                    JimOutlinedButton(onClick = { StudioSend.cancel(); ui.waitingOpen = false }) { Text(Stu.cancel, color = s.text) }
                }
            )
        }
    }

    StudioSend.error?.let { e ->
        JimAlertDialog(
            onDismissRequest = { StudioSend.error = null; ui.waitingOpen = false },
            title = { Text(Stu.title) },
            text = { Text(e) },
            confirmButton = { JimButton(onClick = { StudioSend.error = null; ui.waitingOpen = false }) { Text(Stu.ok, color = s.onButton) } }
        )
    }
}
