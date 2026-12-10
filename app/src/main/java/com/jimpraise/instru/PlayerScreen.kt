package com.jimpraise.instru

import androidx.compose.foundation.background
import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Mic
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import android.os.SystemClock
import kotlin.math.roundToInt
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlayerScreen(vm: AppViewModel, onClose: () -> Unit) {
    val t = vm.currentTrack ?: return
    var drag by remember { mutableStateOf<Float?>(null) }
    var showSleep by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val screenW = LocalConfiguration.current.screenWidthDp
    val tablet = screenW >= 600
    val sideExtra = ((screenW - 640) / 2).coerceAtLeast(0).dp
    val peaks by produceState<ByteArray?>(null, t.id, t.analyzed) {
        value = withContext(Dispatchers.IO) { vm.readPeaks(t) }
    }
    val busy = t.id in vm.analyzing

    Column(
        Modifier
            .fillMaxSize()
            .skinBackground()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp + sideExtra),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { JimIcon(Icons.Default.KeyboardArrowDown, T.close) }
            Text(
                T.nowPlaying,
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleSmall
            )
            IconButton(onClick = { vm.toggleFavorite(t) }) {
                JimIcon(
                    if (t.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    T.favorite,
                    tint = if (t.favorite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        JimLogo(if (tablet) 88.dp else 64.dp)

        Spacer(Modifier.height(12.dp))
        Text(
            t.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
        Text(
            "Jim Praise Instru",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // ---- Tonalité sy BPM: cadres roa lehibe (mihaingo miaraka amin'ny transpose / vitesse) ----
        Spacer(Modifier.height(14.dp))
        val keyShown = if (t.key >= 0) Keys.shifted(t.key, vm.semitones) else -1
        val bpmShown = if (t.bpm > 0) (t.bpm * vm.speed).roundToInt() else 0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard(
                label = T.keyLabel,
                value = Keys.note(keyShown),
                unit = Keys.mode(keyShown),
                busy = busy && t.key < 0,
                note = if (t.key >= 0 && vm.semitones != 0) T.original(Keys.label(t.key)) else null,
                big = tablet,
                modifier = Modifier.weight(1f)
            )
            InfoCard(
                label = "BPM",
                value = if (bpmShown > 0) bpmShown.toString() else "—",
                unit = if (bpmShown > 0) T.bpmUnit else T.notSet,
                busy = busy && t.bpm <= 0,
                note = if (t.bpm > 0 && vm.speed != 1f) T.original("${t.bpm} BPM") else null,
                big = tablet,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = { showInfo = true }) {
                JimIcon(Icons.Default.Edit, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(T.edit)
            }
            TextButton(onClick = { vm.reanalyze(t) }, enabled = !busy) { Text(T.reanalyze) }
            Spacer(Modifier.weight(1f))
            if (t.keyManual || t.bpmManual) {
                Text(
                    T.manuallyEdited,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Waveform (mampiasa ho fitaovana seek koa) ----
        Spacer(Modifier.height(4.dp))
        val dur = vm.durationMs.coerceAtLeast(1L).toFloat()
        Waveform(
            peaks = peaks,
            progress = ((drag ?: vm.positionMs.toFloat()) / dur).coerceIn(0f, 1f),
            loopA = if (vm.loopA >= 0) vm.loopA / dur else -1f,
            loopB = if (vm.loopB >= 0) vm.loopB / dur else -1f,
            busy = busy && peaks == null,
            height = if (tablet) 104.dp else 80.dp,
            onTap = { f -> vm.seekTo((f * dur).toLong()) },
            onScrub = { f -> drag = f * dur },
            onScrubEnd = {
                drag?.let { vm.seekTo(it.toLong()) }
                drag = null
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmt(drag?.toLong() ?: vm.positionMs), style = MaterialTheme.typography.labelMedium)
            Text(fmt(vm.durationMs), style = MaterialTheme.typography.labelMedium)
        }

        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.toggleShuffle() }) {
                JimIcon(
                    Icons.Default.Shuffle, T.shuffle,
                    tint = if (vm.shuffle) primary else LocalContentColor.current
                )
            }
            IconButton(onClick = { vm.prev() }) { JimIcon(Icons.Default.SkipPrevious, T.previous, Modifier.size(34.dp)) }
            JimFilledIconButton(onClick = { vm.togglePlay() }, modifier = Modifier.size(68.dp)) {
                JimIcon(
                    if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    T.play,
                    Modifier.size(38.dp)
                )
            }
            IconButton(onClick = { vm.stop() }) { JimIcon(Icons.Default.Stop, "Stop", Modifier.size(30.dp)) }
            IconButton(onClick = { vm.next() }) { JimIcon(Icons.Default.SkipNext, T.next, Modifier.size(34.dp)) }
            IconButton(onClick = { vm.cycleRepeat() }) {
                JimIcon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    T.repeat,
                    tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) LocalContentColor.current else primary
                )
            }
        }

        PlayerRecControls(vm)

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            JimIcon(Icons.Default.VolumeUp, "Volume")
            Slider(
                value = vm.volume,
                onValueChange = { vm.changeVolume(it) },
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
        JimCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(T.toolsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                // Vitesse
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(T.speed, Modifier.weight(1f))
                    Text("${"%.2f".format(vm.speed)}×", color = primary, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { vm.changeSpeed(1f) }) { Text(T.reset) }
                }
                Slider(
                    value = vm.speed,
                    onValueChange = { vm.changeSpeed(it) },
                    valueRange = 0.5f..1.5f,
                    steps = 19
                )

                // Tonalité
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(T.keyTitle, Modifier.weight(1f))
                    IconButton(onClick = { vm.changeSemitones(vm.semitones - 1) }) { JimIcon(Icons.Default.Remove, T.decrease) }
                    Text(
                        (if (vm.semitones > 0) "+" else "") + vm.semitones,
                        color = primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { vm.changeSemitones(vm.semitones + 1) }) { JimIcon(Icons.Default.Add, T.increase) }
                    TextButton(onClick = { vm.changeSemitones(0) }) { Text(T.reset) }
                }

                // Boucle A-B
                Text(T.loopAB)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JimOutlinedButton(onClick = { vm.markA() }) {
                        Text(if (vm.loopA >= 0) "A  ${fmt(vm.loopA)}" else T.pointA)
                    }
                    JimOutlinedButton(onClick = { vm.markB() }) {
                        Text(if (vm.loopB >= 0) "B  ${fmt(vm.loopB)}" else T.pointB)
                    }
                    if (vm.loopA >= 0) {
                        IconButton(onClick = { vm.clearLoop() }) { JimIcon(Icons.Default.Close, T.clearLoop) }
                    }
                }

                // Tap BPM
                var taps by remember(t.id) { mutableStateOf(listOf<Long>()) }
                val tapBpm = if (taps.size >= 3) {
                    (60000.0 / taps.zipWithNext { a, b -> b - a }.average()).roundToInt()
                } else 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JimOutlinedButton(onClick = {
                        val now = SystemClock.elapsedRealtime()
                        val last = taps.lastOrNull()
                        val base = if (last != null && now - last > 2500) emptyList() else taps
                        taps = (base + now).takeLast(8)
                    }) { Text("Tap BPM") }
                    Text(
                        if (tapBpm > 0) "$tapBpm BPM" else T.tapHint,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (tapBpm in 30..300) {
                        TextButton(onClick = {
                            vm.updateTrackInfo(t, t.key, tapBpm)
                            taps = emptyList()
                        }) { Text(T.apply) }
                    }
                }

                // Lecture automatique / arrêt automatique
                val autoOn = if (t.category == Cat.CONCERT) vm.autoPlayConcert else vm.autoPlayComplets
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(T.autoPlay)
                        Text(
                            if (autoOn) T.autoNextPlays else T.autoWaitsPlay,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoOn, onCheckedChange = { vm.updateAutoPlay(t.category, it) })
                }

                // Minuteur de sommeil
                JimOutlinedButton(onClick = { showSleep = true }) {
                    JimIcon(Icons.Default.Timer, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (vm.sleepRemaining > 0) T.sleepTimerOn(fmt(vm.sleepRemaining * 1000L))
                        else T.sleepTimer
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        JimOutlinedButton(
            onClick = { showEqualizer = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            JimIcon(Icons.Default.GraphicEq, null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(Screen.EQUALIZER.label, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showEqualizer) {
        Dialog(
            onDismissRequest = { showEqualizer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(Modifier.fillMaxSize().skinBackground().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showEqualizer = false }) {
                        JimIcon(Icons.Default.KeyboardArrowDown, T.close)
                    }
                    Text(Screen.EQUALIZER.label, style = MaterialTheme.typography.titleMedium)
                }
                Box(Modifier.weight(1f).fillMaxWidth()) { EqualizerScreen(vm) }
            }
        }
    }

    if (showInfo) {
        TrackInfoDialog(
            t = t,
            onSave = { k, b ->
                vm.updateTrackInfo(t, k, b)
                showInfo = false
            },
            onDismiss = { showInfo = false }
        )
    }

    if (showSleep) {
        JimAlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text(T.sleepTimer) },
            text = {
                Column {
                    listOf(15, 30, 45, 60).forEach { m ->
                        TextButton(onClick = {
                            vm.setSleep(m)
                            showSleep = false
                        }) { Text(T.minutes(m)) }
                    }
                    TextButton(onClick = {
                        vm.setSleep(0)
                        showSleep = false
                    }) { Text(T.turnOff) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showSleep = false }) { Text(T.close) } }
        )
    }
}

@Composable
private fun TrackInfoDialog(t: Track, onSave: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var key by remember(t.id) { mutableStateOf(t.key) }
    var bpm by remember(t.id) { mutableStateOf(if (t.bpm > 0) t.bpm.toString() else "") }
    var menu by remember { mutableStateOf(false) }
    JimAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(T.keyAndBpm) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box {
                    JimOutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(Keys.label(key))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        (listOf(-1) + (0..23)).forEach { k ->
                            DropdownMenuItem(text = { Text(Keys.label(k)) }, onClick = {
                                key = k
                                menu = false
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = bpm,
                    onValueChange = { bpm = it.filter(Char::isDigit).take(3) },
                    label = { Text("BPM (30–300)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(key, bpm.toIntOrNull()?.takeIf { it in 30..300 } ?: 0) }) { Text(T.ok) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(T.cancel) } }
    )
}


@Composable
fun JimLogo(size: Dp) {
    val ctx = LocalContext.current
    // Ampidiro ny logo ao amin'ny res/drawable/logo_jim.png (na .webp/.xml). Raha tsy misy: note musicale kely.
    val resId = remember { ctx.resources.getIdentifier("logo_jim", "drawable", ctx.packageName) }
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)))
            .border(2.dp, LocalSkin.current.borderBrush(), RoundedCornerShape(size * 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        if (resId != 0) {
            Image(painterResource(resId), "Jim Praise Instru", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            JimIcon(Icons.Default.MusicNote, null, Modifier.size(size * 0.55f), tint = Color.White.copy(alpha = 0.92f))
        }
    }
}

@Composable
private fun InfoCard(
    label: String,
    value: String,
    unit: String,
    busy: Boolean,
    note: String?,
    big: Boolean,
    modifier: Modifier = Modifier
) {
    JimCard(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.5.sp
            )
            Box(Modifier.height(if (big) 84.dp else 66.dp), contentAlignment = Alignment.Center) {
                if (busy) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            T.analyzing,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        value,
                        fontSize = if (big) 56.sp else 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
            if (!busy) {
                Text(unit, style = MaterialTheme.typography.bodyMedium)
                if (note != null) {
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun Waveform(
    peaks: ByteArray?,
    progress: Float,
    loopA: Float,
    loopB: Float,
    busy: Boolean,
    height: Dp,
    onTap: (Float) -> Unit,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit
) {
    val played = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val loopColor = MaterialTheme.colorScheme.tertiary
    Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(Unit) {
                    detectTapGestures { o -> onTap((o.x / size.width).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> onScrub((o.x / size.width).coerceIn(0f, 1f)) },
                        onDragEnd = { onScrubEnd() },
                        onDragCancel = { onScrubEnd() },
                        onHorizontalDrag = { change, _ -> onScrub((change.position.x / size.width).coerceIn(0f, 1f)) }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            val barW = 3.dp.toPx()
            val gap = 2.dp.toPx()
            val count = (w / (barW + gap)).toInt().coerceAtLeast(10)
            val step = w / count
            if (loopA >= 0f && loopB > loopA) {
                drawRect(loopColor.copy(alpha = 0.15f), Offset(loopA * w, 0f), Size((loopB - loopA) * w, h))
            }
            for (i in 0 until count) {
                val amp = if (peaks == null || peaks.isEmpty()) {
                    0.06f
                } else {
                    val s = i * peaks.size / count
                    val e = maxOf(s + 1, (i + 1) * peaks.size / count).coerceAtMost(peaks.size)
                    var m = 0
                    for (k in s until e) m = maxOf(m, peaks[k].toInt() and 0xFF)
                    Math.pow((m / 255f).toDouble(), 0.75).toFloat().coerceAtLeast(0.04f)
                }
                val bh = (h * amp).coerceAtLeast(3.dp.toPx())
                val x = i * step + step / 2f
                drawLine(
                    color = if ((i + 0.5f) / count <= progress) played else rest,
                    start = Offset(x, (h - bh) / 2f),
                    end = Offset(x, (h + bh) / 2f),
                    strokeWidth = barW,
                    cap = StrokeCap.Round
                )
            }
            if (loopA >= 0f) drawLine(loopColor, Offset(loopA * w, 0f), Offset(loopA * w, h), 2.dp.toPx())
            if (loopB >= 0f) drawLine(loopColor, Offset(loopB * w, 0f), Offset(loopB * w, h), 2.dp.toPx())
            val px = progress * w
            drawLine(played, Offset(px, 0f), Offset(px, h), 2.dp.toPx())
        }
        if (busy) {
            Text(
                T.analyzing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


private val PlayerRecRed = Color(0xFFE53935)

/**
 * Bouton REC eo ambanin'ny Play/Stop. Mampiasa ny système d'enregistrement efa misy (DictaphoneService + DictaState):
 * tsy mamorona enregistreur vaovao. Ny rakitra dia mipetraka ao amin'ny « Dictaphone » toy ny teo.
 */
@Composable
private fun PlayerRecControls(vm: AppViewModel) {
    val ctx = LocalContext.current
    val status = DictaState.status
    val recording = status != RecStatus.IDLE

    LaunchedEffect(DictaState.message) {
        DictaState.message?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); DictaState.message = null }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) DictaphoneService.start(ctx) else Toast.makeText(ctx, Dicta.micDenied, Toast.LENGTH_LONG).show()
    }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!recording) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(PlayerRecRed)
                    .clickable {
                        if (DictaphoneService.hasMicPermission(ctx)) {
                            DictaphoneService.start(ctx)
                        } else {
                            vm.skipNextLock = true
                            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(Color.White))
                Spacer(Modifier.width(8.dp))
                Text("REC", color = Color.White, fontWeight = FontWeight.Bold)
            }
        } else {
            Text(
                "\u25CF " + Dicta.fmtDur(DictaState.elapsedMs),
                color = PlayerRecRed,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.width(16.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(PlayerRecRed)
                    .clickable { DictaphoneService.send(ctx, DictaphoneService.ACTION_STOP) }
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JimIcon(Icons.Default.Stop, Dicta.stop, Modifier.size(20.dp), tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("STOP REC", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
