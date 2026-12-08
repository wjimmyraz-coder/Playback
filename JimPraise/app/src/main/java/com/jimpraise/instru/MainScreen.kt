package com.jimpraise.instru

import android.content.Context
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class Screen {
    HOME, LIBRARY, PLAYER, FAVORITES, SETTINGS, ABOUT, SETLISTS, NOTIFICATIONS, BIBLE, HYMNS, EQUALIZER;

    /** Titre (miova araka ny langue). */
    val label: String
        get() = when (this) {
            HOME -> T.navHome
            LIBRARY -> T.navLibrary
            PLAYER -> T.navPlayer
            FAVORITES -> T.navFavorites
            SETTINGS -> T.navSettings
            ABOUT -> T.about
            SETLISTS -> T.setlists
            NOTIFICATIONS -> T.notifications
            BIBLE -> T.navBible
            HYMNS -> T.navHymns
            EQUALIZER -> tr("Égaliseur", "Égaliseur", "Equalizer")
        }

    /** Onglet ambany asongadina rehefa eto ny pejy. */
    val navTab: Screen
        get() = when (this) {
            HOME, SETLISTS, FAVORITES -> HOME
            ABOUT, SETTINGS, NOTIFICATIONS, EQUALIZER -> SETTINGS
            else -> this
        }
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
    var screen by remember { mutableStateOf(Screen.HOME) }
    var setlistId by remember { mutableStateOf<String?>(null) }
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
            libCategory = null
            setlistId = null
            screen = s
            scope.launch { drawerState.close() }
        }

        /** Bouton ambany: Lecteur = misokatra ny lecteur complet raha misy playback, raha tsy izany pejy hafatra. */
        fun onTab(tab: Screen) {
            if (tab == Screen.PLAYER && vm.currentTrack != null) showPlayer = true else go(tab)
        }

        fun goBack() {
            when {
                screen == Screen.LIBRARY && libCategory != null -> libCategory = null
                screen == Screen.SETLISTS && setlistId != null -> setlistId = null
                screen == Screen.ABOUT || screen == Screen.EQUALIZER -> screen = Screen.SETTINGS
                else -> screen = Screen.HOME
            }
        }

        // Back: miverina any amin'ny pejy teo aloha, ary any amin'ny Accueil alohan'ny hivoahana amin'ny app
        BackHandler(enabled = screen != Screen.HOME) { goBack() }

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
                                T.drawerCount(vm.tracks.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                        DrawerItem(T.navHome, Icons.Default.Home, screen == Screen.HOME) { go(Screen.HOME) }
                        DrawerItem(T.navLibrary, Icons.Default.LibraryMusic, screen == Screen.LIBRARY) { go(Screen.LIBRARY) }
                        DrawerItem(T.navFavorites, Icons.Default.Favorite, screen == Screen.FAVORITES) { go(Screen.FAVORITES) }
                        DrawerItem(T.setlists, Icons.Default.QueueMusic, screen == Screen.SETLISTS) { go(Screen.SETLISTS) }
                        DrawerItem(T.navBible, Icons.Default.MenuBook, screen == Screen.BIBLE) { go(Screen.BIBLE) }
                        DrawerItem(T.navHymns, Icons.Default.LibraryBooks, screen == Screen.HYMNS) { go(Screen.HYMNS) }
                        DrawerItem(tr("Égaliseur", "Égaliseur", "Equalizer"), Icons.Default.GraphicEq, screen == Screen.EQUALIZER) { go(Screen.EQUALIZER) }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        Text(
                            T.quickSettings,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        QuickSwitch(T.fingerprintShort, vm.biometricEnabled && bioHardware(), bioHardware()) {
                            vm.updateBiometric(it)
                        }
                        QuickSwitch(T.blockShotsShort, vm.blockScreenshots, true) {
                            vm.updateBlockScreenshots(it)
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { vm.updateSkin((vm.skinId + 1) % Skins.names.size) }
                                .padding(horizontal = 28.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(T.theme, Modifier.weight(1f))
                            Text(
                                Skins.nameOf(vm.skinId),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        DrawerItem(T.notifications, Icons.Default.Notifications, screen == Screen.NOTIFICATIONS, vm.unreadCount) { go(Screen.NOTIFICATIONS) }
                        DrawerItem(T.navSettings, Icons.Default.Settings, screen == Screen.SETTINGS) { go(Screen.SETTINGS) }
                        DrawerItem(T.about, Icons.Default.Info, screen == Screen.ABOUT) { go(Screen.ABOUT) }
                        DrawerItem(T.lockNow, Icons.Default.Lock, false) {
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
                                when {
                                    screen == Screen.LIBRARY && libCategory != null -> Cat.label(libCategory!!)
                                    screen == Screen.SETLISTS && setlistId != null ->
                                        vm.setlists.firstOrNull { it.id == setlistId }?.name ?: screen.label
                                    else -> screen.label
                                }
                            )
                        },
                        navigationIcon = {
                            if ((screen == Screen.LIBRARY && libCategory != null) ||
                                screen == Screen.SETLISTS || screen == Screen.ABOUT || screen == Screen.NOTIFICATIONS || screen == Screen.EQUALIZER
                            ) {
                                IconButton(onClick = { goBack() }) {
                                    JimIcon(Icons.Default.ArrowBack, T.back)
                                }
                            } else {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    androidx.compose.material3.BadgedBox(badge = {
                                        if (vm.unreadCount > 0) androidx.compose.material3.Badge()
                                    }) {
                                        JimIcon(Icons.Default.Menu, T.menu)
                                    }
                                }
                            }
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snack) },
                bottomBar = {
                    // Mini-lecteur eo ambony, barre de navigation fixe eo ambany
                    Column {
                        val mini = vm.currentTrack
                        // Baiboly: mini-lecteur miseho foana (na tsy misy hira mandeha) mba afaka henoina
                        val idleMini = mini == null && screen == Screen.BIBLE
                        if (mini != null) MiniPlayer(vm, mini) { showPlayer = true }
                        else if (idleMini) IdleMiniPlayer(vm) { go(Screen.LIBRARY) }
                        JimBottomBar(screen.navTab, attachedToMini = mini != null || idleMini) { onTab(it) }
                    }
                },
                floatingActionButton = {
                    if (screen == Screen.LIBRARY && libCategory != null) {
                        JimExtendedFloatingActionButton(
                            onClick = {
                                vm.importCategory = libCategory ?: Cat.COMPLETS
                                onPick()
                            },
                            icon = { JimIcon(Icons.Default.Add, null) },
                            text = { Text(T.addAudio) }
                        )
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    when (screen) {
                        Screen.HOME -> HomeScreen(
                            vm,
                            onOpenCategory = {
                                libCategory = it
                                screen = Screen.LIBRARY
                            },
                            onOpenFavorites = { screen = Screen.FAVORITES },
                            onOpenBible = { screen = Screen.BIBLE },
                            onOpenHymns = { screen = Screen.HYMNS },
                            onOpenSetlists = {
                                setlistId = null
                                screen = Screen.SETLISTS
                            }
                        )
                        Screen.PLAYER -> PlayerEmptyScreen()
                        Screen.SETLISTS -> SetlistsScreen(vm, setlistId, { setlistId = it }) { showPlayer = true }
                        Screen.LIBRARY -> {
                            val c = libCategory
                            if (c == null) LibraryHome(vm) { libCategory = it }
                            else TrackListScreen(vm, c, false, onOpenConcert = { showConcert = true }) { showPlayer = true }
                        }
                        Screen.FAVORITES -> TrackListScreen(vm, null, true) { showPlayer = true }
                        Screen.SETTINGS -> SettingsScreen(vm, bioHardware, onOpenAbout = { screen = Screen.ABOUT }, onOpenEq = { screen = Screen.EQUALIZER })
                        Screen.ABOUT -> AboutScreen()
                        Screen.NOTIFICATIONS -> NotificationsScreen(vm)
                        Screen.BIBLE -> BibleScreen(vm)
                        Screen.HYMNS -> HymnalScreen(vm)
                        Screen.EQUALIZER -> EqualizerScreen(vm)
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
    badge: Int = 0,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { JimIcon(icon, null) },
        badge = if (badge > 0) ({ androidx.compose.material3.Badge { Text(badge.toString()) } }) else null,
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
                    placeholder = { Text(T.search) },
                    leadingIcon = { JimIcon(Icons.Default.Search, null) },
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { sortMenu = true }) { JimIcon(Icons.Default.SortByAlpha, T.sort) }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf(0 to T.sortAdded, 1 to T.sortAlpha, 2 to T.sortDate)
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
                Text(T.concertMode)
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
                    if (validSelected.isEmpty()) T.selectAll else T.selectedCount(validSelected.size),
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
                    Text(T.copyToConcert)
                }
            }
            HorizontalDivider()
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        inCat.isEmpty() && favoritesOnly -> T.noFavorites
                        inCat.isEmpty() -> T.emptyCategory(Cat.label(category ?: Cat.COMPLETS))
                        favoritesOnly && query.isEmpty() -> T.noFavorites
                        else -> T.noResults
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
            title = { Text(T.rename) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    vm.rename(t, text)
                    toRename = null
                }) { Text(T.ok) }
            },
            dismissButton = { TextButton(onClick = { toRename = null }) { Text(T.cancel) } }
        )
    }

    toDelete?.let { t ->
        JimAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(T.deleteAudioTitle) },
            text = { Text(t.title) },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(t)
                    toDelete = null
                }) { Text(T.delete) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(T.cancel) } }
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
            subtitle = T.subComplets,
            count = vm.tracks.count { it.category == Cat.COMPLETS },
            icon = Icons.Default.LibraryMusic
        ) { onOpen(Cat.COMPLETS) }
        CategoryCard(
            title = Cat.label(Cat.CONCERT),
            subtitle = T.subConcert,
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
                    T.playbacks(count),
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
                    (if (t.id in vm.analyzing && (t.key < 0 || t.bpm <= 0)) " · ${T.analyzing}" else "") +
                    if (showCategory) " · ${Cat.label(t.category)}" else ""
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleFavorite(t) }) {
                    JimIcon(
                        if (t.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        T.favorite,
                        tint = if (t.favorite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { JimIcon(Icons.Default.MoreVert, T.more) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(T.rename) }, onClick = {
                            menu = false
                            onRename()
                        })
                        DropdownMenuItem(text = { Text(T.delete) }, onClick = {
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
        Column {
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
                IconButton(onClick = { vm.prev() }) { JimIcon(Icons.Default.SkipPrevious, T.previous) }
                IconButton(onClick = { vm.togglePlay() }) {
                    JimIcon(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, T.play)
                }
                IconButton(onClick = { vm.next() }) { JimIcon(Icons.Default.SkipNext, T.next) }
            }
        }
    }
}

/** Mini-lecteur rehefa tsy mbola misy hira mandeha: manolotra ny hira farany henoina (na mankany amin'ny Bibliotheka). */
@Composable
fun IdleMiniPlayer(vm: AppViewModel, onOpenLibrary: () -> Unit) {
    val last = vm.tracks.firstOrNull { it.id == vm.lastId }
    val miniShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val act = { if (last != null) vm.resumeLast() else onOpenLibrary() }
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        shape = miniShape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, LocalSkin.current.borderBrush(), miniShape)
            .clickable(onClick = act)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            JimIcon(Icons.Default.MusicNote, null, tint = LocalSkin.current.icon)
            Text(
                last?.title ?: tr("Fidio ny hira henoina", "Choisir un morceau", "Choose a track"),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = act) { JimIcon(Icons.Default.PlayArrow, T.play) }
        }
    }
}

