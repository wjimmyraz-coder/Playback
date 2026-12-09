package com.jimpraise.instru

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private sealed interface BView
private object VHome : BView
private data class VChapters(val book: Int) : BView
private data class VRead(val book: Int, val chapter: Int, val focus: Int = 0) : BView
private object VMarks : BView

// ---- Palette Baiboly: bleu nuit / blanc / doré (tsotra, tsy misy effet rainbow) ----
private class BPal(val bg: Color, val fg: Color, val gold: Color) {
    val card: Color get() = lerp(bg, fg, 0.08f)
}

private val BASE_PAL = listOf(
    BPal(Color(0xFF0B1426), Color(0xFFF5F1E6), Color(0xFFD4AF37)), // Nuit
    BPal(Color(0xFFFFFFFF), Color(0xFF1B1B1B), Color(0xFF9A7B1C)), // Clair
    BPal(Color(0xFF121212), Color(0xFFE6E6E6), Color(0xFFD4AF37)), // Sombre
    BPal(Color(0xFFF4ECD8), Color(0xFF5B4636), Color(0xFF8A6A2F))  // Sépia
)

private fun buildPal(theme: Int, fg: Int, bg: Int): BPal {
    val b = BASE_PAL[theme.coerceIn(0, 3)]
    return BPal(if (bg != 0) Color(bg) else b.bg, if (fg != 0) Color(fg) else b.fg, b.gold)
}

private fun themeNames() = listOf(
    tr("Alina", "Nuit", "Night"), tr("Mazava", "Clair", "Light"),
    tr("Maizina", "Sombre", "Dark"), tr("Sépia", "Sépia", "Sepia")
)

private val FG_CHOICES = listOf(0xFFFFFFFF, 0xFFF5F1E6, 0xFFD4AF37, 0xFF1B1B1B, 0xFF5B4636, 0xFF9FD3FF).map { it.toInt() }
private val BG_CHOICES = listOf(0xFF0B1426, 0xFF000000, 0xFF1E1E1E, 0xFFF4ECD8, 0xFFFFFFFF, 0xFF102A43).map { it.toInt() }

/** Loko surlignage (5). */
private val HL_COLORS = listOf(Color(0xFFFFD54F), Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFFF48FB1), Color(0xFFFFB74D))

/** Andininy isan'andro (boky, toko, andininy). */
private val VOTD = listOf(
    Triple(43, 3, 16), Triple(19, 23, 1), Triple(19, 46, 1), Triple(20, 3, 5), Triple(23, 41, 10),
    Triple(24, 29, 11), Triple(40, 11, 28), Triple(45, 8, 28), Triple(50, 4, 13), Triple(6, 1, 9),
    Triple(19, 121, 1), Triple(40, 6, 33), Triple(45, 12, 2), Triple(48, 2, 20), Triple(49, 2, 8),
    Triple(46, 13, 4), Triple(58, 11, 1), Triple(59, 1, 5), Triple(60, 5, 7), Triple(62, 4, 8),
    Triple(66, 3, 20), Triple(19, 91, 1), Triple(19, 119, 105), Triple(23, 40, 31), Triple(25, 3, 22),
    Triple(33, 6, 8), Triple(50, 4, 6), Triple(55, 1, 7), Triple(51, 3, 23), Triple(19, 27, 1), Triple(40, 28, 20)
)

/** Code USFM an'ny boky 1..39 (Testamenta Taloha) ho an'ny rohy audio Bible.com. */

@Composable
private fun BCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) { Column(content = content) }
}

private fun markKey(book: Int, chapter: Int, verse: Int) = "$book:$chapter:$verse"

