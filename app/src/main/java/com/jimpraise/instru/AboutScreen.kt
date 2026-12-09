package com.jimpraise.instru

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Suppress("DEPRECATION")
private fun appVersion(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "—"
} catch (e: Exception) {
    "—"
}

private enum class LegalDoc { PRIVACY, TERMS, NOTICE, LICENSES }

/** Rubrique « À propos »: identité, créateur/administrateur, fonctionnalités, contact, pages légales, copyright. */
@Composable
fun AboutScreen() {
    val version = appVersion(LocalContext.current)
    var doc by remember { mutableStateOf<LegalDoc?>(null) }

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
                Legal.APP,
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
                    Text(Legal.CREATOR, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text(T.aboutAdmin, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(Legal.CREATOR, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(T.aboutFeaturesTitle, fontWeight = FontWeight.SemiBold)
                Text(T.aboutF1)
                Text(T.aboutF2)
                Text(T.aboutF3)
                Text(T.aboutF4)
                Text(T.aboutF5)
                Text(T.aboutF6)
            }
            SupportCard(Modifier.fillMaxWidth())

            Text(
                Legal.sectionTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            JimCard(Modifier.fillMaxWidth()) {
                LegalRow(Legal.privacyTitle) { doc = LegalDoc.PRIVACY }
                HorizontalDivider()
                LegalRow(Legal.termsTitle) { doc = LegalDoc.TERMS }
                HorizontalDivider()
                LegalRow(Legal.noticeTitle) { doc = LegalDoc.NOTICE }
                HorizontalDivider()
                LegalRow(Legal.licensesTitle) { doc = LegalDoc.LICENSES }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Copyright © 2026 ${Legal.CREATOR}",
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

    doc?.let { d ->
        val (title, body) = when (d) {
            LegalDoc.PRIVACY -> Legal.privacyTitle to Legal.privacy
            LegalDoc.TERMS -> Legal.termsTitle to Legal.terms
            LegalDoc.NOTICE -> Legal.noticeTitle to Legal.notice
            LegalDoc.LICENSES -> Legal.licensesTitle to Legal.licenses
        }
        JimAlertDialog(
            onDismissRequest = { doc = null },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("${Legal.updatedLabel}: ${Legal.UPDATED}", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { doc = null }) { Text(Legal.close) } }
        )
    }
}

@Composable
private fun LegalRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        JimIcon(Icons.Default.ChevronRight, null)
    }
}