/** Nom du créateur: tsy adika amin'ny langue rehetra. */
private const val CREATOR_NAME = "RAZANADRAIBE Solonirina Jimmy"

@Suppress("DEPRECATION")
private fun appVersion(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "—"
} catch (e: Exception) {
    "—"
}

/** Rubrique « À propos » (tafiditra ao amin'ny Réglages): adika amin'ny langue voafidy, afa-tsy ny anaran'ny mpamorona. */
@Composable
fun AboutScreen() {
    val version = appVersion(LocalContext.current)
    var showPrivacy by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            JimLogo(112.dp)
            Text(
                "Jim Praise Instru",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                "${T.aboutVersion} $version",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                T.aboutDescription,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            JimCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(T.aboutCreator, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(CREATOR_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text(T.aboutAdmin, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(CREATOR_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
            JimCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().clickable { showPrivacy = true }.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(T.aboutPrivacy, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    JimIcon(Icons.Default.ChevronRight, null)
                }
            }
            SupportCard(Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text(
                "Copyright © 2026 $CREATOR_NAME",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Text(
                T.aboutRights,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
    if (showPrivacy) {
        JimAlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(T.aboutPrivacy) },
            text = { Text(T.aboutPrivacyText) },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(T.aboutClose) } }
        )
    }
}
