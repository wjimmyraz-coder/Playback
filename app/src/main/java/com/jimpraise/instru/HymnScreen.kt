package com.jimpraise.instru

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private sealed interface HView
private object HList : HView
private object HFavs : HView
private data class HRead(val key: String) : HView

/** Mode fampisehoana lehibe: plein écran (hira iray manontolo) na projection (ampahany iray isaky ny pejy). */
private class HPresent(val hymn: Hymn, val paged: Boolean)

// ---- Palette mitovy amin'ny Baiboly: bleu nuit / blanc / doré ----
private class HPal(val bg: Color, val fg: Color, val gold: Color) {
    val card: Color get() = lerp(bg, fg, 0.08f)
}

private val H_BASE_PAL = listOf(
    HPal(Color(0xFF0B1426), Color(0xFFF5F1E6), Color(0xFFD4AF37)), // Nuit
    HPal(Color(0xFFFFFFFF), Color(0xFF1B1B1B), Color(0xFF9A7B1C)), // Clair
    HPal(Color(0xFF121212), Color(0xFFE6E6E6), Color(0xFFD4AF37)), // Sombre
    HPal(Color(0xFFF4ECD8), Color(0xFF5B4636), Color(0xFF8A6A2F))  // Sépia
)

private fun hBuildPal(theme: Int, fg: Int, bg: Int): HPal {
    val b = H_BASE_PAL[theme.coerceIn(0, 3)]
    return HPal(if (bg != 0) Color(bg) else b.bg, if (fg != 0) Color(fg) else b.fg, b.gold)
}

private fun hThemeNames() = listOf(
    tr("Alina", "Nuit", "Night"), tr("Mazava", "Clair", "Light"),
    tr("Maizina", "Sombre", "Dark"), tr("Sépia", "Sépia", "Sepia")
)

private val H_FG_CHOICES = listOf(0xFFFFFFFF, 0xFFF5F1E6, 0xFFD4AF37, 0xFF1B1B1B, 0xFF5B4636, 0xFF9FD3FF).map { it.toInt() }
private val H_BG_CHOICES = listOf(0xFF0B1426, 0xFF000000, 0xFF1E1E1E, 0xFFF4ECD8, 0xFFFFFFFF, 0xFF102A43).map { it.toInt() }

@Composable
private fun HCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) { Column(content = content) }
}

private fun hymnWord() = tr("Hira", "Chant", "Hymn")

/** « FFPM 12 » (+ lohateny raha misy). Soratra fampisehoana ihany: tsy manova ny angona. */
private fun hymnHeading(h: Hymn): String =
    "${h.book.label} ${h.numberText}" + if (h.title.isNotBlank()) " — ${h.title.trim()}" else ""

private fun partLabel(p: HymnPart): String = when {
    p.isRefrain -> tr("Fiverenany", "Refrain", "Chorus")
    p.number > 0 -> "${tr("Andininy", "Couplet", "Verse")} ${p.number}"
    else -> ""
}

