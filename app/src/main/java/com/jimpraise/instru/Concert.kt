package com.jimpraise.instru

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Tonalité + BPM (asehoy "tsy voafaritra" raha tsy fantatra; tsy mamorona valiny diso). */
fun infoLine(t: Track, semitones: Int, speed: Float, analyzing: Boolean = false): String {
    val key = if (t.key >= 0) {
        val k = Keys.label(t.key)
        if (semitones != 0) "$k → ${Keys.label(Keys.shifted(t.key, semitones))}" else k
    } else if (analyzing) "Analyse en cours…" else "Tonalité: tsy voafaritra"
    val bpm = if (t.bpm > 0) "${(t.bpm * speed).roundToInt()} BPM" else if (analyzing) "Analyse en cours…" else "BPM: tsy voafaritra"
    return "$key · $bpm"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConcertScreen(vm: AppViewModel, onClose: () -> Unit) {
    val t = vm.currentTrack ?: return
    var locked by remember { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true // tsy maty ny écran
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(enabled = locked) { }

    val remaining = ((vm.durationMs - vm.positionMs).coerceAtLeast(0L) / vm.speed.coerceAtLeast(0.1f)).toLong()
    val progress = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    val autoOn = vm.autoPlayConcert

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, enabled = !locked) { Icon(Icons.Default.Close, "Fermer") }
            Text(
                "MODE CONCERT",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Box(
                Modifier
                    .size(48.dp)
                    .combinedClickable(
                        onClick = { if (!locked) locked = true },
                        onLongClick = { locked = false }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                    if (locked) "Déverrouiller (tazony)" else "Verrouiller",
                    tint = if (locked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (locked) {
            Text(
                "Voasarona ny boutons. Tazony ny 🔒 hanokatra.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Text(
            t.title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            infoLine(t, vm.semitones, vm.speed, t.id in vm.analyzing),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Text(
            "-" + fmt(remaining),
            fontSize = 72.sp,
            fontWeight = FontWeight.Bold
        )
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(10.dp))
        Text(
            "${fmt(vm.positionMs)} / ${fmt(vm.durationMs)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Manaraka: ${vm.nextTitle ?: "—"}",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(onClick = { vm.prev() }, enabled = !locked, modifier = Modifier.size(88.dp)) {
                Icon(Icons.Default.SkipPrevious, "Précédent", Modifier.size(44.dp))
            }
            FilledIconButton(onClick = { vm.togglePlay() }, enabled = !locked, modifier = Modifier.size(120.dp)) {
                Icon(
                    if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    "Lecture",
                    Modifier.size(64.dp)
                )
            }
            FilledTonalIconButton(onClick = { vm.next() }, enabled = !locked, modifier = Modifier.size(88.dp)) {
                Icon(Icons.Default.SkipNext, "Suivant", Modifier.size(44.dp))
            }
        }

        Button(
            onClick = { vm.stop() },
            enabled = !locked,
            modifier = Modifier.fillMaxWidth().height(96.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(Icons.Default.Stop, null, Modifier.size(44.dp))
            Spacer(Modifier.size(12.dp))
            Text("STOP", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lecture automatique")
                Text(
                    if (autoOn) "Mandeha ho azy ny manaraka" else "Miandry ny Play aorian'ny hira tsirairay",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = autoOn,
                enabled = !locked,
                onCheckedChange = { vm.updateAutoPlay(Cat.CONCERT, it) }
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Compte à rebours lehibe alohan'ny hanombohan'ny playback. */
@Composable
fun CountdownOverlay(vm: AppViewModel) {
    if (vm.countdown <= 0) return
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .clickable(onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${vm.countdown}", fontSize = 200.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = { vm.cancelCountdown() }) { Text("Annuler", color = Color.White) }
        }
    }
}
