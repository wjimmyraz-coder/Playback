package com.jimpraise.instru

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---- Palette Fihirana: mitovy tanteraka amin'ny Baiboly (Nuit / Clair / Sombre / Sépia) ----
private class HPal(val bg: Color, val fg: Color, val gold: Color) {
    val card: Color get() = lerp(bg, fg, 0.08f)
}

private val H_PAL = listOf(
    HPal(Color(0xFF0B1426), Color(0xFFF5F1E6), Color(0xFFD4AF37)), // Nuit
    HPal(Color(0xFFFFFFFF), Color(0xFF1B1B1B), Color(0xFF9A7B1C)), // Clair
    HPal(Color(0xFF121212), Color(0xFFE6E6E6), Color(0xFFD4AF37)), // Sombre
    HPal(Color(0xFFF4ECD8), Color(0xFF5B4636), Color(0xFF8A6A2F))  // Sépia
)

private fun hPal(theme: Int, fg: Int, bg: Int): HPal {
    val b = H_PAL[theme.coerceIn(0, 3)]
    return HPal(if (bg != 0) Color(bg) else b.bg, if (fg != 0) Color(fg) else b.fg, b.gold)
}

private fun hThemeNames() = listOf(
    tr("Alina", "Nuit", "Night"), tr("Mazava", "Clair", "Light"),
    tr("Maizina", "Sombre", "Dark"), tr("Sépia", "Sépia", "Sepia")
)

private val H_FG_CHOICES = listOf(0xFFFFFFFF, 0xFFF5F1E6, 0xFFD4AF37, 0xFF1B1B1B, 0xFF5B4636, 0xFF9FD3FF).map { it.toInt() }
private val H_BG_CHOICES = listOf(0xFF0B1426, 0xFF000000, 0xFF1E1E1E, 0xFFF4ECD8, 0xFFFFFFFF, 0xFF102A43).map { it.toInt() }

private val HYMN_LANGS = listOf(
    "mg" to "🇲🇬 Fihirana",
    "fr" to "🇫🇷 Cantiques",
    "en" to "🇬🇧 Hymnal",
    "ak" to "Ankizy"
)

@Composable
private fun HCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) { Column(content = content) }
}

