package com.jimpraise.instru

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
//  ACCUEIL
// =====================================================================

private class HomeTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/** Page Accueil: logo, hafatra fiarahabana, playback farany, tuiles, dernières écoutes. */
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpenCategory: (Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSetlists: () -> Unit,
    onOpenBible: () -> Unit = {},
    onOpenHymns: () -> Unit = {},
    onOpenDictaphone: () -> Unit = {}
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val last = vm.tracks.firstOrNull { it.id == vm.lastId }
    val recent = vm.recentIds.mapNotNull { id -> vm.tracks.firstOrNull { it.id == id } }.take(5)

    val hctx = LocalContext.current
    val hymnTotal by produceState(0) { value = withContext(Dispatchers.Default) { HymnRepo.count(hctx) } }

    val tiles = listOf(
        HomeTile(
            T.catComplets,
            T.playbacks(vm.tracks.count { it.category == Cat.COMPLETS }),
            Icons.Default.LibraryMusic
        ) { onOpenCategory(Cat.COMPLETS) },
        HomeTile(
            T.catConcert,
            T.playbacks(vm.tracks.count { it.category == Cat.CONCERT }),
            Icons.Default.Mic
        ) { onOpenCategory(Cat.CONCERT) },
        HomeTile(T.navBible, T.tileBibleSub, Icons.Default.MenuBook, onOpenBible),
        HomeTile(
            T.navHymns,
            T.tileHymnsSub(hymnTotal),
            Icons.Default.LibraryBooks,
            onOpenHymns
        ),
        HomeTile(Dicta.title, Dicta.tileSub, Icons.Default.Mic, onOpenDictaphone),
        HomeTile(
            T.navFavorites,
            T.playbacks(vm.tracks.count { it.favorite }),
            Icons.Default.Favorite,
            onOpenFavorites
        ),
        HomeTile(
            T.setlists,
            T.setlistCount(vm.setlists.size),
            Icons.Default.QueueMusic,
            onOpenSetlists
        )
    )

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- Logo + hafatra fiarahabana (araka ny langue) ----
            JimCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    JimLogo(if (wide) 104.dp else 84.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Jim Praise Instru",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        T.welcomeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        T.welcomeSub,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // ---- Hanohy ny playback farany ----
            if (last != null) {
                val playingThis = vm.currentId == last.id && vm.isPlaying
                val shownPos = if (vm.currentId == last.id) vm.positionMs else vm.lastPosMs
                JimCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            T.continueTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            JimIcon(Icons.Default.MusicNote, null, Modifier.size(28.dp), tint = LocalSkin.current.icon)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    last.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${fmt(shownPos)} / ${fmt(last.durationMs)} · ${Cat.label(last.category)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            JimButton(onClick = { vm.resumeLast() }, enabled = !playingThis) {
                                JimIcon(
                                    if (playingThis) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                                    null,
                                    Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(if (playingThis) T.nowPlayingShort else T.resume)
                            }
                        }
                    }
                }
            }

            // ---- Tuiles: Playbacks complets / concert / Favoris / Setlists ----
            tiles.chunked(if (wide) 4 else 2).forEach { rowTiles ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowTiles.forEach { tile -> HomeTileCard(tile, Modifier.weight(1f).fillMaxHeight()) }
                }
            }

            // ---- Dernières écoutes ----
            Row(
                Modifier.padding(start = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JimIcon(Icons.Default.History, null, Modifier.size(20.dp))
                Text(
                    T.recentTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (recent.isEmpty()) {
                Text(
                    T.recentEmpty,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                JimCard(Modifier.fillMaxWidth()) {
                    recent.forEach { t -> RecentRow(vm, t) }
                }
            }

            // Espace ambany mba tsy hasarotsaka ny bokotra WhatsApp ny votoatiny farany
            Spacer(Modifier.height(72.dp))
        }

        // ---- Logo WhatsApp boribory (56 dp), eo ambany ankavanana ambonin'ny barre de navigation ----
        WhatsAppFab(Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }
}

@Composable
private fun HomeTileCard(tile: HomeTile, modifier: Modifier) {
    JimCard(modifier.clickable(onClick = tile.onClick)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            JimIcon(tile.icon, null, Modifier.size(32.dp), tint = LocalSkin.current.icon)
            Text(
                tile.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tile.subtitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RecentRow(vm: AppViewModel, t: Track) {
    val current = vm.currentId == t.id
    ListItem(
        modifier = Modifier.clickable {
            if (current) {
                if (!vm.isPlaying) vm.togglePlay()
            } else {
                val list = vm.tracks.filter { it.category == t.category }
                val index = list.indexOfFirst { it.id == t.id }
                if (index >= 0) vm.play(list, index)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            JimIcon(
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
        supportingContent = { Text("${fmt(t.durationMs)} · ${Cat.label(t.category)}") }
    )
}

/** Lecteur tab raha tsy mbola misy playback: hafatra fotsiny. */
@Composable
fun PlayerEmptyScreen() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            JimIcon(Icons.Default.GraphicEq, null, Modifier.size(56.dp), tint = LocalSkin.current.icon)
            Text(
                T.playerEmptyTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                T.playerEmptySub,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

// =====================================================================
//  BARRE DE NAVIGATION AMBANY
// =====================================================================

private class NavEntry(val screen: Screen, val icon: ImageVector, val label: String)

/**
 * Barre fixe ambany: Accueil · Bibliothèque · Lecteur · Baiboly · Dictaphone · Réglages.
 * Ny rubrique voafantina dia asongadina amin'ny effet lumineux (loko avy amin'ny thème ankehitriny).
 * [attachedToMini] = true raha misy mini-lecteur eo ambony (tsy misy fehy boribory eo ambony).
 */
@Composable
fun JimBottomBar(selected: Screen, attachedToMini: Boolean, onSelect: (Screen) -> Unit) {
    val skin = LocalSkin.current
    val entries = listOf(
        NavEntry(Screen.HOME, Icons.Default.Home, T.navHome),
        NavEntry(Screen.LIBRARY, Icons.Default.LibraryMusic, T.navLibrary),
        NavEntry(Screen.PLAYER, Icons.Default.GraphicEq, T.navPlayer),
        NavEntry(Screen.BIBLE, Icons.Default.MenuBook, T.navBible),
        NavEntry(Screen.HYMNS, Icons.Default.LibraryBooks, T.navHymnsShort),
        NavEntry(Screen.DICTAPHONE, Icons.Default.Mic, Dicta.short),
        NavEntry(Screen.SETTINGS, Icons.Default.Settings, T.navSettings)
    )
    val shape = if (attachedToMini) RectangleShape else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, skin.borderBrush(), shape)
    ) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Row(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                entries.forEach { e ->
                    NavItem(
                        icon = e.icon,
                        label = e.label,
                        selected = e.screen == selected,
                        onClick = { onSelect(e.screen) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val skin = LocalSkin.current
    val pill = RoundedCornerShape(16.dp)
    val tint = if (selected) skin.icon else skin.text.copy(alpha = 0.62f)
    val glowModifier = if (selected) {
        Modifier
            .shadow(
                10.dp, pill,
                ambientColor = skin.glow.copy(alpha = 0.35f),
                spotColor = skin.glow.copy(alpha = 0.90f)
            )
            .clip(pill)
            .background(Brush.verticalGradient(listOf(skin.glow.copy(alpha = 0.30f), skin.glow.copy(alpha = 0.10f))))
            .border(1.dp, skin.borderBrush(), pill)
    } else {
        Modifier.clip(pill)
    }
    Column(
        modifier
            .then(glowModifier)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        JimIcon(icon, null, Modifier.size(24.dp), tint = tint)
        Text(
            label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
