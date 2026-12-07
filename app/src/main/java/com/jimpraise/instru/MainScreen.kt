package com.jimpraise.instru

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
    when {
        !vm.hasPin -> PinSetupScreen(onDone = { vm.createPin(it) })
        vm.locked -> LockScreen(vm, canBiometric, onBiometric)
        else -> MainScreen(vm, onPick, bioHardware)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: AppViewModel, onPick: () -> Unit, bioHardware: () -> Boolean) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(Screen.LIBRARY) }
    var showPlayer by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snack.showSnackbar(it)
            vm.message = null
        }
    }

    if (showPlayer && vm.currentTrack != null) {
        BackHandler { showPlayer = false }
        PlayerScreen(vm, onClose = { showPlayer = false })
    } else {
        fun go(s: Screen) {
            screen = s
            scope.launch { drawerState.close() }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp)) {
                            Icon(
                                Icons.Default.MusicNote, null,
                                Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.primary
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
                                .clickable { vm.updateTheme((vm.themeMode + 1) % 3) }
                                .padding(horizontal = 28.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Thème", Modifier.weight(1f))
                            Text(
                                listOf("Système", "Clair", "Sombre")[vm.themeMode],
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
                        title = { Text(screen.label) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, "Menu")
                            }
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snack) },
                bottomBar = {
                    vm.currentTrack?.let { MiniPlayer(vm, it) { showPlayer = true } }
                },
                floatingActionButton = {
                    if (screen == Screen.LIBRARY) {
                        ExtendedFloatingActionButton(
                            onClick = onPick,
                            icon = { Icon(Icons.Default.Add, null) },
                            text = { Text("Ajouter MP3 / WAV") }
                        )
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    when (screen) {
                        Screen.LIBRARY -> TrackListScreen(vm, false) { showPlayer = true }
                        Screen.FAVORITES -> TrackListScreen(vm, true) { showPlayer = true }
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
        icon = { Icon(icon, null) },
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
fun TrackListScreen(vm: AppViewModel, favoritesOnly: Boolean, onOpenPlayer: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var toRename by remember { mutableStateOf<Track?>(null) }
    var toDelete by remember { mutableStateOf<Track?>(null) }

    val base = if (favoritesOnly) vm.tracks.filter { it.favorite } else vm.tracks
    val list = base.filter { it.title.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize()) {
        if (vm.importing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (vm.tracks.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Rechercher") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        vm.tracks.isEmpty() -> "Tsy mbola misy audio.\nAtsofohy ny « Ajouter MP3 / WAV » hampidirana azy."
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
        AlertDialog(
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
        AlertDialog(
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
private fun TrackRow(
    vm: AppViewModel,
    t: Track,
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
            Icon(
                if (current && vm.isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                null,
                tint = if (current) MaterialTheme.colorScheme.primary else LocalContentColor.current
            )
        },
        headlineContent = {
            Text(
                t.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (current) MaterialTheme.colorScheme.primary else Color.Unspecified
            )
        },
        supportingContent = { Text("${fmt(t.durationMs)} · ${t.ext.uppercase()}") },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleFavorite(t) }) {
                    Icon(
                        if (t.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        "Favori",
                        tint = if (t.favorite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Plus") }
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
    Surface(
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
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
                Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    track.title,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { vm.prev() }) { Icon(Icons.Default.SkipPrevious, "Précédent") }
                IconButton(onClick = { vm.togglePlay() }) {
                    Icon(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture")
                }
                IconButton(onClick = { vm.next() }) { Icon(Icons.Default.SkipNext, "Suivant") }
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