/** Rubrique « Fihirana FFPM »: lisitra, fikarohana (laharana / lohateny / teny), tiana, fampidirana rakitra. */
@Composable
fun HymnalScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val db = remember { HymnDb(ctx) }
    val prefs = remember { Prefs(ctx) }
    var q by rememberSaveable { mutableStateOf("") }
    var favOnly by rememberSaveable { mutableStateOf(false) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var rev by remember { mutableStateOf(0) }
    var scale by remember { mutableStateOf(prefs.hymnTextScale) }
    var hLang by rememberSaveable { mutableStateOf(prefs.hymnLang.ifEmpty { "mg" }) }
    val scope = rememberCoroutineScope()
    var bulk by remember { mutableStateOf<Job?>(null) }
    var bulkInfo by remember { mutableStateOf("") }

    var theme by remember { mutableStateOf(prefs.hymnTheme) }
    var fgOv by remember { mutableStateOf(prefs.hymnFg) }
    var bgOv by remember { mutableStateOf(prefs.hymnBg) }
    var showSettings by remember { mutableStateOf(false) }
    val pal = hPal(theme, fgOv, bgOv)
    val headerRes = remember { ctx.resources.getIdentifier("fihirana_3d", "drawable", ctx.packageName) }

    val list by produceState<List<Hymn>>(emptyList(), q, favOnly, rev, hLang) {
        value = withContext(Dispatchers.IO) { db.list(q, favOnly, hLang) }
    }
    DisposableEffect(Unit) { onDispose { HymnAudio.stop() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)!!
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                val n = db.importJson(text)
                vm.message = T.hymnImported(n)
                rev++
            } catch (e: Exception) {
                vm.message = T.hymnImportError
            }
        }
    }

    BackHandler(enabled = openId != null) { openId = null }

    val current = openId?.let { id -> list.firstOrNull { it.id == id } }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = pal.gold, secondary = pal.gold, onSurface = pal.fg, onBackground = pal.fg,
            background = pal.bg, surface = pal.card, onSurfaceVariant = pal.fg.copy(alpha = 0.72f)
        )
    ) { CompositionLocalProvider(LocalContentColor provides pal.fg) {
        Box(Modifier.fillMaxSize().background(pal.bg), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                if (current != null) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        HymnDetail(
                            h = current,
                            scale = scale,
                            onScale = { scale = it.coerceIn(0.8f, 1.8f); prefs.hymnTextScale = scale },
                            onFav = { db.setFav(current.id, !current.fav); rev++ },
                            onMessage = { vm.message = it },
                            onSettings = { showSettings = true },
                            onPrev = { list.getOrNull(list.indexOf(current) - 1)?.let { openId = it.id } },
                            onNext = { list.getOrNull(list.indexOf(current) + 1)?.let { openId = it.id } }
                        )
                    }
                } else {
                    Text(
                        T.navHymns,
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        HYMN_LANGS.forEach { (code, label) ->
                            val sel = code == hLang
                            TextButton(onClick = { hLang = code; prefs.hymnLang = code }) {
                                Text(
                                    label,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sel) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = q,
                                    onValueChange = { q = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text(T.hymnSearchHint) },
                                    leadingIcon = { JimIcon(Icons.Default.Search, null) }
                                )
                                IconButton(onClick = { showSettings = true }) {
                                    JimIcon(Icons.Default.Tune, tr("Fandrafetana", "Affichage", "Display"))
                                }
                            }
                        }
                        if (q.isBlank() && headerRes != 0) {
                            item {
                                Image(
                                    painterResource(headerRes), null,
                                    Modifier.fillMaxWidth().aspectRatio(1.25f).clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Crop,
                                    alignment = BiasAlignment(0f, 0.25f)
                                )
                            }
                        }
                        item {
                            val pending = list.count { it.audio.isNotEmpty() && !HymnAudio.has(ctx, it) }
                            val total = list.count { it.audio.isNotEmpty() }
                            if (total > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (bulk != null) bulkInfo else T.hymnAudioStatus(total - pending, total),
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (bulk != null) {
                                        TextButton(onClick = { bulk?.cancel(); bulk = null; rev++ }) { Text(T.hymnCancel) }
                                    } else if (pending > 0) {
                                        TextButton(onClick = {
                                            val todo = list.filter { it.audio.isNotEmpty() && !HymnAudio.has(ctx, it) }
                                            bulk = scope.launch {
                                                var ok = 0
                                                todo.forEachIndexed { i, h ->
                                                    bulkInfo = T.hymnDownloadingN(i + 1, todo.size)
                                                    if (HymnAudio.download(ctx, h)) ok++
                                                }
                                                vm.message = T.hymnDownloadedN(ok, todo.size)
                                                bulk = null
                                                rev++
                                            }
                                        }) {
                                            JimIcon(Icons.Default.Download, null, Modifier.size(18.dp))
                                            Text("  ${T.hymnDownloadAll}", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { favOnly = false }) {
                                    Text(
                                        T.hymnAll,
                                        fontWeight = if (!favOnly) FontWeight.Bold else FontWeight.Normal,
                                        color = if (!favOnly) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { favOnly = true }) {
                                    Text(
                                        T.hymnFavs,
                                        fontWeight = if (favOnly) FontWeight.Bold else FontWeight.Normal,
                                        color = if (favOnly) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(Modifier.weight(1f))
                                TextButton(onClick = {
                                    vm.skipNextLock = true
                                    picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                                }) {
                                    JimIcon(Icons.Default.FileUpload, null, Modifier.size(18.dp))
                                    Text("  ${T.hymnImport}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        if (list.isEmpty()) {
                            item {
                                Text(
                                    T.hymnEmpty,
                                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(list, key = { it.id }) { h ->
                            HCard(Modifier.fillMaxWidth().clickable { openId = h.id }) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${h.number}",
                                        Modifier.widthIn(min = 44.dp),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(h.title, fontWeight = FontWeight.SemiBold)
                                        if (h.category.isNotEmpty()) {
                                            Text(
                                                h.category,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (HymnAudio.has(ctx, h)) JimIcon(Icons.Default.PlayArrow, T.hymnPlay, Modifier.size(18.dp))
                                    if (h.fav) JimIcon(Icons.Default.Star, T.hymnFavs, Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    } }

    if (showSettings) {
        HymnSettingsDialog(
            theme = theme, fg = fgOv, bg = bgOv, scale = scale,
            onTheme = { theme = it; fgOv = 0; bgOv = 0; prefs.hymnTheme = it; prefs.hymnFg = 0; prefs.hymnBg = 0 },
            onFg = { fgOv = it; prefs.hymnFg = it },
            onBg = { bgOv = it; prefs.hymnBg = it },
            onScale = { scale = it.coerceIn(0.8f, 1.8f); prefs.hymnTextScale = scale },
            onClose = { showSettings = false }
        )
    }
}

@Composable
private fun HymnDetail(
    h: Hymn,
    scale: Float,
    onScale: (Float) -> Unit,
    onFav: () -> Unit,
    onMessage: (String) -> Unit,
    onSettings: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(h.id) { mutableStateOf(false) }
    var have by remember(h.id) { mutableStateOf(HymnAudio.has(ctx, h)) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev, Modifier.size(40.dp)) { JimIcon(Icons.Default.ChevronLeft, null) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${T.hymnWord} ${h.number}", fontWeight = FontWeight.Bold)
                if (h.category.isNotEmpty()) {
                    Text(
                        h.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
            IconButton(onClick = { onScale(scale - 0.1f) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.TextDecrease, T.textSmaller) }
            IconButton(onClick = { onScale(scale + 0.1f) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.TextIncrease, T.textBigger) }
            IconButton(onClick = onSettings, Modifier.size(40.dp)) { JimIcon(Icons.Default.Tune, tr("Fandrafetana", "Affichage", "Display")) }
            IconButton(onClick = onFav, Modifier.size(40.dp)) {
                JimIcon(if (h.fav) Icons.Default.Star else Icons.Default.StarBorder, T.hymnFavs)
            }
            IconButton(onClick = onNext, Modifier.size(40.dp)) { JimIcon(Icons.Default.ChevronRight, null) }
        }
        HorizontalDivider()
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                h.title,
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (h.audio.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (have) {
                        val playing = HymnAudio.playingKey == HymnAudio.key(h)
                        TextButton(onClick = {
                            if (playing) HymnAudio.stop() else if (!HymnAudio.play(ctx, h)) onMessage(T.hymnAudioError)
                        }) {
                            JimIcon(if (playing) Icons.Default.Stop else Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                            Text("  ${if (playing) T.hymnStop else T.hymnPlay}")
                        }
                        TextButton(onClick = { HymnAudio.delete(ctx, h); have = false }) {
                            JimIcon(Icons.Default.Delete, null, Modifier.size(18.dp))
                            Text("  ${T.hymnDeleteAudio}")
                        }
                    } else {
                        TextButton(onClick = {
                            if (!busy) {
                                busy = true
                                scope.launch {
                                    have = HymnAudio.download(ctx, h)
                                    busy = false
                                    if (!have) onMessage(T.hymnDownloadFail)
                                }
                            }
                        }) {
                            JimIcon(Icons.Default.Download, null, Modifier.size(18.dp))
                            Text("  ${if (busy) T.hymnDownloading else T.hymnDownload}")
                        }
                    }
                }
            }
            var vn = 0
            h.parts.forEach { (kind, text) ->
                if (kind == "r") HymnChorus(text, scale)
                else {
                    vn++
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Text(
                            "$vn",
                            Modifier.widthIn(min = 30.dp),
                            fontSize = (18 * scale).sp,
                            lineHeight = (30 * scale).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text,
                            Modifier.weight(1f),
                            fontSize = (18 * scale).sp,
                            lineHeight = (30 * scale).sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HymnChorus(text: String, scale: Float) {
    HCard(Modifier.fillMaxWidth().padding(start = 30.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                T.hymnChorus,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(text, fontSize = (18 * scale).sp, lineHeight = (30 * scale).sp, fontStyle = FontStyle.Italic)
        }
    }
}

@Composable
private fun HSwatches(choices: List<Int>, current: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onPick(0) }) {
            Text("Auto", fontWeight = if (current == 0) FontWeight.Bold else FontWeight.Normal)
        }
        choices.forEach { c ->
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                    .let { if (c == current) it.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else it.border(1.dp, Color.Gray, CircleShape) }
                    .clickable { onPick(c) }
            )
        }
    }
}

@Composable
private fun HymnSettingsDialog(
    theme: Int, fg: Int, bg: Int, scale: Float,
    onTheme: (Int) -> Unit, onFg: (Int) -> Unit, onBg: (Int) -> Unit,
    onScale: (Float) -> Unit, onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("OK") } },
        title = { Text(tr("Fandrafetana famakiana", "Affichage de la lecture", "Reading display")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    hThemeNames().forEachIndexed { i, n ->
                        TextButton(onClick = { onTheme(i) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text(n, maxLines = 1, fontWeight = if (i == theme) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Text(tr("Haben'ny soratra", "Taille du texte", "Text size"), style = MaterialTheme.typography.labelLarge)
                Slider(value = scale, onValueChange = onScale, valueRange = 0.8f..1.8f)
                Text(tr("Loko soratra", "Couleur du texte", "Text color"), style = MaterialTheme.typography.labelLarge)
                HSwatches(H_FG_CHOICES, fg, onFg)
                Text(tr("Loko fond", "Couleur du fond", "Background color"), style = MaterialTheme.typography.labelLarge)
                HSwatches(H_BG_CHOICES, bg, onBg)
            }
        }
    )
}
