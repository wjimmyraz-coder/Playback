package com.jimpraise.instru

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.ui.state.ToggleableState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class Screen(val label: String) {
    LIBRARY("Bibliothèque"),
    FAVORITES("Favoris"),
    SETTINGS("Paramètres"),
    ABOUT("À propos")
}

fun fmt(ms: Long): String {
    val s = (ms.coerceAtLeast(0L) / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun AppRoot(
    vm: AppViewModel,
    onPick: () -> Unit,
    canBiometric: () -> Boolean,
    bioHardware: () -> Boolean,
    onBiometric: () -> Unit
) {
    JimSkin(vm) {
        when {
            !vm.hasPin -> PinSetupScreen(onDone = { vm.createPin(it) })
            vm.locked -> LockScreen(vm, canBiometric, onBiometric)
            else -> Box(Modifier.fillMaxSize()) {
                MainScreen(vm, onPick, bioHardware)
                CountdownOverlay(vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: AppViewModel, onPick: () -> Unit, bioHardware: () -> Boolean) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(Screen.LIBRARY) }
    var libCategory by remember { mutableStateOf<Int?>(null) }
    var showPlayer by remember { mutableStateOf(false) }
    var showConcert by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snack.showSnackbar(it)
            vm.message = null
        }
    }

    if (showConcert && vm.currentTrack != null) {
        BackHandler { showConcert = false }
        ConcertScreen(vm, onClose = { showConcert = false })
    } else if (showPlayer && vm.currentTrack != null) {
        BackHandler { showPlayer = false }
        PlayerScreen(vm, onClose = { showPlayer = false })
    } else {
        fun go(s: Screen) {
            if (s == Screen.LIBRARY) libCategory = null
            screen = s
            scope.launch { drawerState.close() }
        }

        if (screen == Screen.LIBRARY && libCategory != null) {
            BackHandler { libCategory = null }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp)) {
                            JimIcon(
                                Icons.Default.MusicNote, null,
                                Modifier.size(40.dp),
                                tint = LocalSkin.current.icon
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Jim Praise Instru",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${vm.tracks.size} audio ao anaty app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                        DrawerItem("Bibliothèque", Icons.Default.LibraryMusic, screen == Screen.LIBRARY) { go(Screen.LIBRARY) }
                        DrawerItem("Favoris", Icons.Default.Favorite, screen == Screen.FAVORITES) { go(Screen.FAVORITES) }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        Text(
                            "Réglages rapides",
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        QuickSwitch("Empreinte digitale", vm.biometricEnabled && bioHardware(), bioHardware()) {
                            vm.updateBiometric(it)
                        }
                        QuickSwitch("Bloquer captures d'écran", vm.blockScreenshots, true) {
                            vm.updateBlockScreenshots(it)
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { vm.updateSkin((vm.skinId + 1) % Skins.names.size) }
                                .padding(horizontal = 28.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Thème", Modifier.weight(1f))
                            Text(
                                Skins.nameOf(vm.skinId),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        DrawerItem("Paramètres", Icons.Default.Settings, screen == Screen.SETTINGS) { go(Screen.SETTINGS) }
                        DrawerItem("À propos", Icons.Default.Info, screen == Screen.ABOUT) { go(Screen.ABOUT) }
                        DrawerItem("Verrouiller maintenant", Icons.Default.Lock, false) {
                            scope.launch { drawerState.close() }
                            vm.lockNow()
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        ) {
            Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            modifier = Modifier.paint(painterResource(R.drawable.bg_jim), sizeToIntrinsics = false, contentScale = ContentScale.Crop, alpha = 0.35f),
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                if (screen == Screen.LIBRARY && libCategory != null) Cat.label(libCategory!!)
                                else screen.label
                            )
                        },
                        navigationIcon = {
                            if (screen == Screen.LIBRARY && libCategory != null) {
                                IconButton(onClick = { libCategory = null }) {
                                    JimIcon(Icons.Default.ArrowBack, "Retour")
                                }
                            } else {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    JimIcon(Icons.Default.Menu, "Menu")
                                }
                            }
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snack) },
                bottomBar = {
                    vm.currentTrack?.let { MiniPlayer(vm, it) { showPlayer = true } }
                },
                floatingActionButton = {
                    if (screen == Screen.LIBRARY && libCategory != null) {
                        JimExtendedFloatingActionButton(
                            onClick = {
                                vm.importCategory = libCategory ?: Cat.COMPLETS
                                onPick()
                            },
                            icon = { JimIcon(Icons.Default.Add, null) },
                            text = { Text("Ajouter MP3 / WAV") }
                        )
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    when (screen) {
                        Screen.LIBRARY -> {
                            val c = libCategory
                            if (c == null) LibraryHome(vm) { libCategory = it }
                            else TrackListScreen(vm, c, false, onOpenConcert = { showConcert = true }) { showPlayer = true }
                        }
                        Screen.FAVORITES -> TrackListScreen(vm, null, true) { showPlayer = true }
                        Screen.SETTINGS -> SettingsScreen(vm, bioHardware)
                        Screen.ABOUT -> AboutScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { JimIcon(icon, null) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    )
}

@Composable
private fun QuickSwitch(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun TrackListScreen(
    vm: AppViewModel,
    category: Int?,
    favoritesOnly: Boolean,
    onOpenConcert: () -> Unit = {},
    onOpenPlayer: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(0) }
    var sortMenu by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val selectable = category == Cat.COMPLETS
    var toRename by remember { mutableStateOf<Track?>(null) }
    var toDelete by remember { mutableStateOf<Track?>(null) }

    val inCat = if (category == null) vm.tracks else vm.tracks.filter { it.category == category }
    val base = if (favoritesOnly) inCat.filter { it.favorite } else inCat
    val sorted = when (sort) {
        1 -> base.sortedBy { it.title.lowercase() }
        2 -> base.sortedByDescending { it.addedAt }
        else -> base
    }
    val list = sorted.filter { it.title.contains(query, ignoreCase = true) }
    // ny voafantina izay mbola misy ihany
    val validSelected = selected.filter { id -> inCat.any { it.id == id } }.toSet()

    Column(Modifier.fillMaxSize()) {
        if (vm.importing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (inCat.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Rechercher") },
                    leadingIcon = { JimIcon(Icons.Default.Search, null) },
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { sortMenu = true }) { JimIcon(Icons.Default.SortByAlpha, "Trier") }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf(0 to "Filaharan'ny fampidirana", 1 to "Abidy (A → Z)", 2 to "Daty (vaovao aloha)")
                            .forEach { (v, label) ->
                                DropdownMenuItem(
                                    text = { Text((if (sort == v) "✓ " else "") + label) },
                                    onClick = {
                                        sort = v
                                        sortMenu = false
                                    }
                                )
                            }
                    }
                }
            }
        }
        if (category == Cat.CONCERT && inCat.isNotEmpty()) {
            JimButton(
                onClick = {
                    vm.prepareConcert(list)
                    onOpenConcert()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                JimIcon(Icons.Default.Mic, null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Mode Concert")
            }
        }
        if (selectable && inCat.isNotEmpty()) {
            val allIds = list.map { it.id }.toSet()
            val state = when {
                validSelected.isEmpty() -> ToggleableState.Off
                allIds.isNotEmpty() && validSelected.containsAll(allIds) -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TriStateCheckbox(
                    state = state,
                    onClick = {
                        selected = if (state == ToggleableState.On) validSelected - allIds
                        else validSelected + allIds
                    }
                )
                Text(
                    if (validSelected.isEmpty()) "Tout sélectionner" else "${validSelected.size} voafantina",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                JimButton(
                    enabled = validSelected.isNotEmpty() && !vm.importing,
                    onClick = {
                        vm.copyToConcert(validSelected)
                        selected = emptySet()
                    }
                ) {
                    JimIcon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Copier vers Playbacks concert")
                }
            }
            HorizontalDivider()
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        inCat.isEmpty() && favoritesOnly -> "Tsy mbola misy favori."
                        inCat.isEmpty() -> "Tsy mbola misy audio ao amin'ny ${Cat.label(category ?: Cat.COMPLETS)}.\nAtsofohy ny « Ajouter MP3 / WAV » hampidirana azy."
                        favoritesOnly && query.isEmpty() -> "Tsy mbola misy favori."
                        else -> "Tsy misy valiny."
                    },
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                itemsIndexed(list, key = { _, t -> t.id }) { index, t ->
                    TrackRow(
                        vm = vm,
                        t = t,
                        showCategory = category == null,
                        selectable = selectable,
                        checked = t.id in validSelected,
                        onCheck = {
                            selected = if (t.id in validSelected) validSelected - t.id else validSelected + t.id
                        },
                        onClick = {
                            if (vm.currentId != t.id) vm.play(list, index)
                            onOpenPlayer()
                        },
                        onRename = { toRename = t },
                        onDelete = { toDelete = t }
                    )
                }
            }
        }
    }

    toRename?.let { t ->
        var text by remember(t.id) { mutableStateOf(t.title) }
        JimAlertDialog(
            onDismissRequest = { toRename = null },
            title = { Text("Hanova anarana") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    vm.rename(t, text)
                    toRename = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { toRename = null }) { Text("Annuler") } }
        )
    }

    toDelete?.let { t ->
        JimAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Hamafa ity audio ity?") },
            text = { Text(t.title) },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(t)
                    toDelete = null
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun LibraryHome(vm: AppViewModel, onOpen: (Int) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CategoryCard(
            title = Cat.label(Cat.COMPLETS),
            subtitle = "Ny playbacks feno rehetra",
            count = vm.tracks.count { it.category == Cat.COMPLETS },
            icon = Icons.Default.LibraryMusic
        ) { onOpen(Cat.COMPLETS) }
        CategoryCard(
            title = Cat.label(Cat.CONCERT),
            subtitle = "Ny playbacks voafantina ho an'ny concert",
            count = vm.tracks.count { it.category == Cat.CONCERT },
            icon = Icons.Default.Mic
        ) { onOpen(Cat.CONCERT) }
    }
}

@Composable
private fun CategoryCard(
    title: String,
    subtitle: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    JimCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            JimIcon(icon, null, Modifier.size(36.dp), tint = LocalSkin.current.icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "$count playback" + if (count > 1) "s" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            JimIcon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
private fun TrackRow(
    vm: AppViewModel,
    t: Track,
    showCategory: Boolean,
    selectable: Boolean,
    checked: Boolean,
    onCheck: () -> Unit,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val current = vm.currentId == t.id
    var menu by remember { mutableStateOf(false) }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        leadingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectable) {
                    Checkbox(checked = checked, onCheckedChange = { onCheck() })
                }
                JimIcon(
                    if (current && vm.isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                    null,
                    tint = if (current) MaterialTheme.colorScheme.primary else LocalContentColor.current
                )
            }
        },
        headlineContent = {
            Text(
                t.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (current) MaterialTheme.colorScheme.primary else Color.Unspecified
            )
        },
        supportingContent = {
            Text(
                "${fmt(t.durationMs)} · ${t.ext.uppercase()}" +
                    (if (t.key >= 0) " · ${Keys.label(t.key)}" else "") +
                    (if (t.bpm > 0) " · ${t.bpm} BPM" else "") +
                    (if (t.id in vm.analyzing && (t.key < 0 || t.bpm <= 0)) " · Analyse en cours…" else "") +
                    if (showCategory) " · ${Cat.label(t.category)}" else ""
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleFavorite(t) }) {
                    JimIcon(
                        if (t.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        "Favori",
                        tint = if (t.favorite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { JimIcon(Icons.Default.MoreVert, "Plus") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Renommer") }, onClick = {
                            menu = false
                            onRename()
                        })
                        DropdownMenuItem(text = { Text("Supprimer") }, onClick = {
                            menu = false
                            onDelete()
                        })
                    }
                }
            }
        }
    )
}

@Composable
fun MiniPlayer(vm: AppViewModel, track: Track, onOpen: () -> Unit) {
    val miniShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        shape = miniShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, LocalSkin.current.borderBrush(), miniShape)
            .clickable(onClick = onOpen)
    ) {
        Column(Modifier.navigationBarsPadding()) {
            val progress = if (vm.durationMs > 0) {
                (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                JimIcon(Icons.Default.MusicNote, null, tint = LocalSkin.current.icon)
                Text(
                    track.title,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { vm.prev() }) { JimIcon(Icons.Default.SkipPrevious, "Précédent") }
                IconButton(onClick = { vm.togglePlay() }) {
                    JimIcon(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture")
                }
                IconButton(onClick = { vm.next() }) { JimIcon(Icons.Default.SkipNext, "Suivant") }
            }
        }
    }
}

@Composable
fun AboutScreen() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Jim Praise Instru", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Version 1.0.0", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Lecteur ho an'ny instrumentaux (MP3 / WAV) voaaro amin'ny PIN sy rantsan-tanana.")
        HorizontalDivider()
        Text("Toolbox ho an'ny mpihira sy mpitendry:", fontWeight = FontWeight.SemiBold)
        Text("• Vitesse 0.5× – 1.5× tsy manova ny feo")
        Text("• Tonalité ±12 demi-tons (hanamora ny feo amin'ny mpihira)")
        Text("• Boucle A–B hiverenana amin'ny ampahany iray")
        Text("• Minuteur de sommeil")
        Text("• Favoris, fikarohana, fanovana anarana")
        Text("• Mitohy mihaino rehefa mihidy ny écran (notification)")
    }
}
