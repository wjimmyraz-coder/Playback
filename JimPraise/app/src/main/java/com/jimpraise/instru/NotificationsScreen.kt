package com.jimpraise.instru

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

private fun typeLabel(t: String): String = when (t) {
    "update" -> T.notifTypeUpdate
    "important" -> T.notifTypeImportant
    "admin" -> T.notifTypeAdmin
    else -> T.notifTypeNews
}

/** Rubrique « Notifications »: fanekena, historique, badge tsy voavaky, rohy ofisialy. */
@Composable
fun NotificationsScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    // averina alaina ny historique rehefa tonga hafatra vaovao
    LaunchedEffect(NoticeBus.version) { vm.refreshNotices() }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        // na nanaiky na tsia, mbola voasoratra ao amin'ny historique ny hafatra
    }
    var pendingLink by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JimCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(T.notifReceive, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = vm.notifEnabled,
                            onCheckedChange = { on ->
                                vm.changeNotifEnabled(on)
                                if (on && Build.VERSION.SDK_INT >= 33) {
                                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                    }
                    Text(T.notifConsentInfo, style = MaterialTheme.typography.bodySmall)
                    Text(
                        T.notifNeedInternet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${vm.unreadCount} ${T.notifUnread}",
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { vm.markAllNoticesRead() }, enabled = vm.unreadCount > 0) {
                    JimIcon(Icons.Default.DoneAll, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(T.notifMarkAll)
                }
                TextButton(onClick = { confirmClear = true }, enabled = vm.notices.isNotEmpty()) {
                    JimIcon(Icons.Default.Delete, T.notifClear, Modifier.size(18.dp))
                }
            }

            if (vm.notices.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    JimIcon(Icons.Default.Notifications, null, Modifier.size(48.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(T.notifEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            vm.notices.forEach { n ->
                JimCard(Modifier.fillMaxWidth().clickable { vm.markNoticeRead(n.id) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                typeLabel(n.type) +
                                    if (!n.read) "  ●" else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(n.ts)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (n.title.isNotBlank()) {
                            Text(
                                n.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold
                            )
                        }
                        if (n.body.isNotBlank()) Text(n.body)
                        val safe = NoticeStore.safeUrl(n.url)
                        if (safe != null) {
                            JimOutlinedButton(onClick = {
                                vm.markNoticeRead(n.id)
                                pendingLink = safe
                            }) { Text(T.notifOpenLink) }
                        }
                    }
                }
            }
        }
    }

    pendingLink?.let { link ->
        JimAlertDialog(
            onDismissRequest = { pendingLink = null },
            title = { Text(T.notifOpenLinkTitle) },
            text = { Text(link) },
            confirmButton = {
                TextButton(onClick = {
                    pendingLink = null
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        vm.message = link
                    }
                }) { Text(T.ok) }
            },
            dismissButton = { TextButton(onClick = { pendingLink = null }) { Text(T.cancel) } }
        )
    }

    if (confirmClear) {
        JimAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(T.notifClearTitle) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearNotices()
                }) { Text(T.delete) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(T.cancel) } }
        )
    }
}
