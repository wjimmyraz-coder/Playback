package com.jimpraise.instru

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

private val delayOptions = listOf(
    0 to "Immédiatement",
    30 to "30 secondes",
    60 to "1 minute",
    300 to "5 minutes"
)
private val countdownOptions = listOf(0 to "Désactivé", 3 to "3 secondes", 5 to "5 secondes", 10 to "10 secondes")
private val fadeOptions = listOf(
    0 to "Désactivé", 1 to "1 seconde", 2 to "2 secondes", 3 to "3 secondes", 5 to "5 secondes"
)
private val themeOptions = listOf(0 to "Système", 1 to "Clair", 2 to "Sombre")

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    ListItem(
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = trailing
    )
}

@Composable
fun SettingsScreen(vm: AppViewModel, bioHardware: () -> Boolean) {
    var showChangePin by remember { mutableStateOf(false) }
    var showDelay by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var showWipe by remember { mutableStateOf(false) }
    var showCountdown by remember { mutableStateOf(false) }
    var showFadeIn by remember { mutableStateOf(false) }
    var showFadeOut by remember { mutableStateOf(false) }
    val bytes = remember(vm.tracks) { vm.storageBytes() }
    val hw = bioHardware()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        SectionTitle("Sécurité")
        SettingRow("Changer le code PIN", "Ovay ny PIN $PIN_LEN isa", onClick = { showChangePin = true })
        SettingRow(
            "Empreinte digitale",
            if (hw) "Hanokatra amin'ny rantsan-tanana" else "Tsy misy sensor na tsy voasoratra ao amin'ny finday",
            trailing = {
                Switch(
                    checked = vm.biometricEnabled && hw,
                    onCheckedChange = { vm.updateBiometric(it) },
                    enabled = hw
                )
            }
        )
        SettingRow(
            "Délai de verrouillage",
            delayOptions.first { it.first == vm.lockDelaySec }.second.let { "Mihidy: $it" },
            onClick = { showDelay = true }
        )
        SettingRow(
            "Bloquer les captures d'écran",
            "Manafina ny app ao amin'ny recents",
            trailing = {
                Switch(checked = vm.blockScreenshots, onCheckedChange = { vm.updateBlockScreenshots(it) })
            }
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle("Thèmes et apparence")
        ThemePicker(vm)
        SettingRow(
            "Mode (thème « Défaut »)",
            themeOptions.first { it.first == vm.themeMode }.second,
            onClick = { showTheme = true }
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle("Lecture")
        SettingRow(
            "Compte à rebours",
            countdownOptions.first { it.first == vm.countdownSec }.second,
            onClick = { showCountdown = true }
        )
        SettingRow(
            "Fade In",
            fadeOptions.first { it.first == vm.fadeInSec }.second,
            onClick = { showFadeIn = true }
        )
        SettingRow(
            "Fade Out",
            fadeOptions.first { it.first == vm.fadeOutSec }.second,
            onClick = { showFadeOut = true }
        )
        SettingRow(
            "Lecture automatique · Playbacks complets",
            if (vm.autoPlayComplets) "Mandeha ho azy ny manaraka" else "Arrêt automatique",
            trailing = {
                Switch(checked = vm.autoPlayComplets, onCheckedChange = { vm.updateAutoPlay(Cat.COMPLETS, it) })
            }
        )
        SettingRow(
            "Lecture automatique · Playbacks concert",
            if (vm.autoPlayConcert) "Mandeha ho azy ny manaraka" else "Arrêt automatique (par défaut)",
            trailing = {
                Switch(checked = vm.autoPlayConcert, onCheckedChange = { vm.updateAutoPlay(Cat.CONCERT, it) })
            }
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle("Stockage")
        SettingRow("Audio voatahiry", "${vm.tracks.size} fichier(s) · ${"%.1f".format(bytes / 1048576.0)} Mo")
        SettingRow("Hamafa ny bibliothèque rehetra", "Fafana tanteraka ny audio rehetra", onClick = { showWipe = true })
    }

    if (showChangePin) {
        var old by remember { mutableStateOf("") }
        var n1 by remember { mutableStateOf("") }
        var n2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        JimAlertDialog(
            onDismissRequest = { showChangePin = false },
            title = { Text("Changer le PIN") },
            text = {
                Column {
                    PinField("PIN ankehitriny", old) { old = it }
                    PinField("PIN vaovao", n1) { n1 = it }
                    PinField("Avereno ny PIN vaovao", n2) { n2 = it }
                    if (err != null) {
                        Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        n1.length != PIN_LEN -> err = "Ny PIN vaovao dia $PIN_LEN isa"
                        n1 != n2 -> err = "Tsy mitovy ny PIN vaovao roa"
                        !vm.changePin(old, n1) -> err = "PIN ankehitriny diso"
                        else -> {
                            showChangePin = false
                            vm.message = "PIN novaina"
                        }
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showChangePin = false }) { Text("Annuler") } }
        )
    }

    if (showDelay) {
        ChoiceDialog("Délai de verrouillage", delayOptions, vm.lockDelaySec, { showDelay = false }) {
            vm.updateLockDelay(it)
            showDelay = false
        }
    }
    if (showTheme) {
        ChoiceDialog("Thème", themeOptions, vm.themeMode, { showTheme = false }) {
            vm.updateTheme(it)
            showTheme = false
        }
    }
    if (showCountdown) {
        ChoiceDialog("Compte à rebours", countdownOptions, vm.countdownSec, { showCountdown = false }) {
            vm.updateCountdown(it)
            showCountdown = false
        }
    }
    if (showFadeIn) {
        ChoiceDialog("Fade In", fadeOptions, vm.fadeInSec, { showFadeIn = false }) {
            vm.updateFadeIn(it)
            showFadeIn = false
        }
    }
    if (showFadeOut) {
        ChoiceDialog("Fade Out", fadeOptions, vm.fadeOutSec, { showFadeOut = false }) {
            vm.updateFadeOut(it)
            showFadeOut = false
        }
    }
    if (showWipe) {
        JimAlertDialog(
            onDismissRequest = { showWipe = false },
            title = { Text("Hamafa ny zava-drehetra?") },
            text = { Text("Ho fafana ny audio ${vm.tracks.size} rehetra ao anatin'ny app. Tsy azo averina izany.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteAll()
                    showWipe = false
                }) { Text("Supprimer tout") }
            },
            dismissButton = { TextButton(onClick = { showWipe = false }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(PIN_LEN)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<Int, String>>,
    selected: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit
) {
    JimAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(value) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onPick(value) })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}