/** Rubrique « Baiboly »: boky -> toko -> andininy, fikarohana, andininy tiana, fiteny 3. */
@Composable
fun BibleScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val allVers = remember { BibleVersions.all(ctx) }
    var verCode by remember {
        mutableStateOf(
            prefs.bibleVersion.takeIf { c -> allVers.any { it.code == c } }
                ?: allVers.firstOrNull { it.lang == (prefs.bibleLang.ifEmpty { I18n.lang.code }) }?.code
                ?: allVers.firstOrNull()?.code.orEmpty()
        )
    }
    val ver = allVers.firstOrNull { it.code == verCode } ?: allVers.firstOrNull()
    if (ver == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(T.bibleLoadError) }
        return
    }
    val lang = Lang.from(ver.lang)
    var view by remember { mutableStateOf<BView>(VHome) }
    var scale by remember { mutableStateOf(prefs.bibleTextScale) }
    var marks by remember { mutableStateOf(prefs.bibleMarks) }
    var hl by remember { mutableStateOf(prefs.bibleHighlights) }
    var theme by remember { mutableStateOf(prefs.bibleTheme) }
    var fgOv by remember { mutableStateOf(prefs.bibleFg) }
    var bgOv by remember { mutableStateOf(prefs.bibleBg) }
    var showSettings by remember { mutableStateOf(false) }
    var proj by remember { mutableStateOf<Triple<String, List<Pair<Int, String>>, Int>?>(null) }
    val pal = buildPal(theme, fgOv, bgOv)

    BackHandler(enabled = view !is VHome) {
        view = when (val v = view) {
            is VRead -> VChapters(v.book)
            else -> VHome
        }
    }

    fun toggleMark(key: String) {
        marks = if (key in marks) marks - key else marks + key
        prefs.bibleMarks = marks
    }

    fun setHl(key: String, idx: Int) {
        hl = if (idx < 0) hl - key else hl + (key to idx)
        prefs.bibleHighlights = hl
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = pal.gold, secondary = pal.gold, onSurface = pal.fg, onBackground = pal.fg,
            background = pal.bg, surface = pal.card, onSurfaceVariant = pal.fg.copy(alpha = 0.72f)
        )
    ) { CompositionLocalProvider(LocalContentColor provides pal.fg) {
    Box(Modifier.fillMaxSize().background(pal.bg), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            // Anaran'ny version ampiasaina (miseho foana eo ambony)
            Text(
                ver.name,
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
                Lang.values().forEach { l ->
                    val sel = l == lang
                    TextButton(onClick = {
                        // Fiteny hafa: raha misy version nalaina teo aloha ho an'io fiteny io dia izay no entina, raha tsy izany ny voalohany.
                        val vs = allVers.filter { it.lang == l.code }
                        val pick = vs.firstOrNull { it.code == prefs.bibleVersionFor(l.code) } ?: vs.firstOrNull()
                        if (pick != null) {
                            verCode = pick.code
                            prefs.bibleVersion = pick.code
                            prefs.bibleLang = l.code
                        }
                    }) {
                        Text(
                            l.display,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            val langVers = allVers.filter { it.lang == ver.lang }
            if (langVers.size > 1) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    langVers.forEach { v ->
                        val sel = v.code == ver.code
                        TextButton(onClick = {
                            // Mifamadika version fa mijanona amin'ny boky / toko / andininy vakina (view tsy miova)
                            verCode = v.code
                            prefs.bibleVersion = v.code
                            prefs.setBibleVersionFor(v.lang, v.code)
                        }) {
                            Text(
                                v.short,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val v = view) {
                    VHome -> BibleHome(
                        lang = lang,
                        ver = ver,
                        prefs = prefs,
                        marksCount = marks.size,
                        onBook = { view = VChapters(it) },
                        onOpen = { b, c, vs -> view = VRead(b, c, vs) },
                        onMarks = { view = VMarks }
                    )
                    is VChapters -> ChaptersView(v.book, lang, ver) { c -> view = VRead(v.book, c) }
                    is VRead -> ReaderView(
                        vm = vm,
                        v = v,
                        lang = lang,
                        ver = ver,
                        scale = scale,
                        marks = marks,
                        onScale = { scale = it; prefs.bibleTextScale = it },
                        onToggleMark = ::toggleMark,
                        onGo = { b, c -> view = VRead(b, c) },
                        onChapters = { view = VChapters(v.book) },
                        hl = hl,
                        onHl = ::setHl,
                        onSettings = { showSettings = true },
                        onProject = { t, r, i -> proj = Triple(t, r, i) }
                    )
                    VMarks -> MarksView(lang, ver, marks, onOpen = { b, c, vs -> view = VRead(b, c, vs) }, onRemove = ::toggleMark)
                }
            }
        }
    }
    } }

    if (showSettings) {
        ReaderSettingsDialog(
            theme = theme, fg = fgOv, bg = bgOv, scale = scale,
            onTheme = { theme = it; fgOv = 0; bgOv = 0; prefs.bibleTheme = it; prefs.bibleFg = 0; prefs.bibleBg = 0 },
            onFg = { fgOv = it; prefs.bibleFg = it },
            onBg = { bgOv = it; prefs.bibleBg = it },
            onScale = { scale = it.coerceIn(0.8f, 1.8f); prefs.bibleTextScale = scale },
            onClose = { showSettings = false }
        )
    }
    proj?.let { (t, r, i) ->
        ProjectionDialog(t, r, i, pal, scale, vm.blockScreenshots) { proj = null }
    }
}

@Composable
private fun BibleHome(
    lang: Lang,
    ver: BibleVersion,
    prefs: Prefs,
    marksCount: Int,
    onBook: (Int) -> Unit,
    onOpen: (Int, Int, Int) -> Unit,
    onMarks: () -> Unit
) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(0) }
    val headerRes = remember { ctx.resources.getIdentifier("bible_3d", "drawable", ctx.packageName) }
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    var q by rememberSaveable { mutableStateOf("") }
    val ref = remember(q) { parseBibleRef(q) }
    val hits by produceState<List<BibleHit>?>(emptyList(), q, ver) {
        if (q.trim().length < 2 || ref != null) {
            value = emptyList()
            return@produceState
        }
        value = null
        delay(300)
        value = withContext(Dispatchers.Default) { BibleRepo.search(ctx, ver.code, q) }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(T.bibleSearchHint) },
                leadingIcon = { JimIcon(Icons.Default.Search, null) }
            )
        }
        val h = hits
        when {
            q.isBlank() -> {
                if (headerRes != 0) item {
                    Image(
                        painterResource(headerRes), null,
                        Modifier.fillMaxWidth().aspectRatio(1.7f).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop
                    )
                }
                item { VerseOfDay(lang, ver, onOpen) }
                item {
                    BCard(
                        Modifier.fillMaxWidth().clickable {
                            onOpen(prefs.bibleBook, prefs.bibleChapter, 0)
                        }
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(T.bibleContinue, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${BibleBooks.get(prefs.bibleBook).nameIn(lang)} ${prefs.bibleChapter}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            JimIcon(Icons.Default.ChevronRight, null)
                        }
                    }
                }
                item {
                    BCard(Modifier.fillMaxWidth().clickable { onMarks() }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            JimIcon(Icons.Default.Star, null, Modifier.size(20.dp))
                            Text(
                                "  ${T.bibleMarks} ($marksCount)",
                                Modifier.weight(1f),
                                fontWeight = FontWeight.SemiBold
                            )
                            JimIcon(Icons.Default.ChevronRight, null)
                        }
                    }
                }
                item {
                    TabRow(
                        selectedTabIndex = tab,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(T.bibleOld, maxLines = 1) })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(T.bibleNew, maxLines = 1) })
                    }
                }
                item { BookList(BibleBooks.all.filter { it.isOld == (tab == 0) }, lang, wide, onBook) }
            }
            ref != null -> item {
                val (b, c, vs) = ref
                BCard(Modifier.fillMaxWidth().clickable { onOpen(b, c, vs) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${T.bibleOpenRef}: ${BibleBooks.get(b).nameIn(lang)} $c" +
                                if (vs > 0) ":$vs" else "",
                            Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold
                        )
                        JimIcon(Icons.Default.ChevronRight, null)
                    }
                }
            }
            h == null -> item { Text(T.bibleSearching, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            h.isEmpty() -> item {
                if (q.trim().length >= 2) Text(T.bibleNoResults, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                item {
                    Text(
                        T.bibleResults(h.size),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(h) { hit ->
                    BCard(Modifier.fillMaxWidth().clickable { onOpen(hit.book, hit.chapter, hit.verse) }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${BibleBooks.get(hit.book).nameIn(lang)} ${hit.chapter}:${hit.verse}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(hit.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = 6.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun BookList(books: List<BibleBook>, lang: Lang, twoCols: Boolean, onBook: (Int) -> Unit) {
    if (twoCols) {
        // Grille 2 colonnes ho an'ny tablette
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            books.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { b ->
                        BCard(Modifier.weight(1f).clickable { onBook(b.num) }) {
                            Text(b.nameIn(lang), Modifier.padding(horizontal = 16.dp, vertical = 14.dp), maxLines = 1)
                        }
                    }
                    if (pair.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                }
            }
        }
        return
    }
    BCard(Modifier.fillMaxWidth()) {
        books.forEachIndexed { i, b ->
            Row(
                Modifier.fillMaxWidth().clickable { onBook(b.num) }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(b.nameIn(lang), Modifier.weight(1f))
                JimIcon(Icons.Default.ChevronRight, null, Modifier.size(18.dp))
            }
            if (i < books.lastIndex) HorizontalDivider()
        }
    }
}

@Composable
private fun ChaptersView(book: Int, lang: Lang, ver: BibleVersion, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    val data by produceState<BibleBookData?>(null, book, ver) {
        value = withContext(Dispatchers.IO) { BibleRepo.book(ctx, ver.code, book) }
    }
    val n = data?.chapters?.size ?: 0
    Column(Modifier.fillMaxSize()) {
        Text(
            BibleBooks.get(book).nameIn(lang),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(64.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items((1..n).toList()) { c ->
                BCard(Modifier.clickable { onPick(c) }) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text("$c", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderView(
    vm: AppViewModel,
    v: VRead,
    lang: Lang,
    ver: BibleVersion,
    scale: Float,
    marks: Set<String>,
    onScale: (Float) -> Unit,
    onToggleMark: (String) -> Unit,
    onGo: (Int, Int) -> Unit,
    onChapters: () -> Unit,
    hl: Map<String, Int>,
    onHl: (String, Int) -> Unit,
    onSettings: () -> Unit,
    onProject: (String, List<Pair<Int, String>>, Int) -> Unit
) {
    val ctx = LocalContext.current
    val state by produceState<Pair<Boolean, BibleBookData?>>(false to null, v.book, ver) {
        value = false to null
        value = true to withContext(Dispatchers.IO) { BibleRepo.book(ctx, ver.code, v.book) }
    }
    val d = state.second
    if (d == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                if (state.first) T.bibleLoadError else T.bibleSearching,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val chapter = v.chapter.coerceIn(1, d.chapters.size)
    val title = d.titles[chapter]
    val rows = remember(d, chapter) {
        d.chapters[chapter - 1].mapIndexedNotNull { i, t -> if (t.isBlank()) null else (i + 1) to t }
    }
    val listState = rememberLazyListState()
    // Tsy miankina amin'ny version: mijanona ny andininy voafantina rehefa mifamadika version
    var selected by remember(v.book, chapter) { mutableStateOf(v.focus) }

    // ---- Henoy ny toko (feon'ny finday / TTS) ----
    val speaker = remember { BibleSpeaker(ctx) }
    var speaking by remember { mutableStateOf(false) }
    var speakingVerse by remember { mutableStateOf(0) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }
    LaunchedEffect(v.book, chapter, ver.code) {
        speaker.stop(); speaking = false; speakingVerse = 0
    }
    LaunchedEffect(speakingVerse) {
        if (speakingVerse > 0) {
            val idx = rows.indexOfFirst { it.first == speakingVerse }
            if (idx >= 0) listState.animateScrollToItem(idx + (if (title != null) 1 else 0))
        }
    }

    LaunchedEffect(v.book, chapter) {
        val p = Prefs(ctx)
        p.bibleBook = v.book
        p.bibleChapter = chapter
    }
    LaunchedEffect(d, chapter, v.focus) {
        val off = if (title != null) 1 else 0
        val want = if (selected > 0) selected else v.focus
        val idx = if (want > 0) rows.indexOfFirst { it.first == want } else -1
        listState.scrollToItem(if (idx >= 0) idx + off else 0)
    }

    fun prev() {
        if (chapter > 1) onGo(v.book, chapter - 1)
        else if (v.book > 1) {
            val pb = v.book - 1
            onGo(pb, BibleRepo.book(ctx, ver.code, pb)?.chapters?.size ?: 1)
        }
    }

    fun next() {
        if (chapter < d.chapters.size) onGo(v.book, chapter + 1)
        else if (v.book < 66) onGo(v.book + 1, 1)
    }

    // ---- Audio marina isaky ny toko (rohy avy amin'ny audio.tsv) ----
    var audioOn by remember { mutableStateOf(false) }
    val isLastChapter = v.book >= 66 && chapter >= d.chapters.size
    val onAudioEnd by rememberUpdatedState<() -> Unit>({
        if (isLastChapter) audioOn = false else next()
    })
    val audioFail = tr(
        "Tsy afaka nandefa ny audio. Jereo ny internet.",
        "Impossible de lire l'audio. Vérifiez la connexion.",
        "Cannot play the audio. Check your connection."
    )
    val goChapter by rememberUpdatedState<(Int, Int) -> Unit>({ bk, ch -> onGo(bk, ch) })
    val audioPlayer = remember {
        BibleAudioPlayer(
            ctx,
            onEnded = { onAudioEnd() },
            onFailed = { audioOn = false; vm.message = audioFail },
            onChapterChanged = { bk, ch -> goChapter(bk, ch) },
            onStopped = { audioOn = false }
        )
    }
    DisposableEffect(Unit) { onDispose { audioPlayer.release() } }
    val chapterAudio = remember(ver.code, v.book, chapter) { BibleAudioIndex.urls(ctx, ver.code, v.book, chapter) }
    LaunchedEffect(audioOn, ver.code, v.book, chapter) {
        if (audioOn) {
            if (chapterAudio.isEmpty()) audioOn = false
            else audioPlayer.play(ver.code, v.book, chapter) { bk, ch ->
                "${BibleBooks.get(bk).nameIn(lang)} ${T.bibleChapter} $ch"
            }
        } else audioPlayer.stop()
    }

    val bookName = BibleBooks.get(v.book).nameIn(lang)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { prev() }, Modifier.size(40.dp)) { JimIcon(Icons.Default.ChevronLeft, null) }
            Column(
                Modifier.weight(1f).clickable { onChapters() }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(bookName, fontWeight = FontWeight.Bold)
                Text(
                    "${T.bibleChapter} $chapter  ·  ${ver.short}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { onScale(scale - 0.1f) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.TextDecrease, T.textSmaller) }
            IconButton(onClick = { onScale(scale + 0.1f) }, Modifier.size(40.dp)) { JimIcon(Icons.Default.TextIncrease, T.textBigger) }
            IconButton(onClick = onSettings, Modifier.size(40.dp)) { JimIcon(Icons.Default.Tune, tr("Fandrafetana", "Affichage", "Display")) }
            IconButton(onClick = {
                val start = rows.indexOfFirst { it.first == selected }.coerceAtLeast(0)
                onProject("$bookName $chapter · ${ver.short}", rows, start)
            }, Modifier.size(40.dp)) { JimIcon(Icons.Default.Fullscreen, tr("Projection", "Projection", "Projection")) }
            IconButton(onClick = { next() }, Modifier.size(40.dp)) { JimIcon(Icons.Default.ChevronRight, null) }
        }
        HorizontalDivider()

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        TextButton(
            onClick = {
                if (speaking) {
                    speaker.stop(); speaking = false; speakingVerse = 0
                } else {
                    if (vm.isPlaying) vm.togglePlay()
                    audioOn = false
                    val start = rows.indexOfFirst { it.first == selected }.coerceAtLeast(0)
                    speaking = true
                    speaker.speak(
                        rows = rows, start = start, lang = ver.lang,
                        onVerse = { speakingVerse = it },
                        onFinished = { speaking = false; speakingVerse = 0 },
                        onFailed = {
                            speaking = false; speakingVerse = 0
                            vm.message = tr(
                                "Tsy misy feo ho an'ity fiteny ity ao amin'ny finday. Apetraho ao amin'ny Réglages > Text-to-speech.",
                                "Aucune voix pour cette langue. Installez-la dans Réglages > Synthèse vocale.",
                                "No voice for this language. Install it in Settings > Text-to-speech."
                            )
                        }
                    )
                }
            }
        ) {
            JimIcon(if (speaking) Icons.Default.Stop else Icons.Default.PlayArrow, null, Modifier.size(18.dp))
            Text(
                "  " + if (speaking) tr("Ajanony", "Arrêter", "Stop")
                else tr("Henoy ny toko", "Écouter le chapitre", "Listen to the chapter")
            )
        }
        if (chapterAudio.isNotEmpty()) {
            TextButton(onClick = {
                if (audioOn) audioOn = false
                else {
                    if (vm.isPlaying) vm.togglePlay()
                    speaker.stop(); speaking = false; speakingVerse = 0
                    audioOn = true
                }
            }) {
                JimIcon(if (audioOn) Icons.Default.Stop else Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                Text("  " + if (audioOn) tr("Ajanony", "Arrêter", "Stop")
                else tr("Audio marina", "Audio réel", "Real audio"))
            }
        }
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (title != null) {
                item {
                    Text(
                        title,
                        Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        textAlign = TextAlign.Center,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = (14 * scale).sp
                    )
                }
            }
            items(rows) { (n, text) ->
                val marked = markKey(v.book, chapter, n) in marks
                val hlIdx = hl[markKey(v.book, chapter, n)]
                val bg = when {
                    n == speakingVerse -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    n == selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    hlIdx != null -> HL_COLORS[hlIdx.coerceIn(0, HL_COLORS.lastIndex)].copy(alpha = 0.38f)
                    marked -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    else -> androidx.compose.ui.graphics.Color.Transparent
                }
                Text(
                    buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontSize = 0.7.em,
                                baselineShift = BaselineShift.Superscript,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        ) { append("$n ") }
                        append(text)
                    },
                    Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .clickable { selected = if (selected == n) 0 else n }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    fontSize = (17 * scale).sp,
                    lineHeight = (26 * scale).sp
                )
            }
        }

        val sel = selected
        if (sel > 0) {
            val verseText = rows.firstOrNull { it.first == sel }?.second.orEmpty()
            val citation = "“$verseText” — $bookName $chapter:$sel"
            val key = markKey(v.book, chapter, sel)
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("verse", citation))
                    vm.message = T.bibleCopied
                }) {
                    JimIcon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                    Text("  ${T.bibleCopy}")
                }
                TextButton(onClick = { onToggleMark(key) }) {
                    JimIcon(
                        if (key in marks) Icons.Default.Star else Icons.Default.StarBorder,
                        null, Modifier.size(18.dp)
                    )
                    Text("  ${T.bibleFav}")
                }
                TextButton(onClick = {
                    vm.skipNextLock = true
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, citation)
                    }
                    ctx.startActivity(Intent.createChooser(send, null))
                }) {
                    JimIcon(Icons.Default.Share, null, Modifier.size(18.dp))
                    Text("  ${T.bibleShare}")
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HL_COLORS.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(c)
                            .clickable { onHl(key, i) }
                    )
                }
                IconButton(onClick = { onHl(key, -1) }, Modifier.size(30.dp)) {
                    JimIcon(Icons.Default.Close, tr("Esory ny loko", "Retirer la couleur", "Clear color"), Modifier.size(20.dp))
                }
            }
        }
    }
}

private data class MarkItem(val key: String, val book: Int, val chapter: Int, val verse: Int, val text: String)

@Composable
private fun MarksView(
    lang: Lang,
    ver: BibleVersion,
    marks: Set<String>,
    onOpen: (Int, Int, Int) -> Unit,
    onRemove: (String) -> Unit
) {
    val ctx = LocalContext.current
    val items by produceState<List<MarkItem>>(emptyList(), marks, ver) {
        value = withContext(Dispatchers.IO) {
            marks.mapNotNull { k ->
                val p = k.split(':').mapNotNull { it.toIntOrNull() }
                if (p.size != 3) return@mapNotNull null
                val t = BibleRepo.book(ctx, ver.code, p[0])?.chapters?.getOrNull(p[1] - 1)?.getOrNull(p[2] - 1)
                MarkItem(k, p[0], p[1], p[2], t.orEmpty())
            }.sortedWith(compareBy({ it.book }, { it.chapter }, { it.verse }))
        }
    }
    if (marks.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(T.bibleNoMarks, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items) { m ->
            BCard(Modifier.fillMaxWidth().clickable { onOpen(m.book, m.chapter, m.verse) }) {
                Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${BibleBooks.get(m.book).nameIn(lang)} ${m.chapter}:${m.verse}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (m.text.isNotEmpty()) Text(m.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { onRemove(m.key) }) { JimIcon(Icons.Default.Star, T.bibleFav) }
                }
            }
        }
    }
}

@Composable
private fun VerseOfDay(lang: Lang, ver: BibleVersion, onOpen: (Int, Int, Int) -> Unit) {
    val ctx = LocalContext.current
    val day = remember { java.time.LocalDate.now().dayOfYear }
    val pick by produceState<Pair<Triple<Int, Int, Int>, String>?>(null, ver) {
        value = withContext(Dispatchers.IO) {
            var r: Pair<Triple<Int, Int, Int>, String>? = null
            for (k in VOTD.indices) {
                val ref = VOTD[(day + k) % VOTD.size]
                val t = BibleRepo.book(ctx, ver.code, ref.first)?.chapters
                    ?.getOrNull(ref.second - 1)?.getOrNull(ref.third - 1).orEmpty()
                if (t.isNotBlank()) { r = ref to t; break }
            }
            r
        }
    }
    val p = pick ?: return
    val (ref, text) = p
    BCard(Modifier.fillMaxWidth().clickable { onOpen(ref.first, ref.second, ref.third) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                tr("Andininy anio", "Verset du jour", "Verse of the day"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(text, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${BibleBooks.get(ref.first).nameIn(lang)} ${ref.second}:${ref.third}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun Swatches(choices: List<Int>, current: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onPick(0) }) {
            Text("Auto", fontWeight = if (current == 0) FontWeight.Bold else FontWeight.Normal)
        }
        choices.forEach { c ->
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                    .background(Color.Transparent)
                    .let { if (c == current) it.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else it.border(1.dp, Color.Gray, CircleShape) }
                    .clickable { onPick(c) }
            )
        }
    }
}

@Composable
private fun ReaderSettingsDialog(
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
                    themeNames().forEachIndexed { i, n ->
                        TextButton(onClick = { onTheme(i) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text(n, maxLines = 1, fontWeight = if (i == theme) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Text(tr("Haben'ny soratra", "Taille du texte", "Text size"), style = MaterialTheme.typography.labelLarge)
                Slider(value = scale, onValueChange = onScale, valueRange = 0.8f..1.8f)
                Text(tr("Loko soratra", "Couleur du texte", "Text color"), style = MaterialTheme.typography.labelLarge)
                Swatches(FG_CHOICES, fg, onFg)
                Text(tr("Loko fond", "Couleur du fond", "Background color"), style = MaterialTheme.typography.labelLarge)
                Swatches(BG_CHOICES, bg, onBg)
            }
        }
    )
}

/** Mode plein écran / projection: andininy iray isaky ny pejy, soratra lehibe, écran tsy maty. */
@Composable
private fun ProjectionDialog(
    title: String,
    rows: List<Pair<Int, String>>,
    start: Int,
    pal: BPal,
    baseScale: Float,
    secure: Boolean,
    onClose: () -> Unit
) {
    if (rows.isEmpty()) { onClose(); return }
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
        var i by remember { mutableStateOf(start.coerceIn(0, rows.lastIndex)) }
        var ps by remember { mutableStateOf(1.4f * baseScale) }
        CompositionLocalProvider(LocalContentColor provides pal.fg) {
            Column(Modifier.fillMaxSize().background(pal.bg).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$title : ${rows[i].first}",
                        Modifier.weight(1f), color = pal.gold, fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onClose) { JimIcon(Icons.Default.Close, null, tint = pal.fg) }
                }
                Box(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        rows[i].second,
                        textAlign = TextAlign.Center,
                        color = pal.fg,
                        fontSize = (26 * ps).sp,
                        lineHeight = (38 * ps).sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { ps = (ps - 0.1f).coerceAtLeast(0.7f) }) { JimIcon(Icons.Default.TextDecrease, null, tint = pal.fg) }
                    IconButton(onClick = { if (i > 0) i-- }, enabled = i > 0, modifier = Modifier.size(64.dp)) {
                        JimIcon(Icons.Default.ChevronLeft, null, Modifier.size(40.dp), tint = pal.gold)
                    }
                    Text("${i + 1}/${rows.size}", color = pal.fg)
                    IconButton(onClick = { if (i < rows.lastIndex) i++ }, enabled = i < rows.lastIndex, modifier = Modifier.size(64.dp)) {
                        JimIcon(Icons.Default.ChevronRight, null, Modifier.size(40.dp), tint = pal.gold)
                    }
                    IconButton(onClick = { ps = (ps + 0.1f).coerceAtMost(3.0f) }) { JimIcon(Icons.Default.TextIncrease, null, tint = pal.fg) }
                }
            }
        }
    }
}