/** Rubrique « Fihirana FFPM »: lisitra, fikarohana, favoris, famakiana, plein écran / projection, auto-scroll. */
@Composable
fun HymnScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val loaded by produceState<Map<HymnBook, List<Hymn>>?>(null) {
        value = withContext(Dispatchers.Default) { HymnRepo.load(ctx) }
    }
    var view by remember { mutableStateOf<HView>(HList) }
    var book by remember { mutableStateOf(HymnBook.values().firstOrNull { it.code == prefs.ffpmBook } ?: HymnBook.FFPM) }
    var scale by remember { mutableStateOf(prefs.ffpmTextScale) }
    var speed by remember { mutableStateOf(prefs.ffpmScrollSpeed) }
    var favs by remember { mutableStateOf(prefs.ffpmFavorites) }
    var theme by remember { mutableStateOf(prefs.ffpmTheme) }
    var fgOv by remember { mutableStateOf(prefs.ffpmFg) }
    var bgOv by remember { mutableStateOf(prefs.ffpmBg) }
    var showSettings by remember { mutableStateOf(false) }
    var present by remember { mutableStateOf<HPresent?>(null) }
    val pal = hBuildPal(theme, fgOv, bgOv)

    BackHandler(enabled = view !is HList) { view = HList }

    fun toggleFav(key: String) {
        favs = if (key in favs) favs - key else favs + key
        prefs.ffpmFavorites = favs
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = pal.gold, secondary = pal.gold, onSurface = pal.fg, onBackground = pal.fg,
            background = pal.bg, surface = pal.card, onSurfaceVariant = pal.fg.copy(alpha = 0.72f)
        )
    ) {
        CompositionLocalProvider(LocalContentColor provides pal.fg) {
            Box(Modifier.fillMaxSize().background(pal.bg), contentAlignment = Alignment.TopCenter) {
                val data = loaded
                if (data == null) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(T.bibleSearching, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (data.values.all { it.isEmpty() }) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(tr("Tsy afaka namaky ny fihirana.", "Impossible de lire les chants.", "Cannot read the hymns."))
                    }
                } else {
                    Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                        when (val v = view) {
                            HList -> HymnList(
                                data = data, book = book, prefs = prefs, favCount = favs.size, favs = favs,
                                onBook = { book = it; prefs.ffpmBook = it.code },
                                onOpen = { view = HRead(it.key) },
                                onFavs = { view = HFavs },
                                onToggleFav = ::toggleFav
                            )
                            HFavs -> HymnFavorites(
                                data = data, favs = favs,
                                onOpen = { view = HRead(it.key) },
                                onToggleFav = ::toggleFav
                            )
                            is HRead -> {
                                val h = data.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.key == v.key } }
                                if (h == null) LaunchedEffect(v.key) { view = HList }
                                else HymnReader(
                                    vm = vm, hymn = h, siblings = data[h.book].orEmpty(),
                                    scale = scale, speed = speed, isFav = h.key in favs,
                                    onScale = { scale = it.coerceIn(0.8f, 2.0f); prefs.ffpmTextScale = scale },
                                    onSpeed = { speed = it.coerceIn(10f, 200f); prefs.ffpmScrollSpeed = speed },
                                    onToggleFav = { toggleFav(h.key) },
                                    onGo = { view = HRead(it.key) },
                                    onList = { view = HList },
                                    onSettings = { showSettings = true },
                                    onPresent = { paged -> present = HPresent(h, paged) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        HymnSettingsDialog(
            theme = theme, fg = fgOv, bg = bgOv, scale = scale, speed = speed,
            onTheme = { theme = it; fgOv = 0; bgOv = 0; prefs.ffpmTheme = it; prefs.ffpmFg = 0; prefs.ffpmBg = 0 },
            onFg = { fgOv = it; prefs.ffpmFg = it },
            onBg = { bgOv = it; prefs.ffpmBg = it },
            onScale = { scale = it.coerceIn(0.8f, 2.0f); prefs.ffpmTextScale = scale },
            onSpeed = { speed = it.coerceIn(10f, 200f); prefs.ffpmScrollSpeed = speed },
            onClose = { showSettings = false }
        )
    }
    present?.let { p ->
        HymnPresentDialog(
            p = p, pal = pal, baseScale = scale, speed = speed,
            onSpeed = { speed = it.coerceIn(10f, 200f); prefs.ffpmScrollSpeed = speed },
            secure = vm.blockScreenshots
        ) { present = null }
    }
}

@Composable
private fun HymnRow(h: Hymn, showBook: Boolean, fav: Boolean, onOpen: () -> Unit, onToggleFav: () -> Unit) {
    HCard(Modifier.fillMaxWidth().clickable { onOpen() }) {
        Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                h.numberText,
                Modifier.widthIn(min = 44.dp),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 4.dp)) {
                val head = if (h.title.isNotBlank()) h.title.trim() else "${hymnWord()} ${h.numberText}"
                Text(head, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = if (h.title.isNotBlank()) "" else h.firstLine
                if (showBook || sub.isNotEmpty()) {
                    Text(
                        listOf(if (showBook) h.book.label else "", sub).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFav, Modifier.size(40.dp)) {
                JimIcon(
                    if (fav) Icons.Default.Star else Icons.Default.StarBorder,
                    T.bibleFav, Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HymnList(
    data: Map<HymnBook, List<Hymn>>,
    book: HymnBook,
    prefs: Prefs,
    favCount: Int,
    favs: Set<String>,
    onBook: (HymnBook) -> Unit,
    onOpen: (Hymn) -> Unit,
    onFavs: () -> Unit,
    onToggleFav: (String) -> Unit
) {
    val ctx = LocalContext.current
    var q by rememberSaveable { mutableStateOf("") }
    val hits by produceState<List<Hymn>?>(emptyList(), q, book) {
        if (q.trim().isEmpty()) {
            value = emptyList()
            return@produceState
        }
        value = null
        delay(250)
        value = withContext(Dispatchers.Default) { HymnRepo.search(ctx, book, q) }
    }
    val last = remember { HymnRepo.find(ctx, prefs.ffpmLast) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                T.navHymns,
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        item {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        tr("Laharana, lohateny na tononkira", "Numéro, titre ou paroles", "Number, title or lyrics"),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { JimIcon(Icons.Default.Search, null) }
            )
        }
        val h = hits
        if (q.isBlank()) {
            if (last != null) item {
                HCard(Modifier.fillMaxWidth().clickable { onOpen(last) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(T.bibleContinue, fontWeight = FontWeight.SemiBold)
                            Text(
                                hymnHeading(last),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        JimIcon(Icons.Default.ChevronRight, null)
                    }
                }
            }
            item {
                HCard(Modifier.fillMaxWidth().clickable { onFavs() }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        JimIcon(Icons.Default.Star, null, Modifier.size(20.dp))
                        Text(
                            "  ${tr("Hira tiana", "Chants favoris", "Favorite hymns")} ($favCount)",
                            Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold
                        )
                        JimIcon(Icons.Default.ChevronRight, null)
                    }
                }
            }
            item {
                val books = HymnBook.values().toList()
                TabRow(
                    selectedTabIndex = books.indexOf(book).coerceAtLeast(0),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    books.forEach { b ->
                        Tab(
                            selected = b == book,
                            onClick = { onBook(b) },
                            text = { Text("${b.label} (${data[b].orEmpty().size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
            items(data[book].orEmpty(), key = { it.key }) { hy ->
                HymnRow(hy, false, hy.key in favs, { onOpen(hy) }, { onToggleFav(hy.key) })
            }
        } else when {
            h == null -> item { Text(T.bibleSearching, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            h.isEmpty() -> item { Text(T.bibleNoResults, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> {
                item {
                    Text(
                        T.bibleResults(h.size),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(h, key = { it.key }) { hy ->
                    HymnRow(hy, true, hy.key in favs, { onOpen(hy) }, { onToggleFav(hy.key) })
                }
            }
        }
    }
}

@Composable
private fun HymnFavorites(
    data: Map<HymnBook, List<Hymn>>,
    favs: Set<String>,
    onOpen: (Hymn) -> Unit,
    onToggleFav: (String) -> Unit
) {
    val list = remember(data, favs) {
        HymnBook.values().flatMap { b -> data[b].orEmpty().filter { it.key in favs } }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "${tr("Hira tiana", "Chants favoris", "Favorite hymns")} (${list.size})",
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (list.isEmpty()) item {
            Text(
                tr("Mbola tsy misy hira tiana. Tsindrio ny kintana hampiditra.", "Aucun favori. Touchez l'étoile pour en ajouter.", "No favorites yet. Tap the star to add one."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(list, key = { it.key }) { hy ->
            HymnRow(hy, true, true, { onOpen(hy) }, { onToggleFav(hy.key) })
        }
    }
}

@Composable
private fun HymnReader(
    vm: AppViewModel,
    hymn: Hymn,
    siblings: List<Hymn>,
    scale: Float,
    speed: Float,
    isFav: Boolean,
    onScale: (Float) -> Unit,
    onSpeed: (Float) -> Unit,
    onToggleFav: () -> Unit,
    onGo: (Hymn) -> Unit,
    onList: () -> Unit,
    onSettings: () -> Unit,
    onPresent: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scroll = remember(hymn.key) { ScrollState(0) }
    var auto by remember(hymn.key) { mutableStateOf(false) }
    val spd by rememberUpdatedState(speed)
    val idx = siblings.indexOfFirst { it.key == hymn.key }
    val prev = if (idx > 0) siblings[idx - 1] else null
    val next = if (idx >= 0 && idx < siblings.lastIndex) siblings[idx + 1] else null
    val heading = hymnHeading(hymn)

    LaunchedEffect(hymn.key) { Prefs(ctx).ffpmLast = hymn.key }

    // Défilement automatique: hafainganana azo ovaina (pixels/segondra), mijanona rehefa tonga any amin'ny farany.
    LaunchedEffect(auto, hymn.key) {
        if (!auto) return@LaunchedEffect
        delay(800)
        var last = withFrameNanos { it }
        var acc = 0f
        while (true) {
            val now = withFrameNanos { it }
            acc += (now - last) / 1_000_000_000f * spd
            last = now
            val px = acc.toInt()
            if (px >= 1) {
                acc -= px
                scroll.scrollBy(px.toFloat())
            }
            if (scroll.maxValue == 0 || scroll.value >= scroll.maxValue) break
        }
        auto = false
    }
    DisposableEffect(auto) {
        view.keepScreenOn = auto
        onDispose { view.keepScreenOn = false }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { prev?.let(onGo) }, enabled = prev != null, modifier = Modifier.size(40.dp)) {
                JimIcon(Icons.Default.ChevronLeft, null)
            }
            Column(
                Modifier.weight(1f).clickable { onList() }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("${hymn.book.label} ${hymn.numberText}", fontWeight = FontWeight.Bold)
                Text(
                    if (hymn.title.isNotBlank()) hymn.title.trim() else "${hymnWord()} ${hymn.numberText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { onScale(scale - 0.1f) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.TextDecrease, T.textSmaller) }
            IconButton(onClick = { onScale(scale + 0.1f) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.TextIncrease, T.textBigger) }
            IconButton(onClick = onSettings, Modifier.size(40.dp)) { JimIcon(Icons.Default.Tune, tr("Fandrafetana", "Affichage", "Display")) }
            IconButton(onClick = { onPresent(false) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.Fullscreen, tr("Plein écran", "Plein écran", "Full screen")) }
            IconButton(onClick = { onPresent(true) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.Slideshow, tr("Projection", "Projection", "Projection")) }
            IconButton(onClick = { next?.let(onGo) }, enabled = next != null, modifier = Modifier.size(40.dp)) {
                JimIcon(Icons.Default.ChevronRight, null)
            }
        }
        HorizontalDivider()

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (hymn.title.isNotBlank()) {
                Text(
                    hymn.title.trim(),
                    Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = (18 * scale).sp
                )
            }
            if (hymn.parts.isEmpty()) {
                Text(
                    tr("Tsy misy tononkira ao amin'ity hira ity.", "Aucune parole pour ce chant.", "No lyrics for this hymn."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            hymn.parts.forEach { p ->
                if (p.isRefrain) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)).padding(8.dp)) {
                        Text(
                            partLabel(p),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = (13 * scale).sp
                        )
                        Text(p.text, fontStyle = FontStyle.Italic, fontSize = (17 * scale).sp, lineHeight = (26 * scale).sp)
                    }
                } else {
                    Text(
                        buildAnnotatedString {
                            if (p.number > 0) {
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) {
                                    append("${p.number}. ")
                                }
                            }
                            append(p.text)
                        },
                        Modifier.fillMaxWidth(),
                        fontSize = (17 * scale).sp,
                        lineHeight = (26 * scale).sp
                    )
                }
            }
        }

        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val small = PaddingValues(horizontal = 8.dp)
            TextButton(onClick = onToggleFav, contentPadding = small) {
                JimIcon(if (isFav) Icons.Default.Star else Icons.Default.StarBorder, null, Modifier.size(18.dp))
                Text(" ${T.bibleFav}", maxLines = 1)
            }
            TextButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("hymn", hymn.fullText(heading)))
                vm.message = T.bibleCopied
            }, contentPadding = small) {
                JimIcon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                Text(" ${T.bibleCopy}", maxLines = 1)
            }
            TextButton(onClick = {
                vm.skipNextLock = true
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, hymn.fullText(heading))
                }
                ctx.startActivity(Intent.createChooser(send, null))
            }, contentPadding = small) {
                JimIcon(Icons.Default.Share, null, Modifier.size(18.dp))
                Text(" ${T.bibleShare}", maxLines = 1)
            }
            TextButton(onClick = { auto = !auto }, contentPadding = small) {
                JimIcon(if (auto) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                Text(" Auto", maxLines = 1)
            }
        }
        if (auto) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("Hafainganana", "Vitesse", "Speed"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = speed, onValueChange = onSpeed, valueRange = 10f..200f,
                    modifier = Modifier.weight(1f).padding(start = 10.dp)
                )
            }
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
    theme: Int, fg: Int, bg: Int, scale: Float, speed: Float,
    onTheme: (Int) -> Unit, onFg: (Int) -> Unit, onBg: (Int) -> Unit,
    onScale: (Float) -> Unit, onSpeed: (Float) -> Unit, onClose: () -> Unit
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
                Slider(value = scale, onValueChange = onScale, valueRange = 0.8f..2.0f)
                Text(tr("Loko soratra", "Couleur du texte", "Text color"), style = MaterialTheme.typography.labelLarge)
                HSwatches(H_FG_CHOICES, fg, onFg)
                Text(tr("Loko fond", "Couleur du fond", "Background color"), style = MaterialTheme.typography.labelLarge)
                HSwatches(H_BG_CHOICES, bg, onBg)
                Text(
                    tr("Hafainganan'ny défilement automatique", "Vitesse du défilement automatique", "Auto-scroll speed"),
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(value = speed, onValueChange = onSpeed, valueRange = 10f..200f)
            }
        }
    )
}

/**
 * Plein écran (hira iray manontolo, scroll) na projection (ampahany iray isaky ny pejy, soratra lehibe).
 * Écran tsy maty, barre système miafina, défilement automatique (mandroso ho an'ny ampahany manaraka amin'ny projection).
 */
@Composable
private fun HymnPresentDialog(
    p: HPresent,
    pal: HPal,
    baseScale: Float,
    speed: Float,
    onSpeed: (Float) -> Unit,
    secure: Boolean,
    onClose: () -> Unit
) {
    val hymn = p.hymn
    val pages: List<Pair<String, String>> = remember(hymn.key, p.paged) {
        if (p.paged) hymn.parts.filter { it.text.isNotBlank() }.map { partLabel(it) to it.text }
        else listOf(
            "" to hymn.parts.joinToString("\n\n") { pt ->
                val l = partLabel(pt)
                if (l.isNotEmpty()) l + "\n" + pt.text else pt.text
            }
        ).filter { it.second.isNotBlank() }
    }
    if (pages.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)
    ) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            val w = (view.parent as? DialogWindowProvider)?.window
            w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (secure) w?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (w != null) {
                val c = WindowCompat.getInsetsController(w, view)
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }
        var i by remember { mutableStateOf(0) }
        var ps by remember { mutableStateOf((if (p.paged) 1.4f else 1.0f) * baseScale) }
        var auto by remember { mutableStateOf(false) }
        val spd by rememberUpdatedState(speed)
        val ss = remember(i) { ScrollState(0) }

        LaunchedEffect(auto, i) {
            if (!auto) return@LaunchedEffect
            val dwell = (160000f / spd).toLong().coerceIn(1500L, 12000L)
            delay(1000)
            var last = withFrameNanos { it }
            var acc = 0f
            while (ss.value < ss.maxValue) {
                val now = withFrameNanos { it }
                acc += (now - last) / 1_000_000_000f * spd
                last = now
                val px = acc.toInt()
                if (px >= 1) {
                    acc -= px
                    ss.scrollBy(px.toFloat())
                }
            }
            if (i < pages.lastIndex) {
                delay(dwell)
                i++
            } else auto = false
        }

        CompositionLocalProvider(LocalContentColor provides pal.fg) {
            Column(Modifier.fillMaxSize().background(pal.bg).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${hymn.book.label} ${hymn.numberText}" + if (hymn.title.isNotBlank()) " · ${hymn.title.trim()}" else "",
                            color = pal.gold, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        if (pages[i].first.isNotEmpty()) {
                            Text(pages[i].first, color = pal.fg.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = onClose) { JimIcon(Icons.Default.Close, null, tint = pal.fg) }
                }
                Box(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(ss),
                    contentAlignment = if (p.paged) Alignment.Center else Alignment.TopStart
                ) {
                    Text(
                        pages[i].second,
                        textAlign = if (p.paged) TextAlign.Center else TextAlign.Start,
                        color = pal.fg,
                        fontSize = (if (p.paged) 26 * ps else 20 * ps).sp,
                        lineHeight = (if (p.paged) 38 * ps else 30 * ps).sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                }
                if (auto) {
                    Slider(
                        value = speed, onValueChange = onSpeed, valueRange = 10f..200f,
                        colors = SliderDefaults.colors(thumbColor = pal.gold, activeTrackColor = pal.gold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { ps = (ps - 0.1f).coerceAtLeast(0.7f) }) { JimIcon(Icons.Default.TextDecrease, null, tint = pal.fg) }
                    if (pages.size > 1) {
                        IconButton(onClick = { if (i > 0) i-- }, enabled = i > 0, modifier = Modifier.size(56.dp)) {
                            JimIcon(Icons.Default.ChevronLeft, null, Modifier.size(36.dp), tint = pal.gold)
                        }
                        Text("${i + 1}/${pages.size}", color = pal.fg)
                        IconButton(onClick = { if (i < pages.lastIndex) i++ }, enabled = i < pages.lastIndex, modifier = Modifier.size(56.dp)) {
                            JimIcon(Icons.Default.ChevronRight, null, Modifier.size(36.dp), tint = pal.gold)
                        }
                    }
                    IconButton(onClick = { auto = !auto }) {
                        JimIcon(if (auto) Icons.Default.Pause else Icons.Default.PlayArrow, "Auto", tint = pal.gold)
                    }
                    IconButton(onClick = { ps = (ps + 0.1f).coerceAtMost(3.0f) }) { JimIcon(Icons.Default.TextIncrease, null, tint = pal.fg) }
                }
            }
        }
    }
}
