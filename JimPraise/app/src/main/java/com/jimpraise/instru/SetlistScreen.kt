package com.jimpraise.instru

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Rubrique Setlists (tafiditra amin'ny Accueil): lisitry ny hira voalahatra ho an'ny fotoana iray.
 * [openId] = id an'ny setlist misokatra (null = lisitry ny setlists).
 */
@Composable
fun SetlistsScreen(
    vm: AppViewModel,
    openId: String?,
    onOpen: (String?) -> Unit,
    onOpenPlayer: () -> Unit
) {
    val open = vm.setlists.firstOrNull { it.id == openId }
    if (open == null) SetlistList(vm, onOpen) else SetlistDetail(vm, open, onOpenPlayer)
}

@Composable
private fun SetlistList(vm: AppViewModel, onOpen: (String?) -> Unit) {
    var showCreate by remember { mutableStateOf(false) }
    var toRename by remember { mutableStateOf<Setlist?>(null) }
    var toDelete by remember { mutableStateOf<Setlist?>(null) }

    Column(Modifier.fillMaxSize()) {
        JimButton(
            onClick = { showCreate = true },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            JimIcon(Icons.Default.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(T.setlistNew)
        }
        if (vm.setlists.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    T.setlistEmpty,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(vm.setlists, key = { it.id }) { s ->
                    var menu by remember { mutableStateOf(false) }
                    ListItem(
                        modifier = Modifier.clickable { onOpen(s.id) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { JimIcon(Icons.Default.QueueMusic, null) },
                        headlineContent = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(T.playbacks(vm.setlistTracks(s).size)) },
                        trailingContent = {
                            Box {
                                IconButton(onClick = { menu = true }) { JimIcon(Icons.Default.MoreVert, T.more) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text(T.rename) }, onClick = {
                                        menu = false
                                        toRename = s
                                    })
                                    DropdownMenuItem(text = { Text(T.delete) }, onClick = {
                                        menu = false
                                        toDelete = s
                                    })
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (showCreate) {
        NameDialog(
            title = T.setlistNew,
            initial = "",
            confirmLabel = T.create,
            onDismiss = { showCreate = false }
        ) { name ->
            showCreate = false
            vm.createSetlist(name)?.let { onOpen(it) }
        }
    }
    toRename?.let { s ->
        NameDialog(
            title = T.setlistRenameTitle,
            initial = s.name,
            confirmLabel = T.ok,
            onDismiss = { toRename = null }
        ) { name ->
            vm.renameSetlist(s.id, name)
            toRename = null
        }
    }
    toDelete?.let { s ->
        JimAlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(T.setlistDeleteTitle) },
            text = {
                Column {
                    Text(s.name)
                    Spacer(Modifier.size(8.dp))
                    Text(T.setlistDeleteNote, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSetlist(s.id)
                    toDelete = null
                }) { Text(T.delete) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(T.cancel) } }
        )
    }
}

@Composable
private fun SetlistDetail(vm: AppViewModel, s: Setlist, onOpenPlayer: () -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val list = vm.setlistTracks(s)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JimButton(
                onClick = {
                    vm.playSetlist(s, 0)
                    onOpenPlayer()
                },
                enabled = list.isNotEmpty()
            ) {
                JimIcon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(T.setlistPlay)
            }
            JimOutlinedButton(onClick = { showAdd = true }) {
                JimIcon(Icons.Default.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(T.setlistAddTracks)
            }
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    T.setlistNoTracks,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                itemsIndexed(list, key = { _, t -> t.id }) { index, t ->
                    val current = vm.currentId == t.id
                    ListItem(
                        modifier = Modifier.clickable {
                            vm.playSetlist(s, index)
                            onOpenPlayer()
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
                                "${index + 1}. ${t.title}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (current) MaterialTheme.colorScheme.primary else Color.Unspecified
                            )
                        },
                        supportingContent = { Text("${fmt(t.durationMs)} · ${Cat.label(t.category)}") },
                        trailingContent = {
                            IconButton(onClick = { vm.removeFromSetlist(s.id, t.id) }) {
                                JimIcon(Icons.Default.Close, T.setlistRemove)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAdd) {
        var sel by remember(s.id) { mutableStateOf(list.map { it.id }.toSet()) }
        JimAlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(T.setlistAddTracks) },
            text = {
                if (vm.tracks.isEmpty()) {
                    Text(T.noAudioYet)
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(vm.tracks, key = { it.id }) { t ->
                            val checked = t.id in sel
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { sel = if (checked) sel - t.id else sel + t.id },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { sel = if (checked) sel - t.id else sel + t.id }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        Cat.label(t.category),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // tazomina ny filaharana efa misy; ny vaovao dia ampiana amin'ny farany
                    val kept = list.map { it.id }.filter { it in sel }
                    val added = vm.tracks.map { it.id }.filter { it in sel && it !in kept }
                    vm.setSetlistTracks(s.id, kept + added)
                    showAdd = false
                }) { Text(T.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(T.cancel) } }
        )
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    JimAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(T.setlistName) }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(T.cancel) } }
    )
}
