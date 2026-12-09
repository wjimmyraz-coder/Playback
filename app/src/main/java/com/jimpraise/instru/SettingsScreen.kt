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

// Fonctions (tsy val) mba hiova miaraka amin'ny langue
private fun delayOptions() = listOf(
    0 to T.delayNow,
    30 to T.delay30,
    60 to T.delay60,
    300 to T.delay300
)
private fun countdownOptions() = listOf(
    0 to T.off, 3 to T.seconds(3), 5 to T.seconds(5), 10 to T.seconds(10)
)
private fun fadeOptions() = listOf(
    0 to T.off, 1 to T.seconds(1), 2 to T.seconds(2), 3 to T.seconds(3), 5 to T.seconds(5)
)
private fun themeOptions() = listOf(0 to T.modeSystem, 1 to T.modeLight, 2 to T.modeDark)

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
fun SettingsScreen(vm: AppViewModel, bioHardware: () -> Boolean, onOpenAbout: () -> Unit = {}, onOpenEq: () -> Unit = {}, onOpenAdmin: () -> Unit = {}) {
    var showChangePin by remember { mutableStateOf(false) }
    var showDelay by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var showWipe by remember { mutableStateOf(false) }
    var showLang by remember { mutableStateOf(false) }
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
        SectionTitle(T.secLanguage)
        SettingRow(T.language, I18n.lang.display, onClick = { showLang = true })

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(T.secSecurity)
        SettingRow(T.changePin, T.changePinSub(PIN_LEN), onClick = { showChangePin = true })
        SettingRow(
            T.fingerprintShort,
            if (hw) T.fingerprintSubOn else T.fingerprintSubOff,
            trailing = {
                Switch(
                    checked = vm.biometricEnabled && hw,
                    onCheckedChange = { vm.updateBiometric(it) },
                    enabled = hw
                )
            }
        )
        SettingRow(
            T.lockDelay,
            delayOptions().first { it.first == vm.lockDelaySec }.second.let { T.lockDelaySub(it) },
            onClick = { showDelay = true }
        )
        SettingRow(
            T.blockShots,
            T.blockShotsSub,
            trailing = {
                Switch(checked = vm.blockScreenshots, onCheckedChange = { vm.updateBlockScreenshots(it) })
            }
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(T.secThemes)
        ThemePicker(vm)
        SettingRow(
            T.modeTitle,
            themeOptions().first { it.first == vm.themeMode }.second,
            onClick = { showTheme = true }
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(T.secPlayback)
        SettingRow(
            T.countdown,
            countdownOptions().first { it.first == vm.countdownSec }.second,
            onClick = { showCountdown = true }
        )
        SettingRow(
            T.fadeIn,
            fadeOptions().first { it.first == vm.fadeInSec }.second,
            onClick = { showFadeIn = true }
        )
        SettingRow(
            T.fadeOut,
            fadeOptions().first { it.first == vm.fadeOutSec }.second,
            onClick = { showFadeOut = true }
        )
        SettingRow(
            T.autoPlayComplets,
            if (vm.autoPlayComplets) T.autoNextPlays else T.autoStop,
            trailing = {
                Switch(checked = vm.autoPlayComplets, onCheckedChange = { vm.updateAutoPlay(Cat.COMPLETS, it) })
            }
        )
        SettingRow(
            T.autoPlayConcert,
            if (vm.autoPlayConcert) T.autoNextPlays else T.autoStopDefault,
            trailing = {
                Switch(checked = vm.autoPlayConcert, onCheckedChange = { vm.updateAutoPlay(Cat.CONCERT, it) })
            }
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(tr("Feo", "Audio", "Audio"))
        SettingRow(
            tr("Égaliseur audio", "Égaliseur audio", "Audio equalizer"),
            tr("Bass, Medium, Treble, 10 bandes, presets", "Bass, Medium, Treble, 10 bandes, presets", "Bass, Medium, Treble, 10 bands, presets"),
            onClick = onOpenEq
        )

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(T.secStorage)
        SettingRow(T.storedAudio, T.storedSub(vm.tracks.size, "%.1f".format(bytes / 1048576.0)))
        SettingRow(T.wipeTitle, T.wipeSub, onClick = { showWipe = true })

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(T.about)
        SettingRow(T.about, "Jim Praise Instru", onClick = onOpenAbout)

        HorizontalDivider(Modifier.padding(top = 8.dp))
        SectionTitle(tr("Administrateur", "Administrateur", "Administrator"))
        SettingRow(
            tr("Espace administrateur", "Espace administrateur", "Admin area"),
            tr("Ho an'ny administrateur ihany (mila tenimiafina sy code 2FA)", "Réservé à l'administrateur (mot de passe + code 2FA)", "Administrator only (password + 2FA code)"),
            onClick = onOpenAdmin
        )
    }

    if (showChangePin) {
        var old by remember { mutableStateOf("") }
        var n1 by remember { mutableStateOf("") }
        var n2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        JimAlertDialog(
            onDismissRequest = { showChangePin = false },
            title = { Text(T.changePinTitle) },
            text = {
                Column {
                    PinField(T.pinCurrent, old) { old = it }
                    PinField(T.pinNew, n1) { n1 = it }
                    PinField(T.pinRepeat, n2) { n2 = it }
                    if (err != null) {
                        Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        n1.length != PIN_LEN -> err = T.pinLenErr(PIN_LEN)
                        n1 != n2 -> err = T.pinMismatch
                        !vm.changePin(old, n1) -> err = T.pinCurrentWrong
                        else -> {
                            showChangePin = false
                            vm.message = T.pinChanged
                        }
                    }
                }) { Text(T.ok) }
            },
            dismissButton = { TextButton(onClick = { showChangePin = false }) { Text(T.cancel) } }
        )
    }

    if (showDelay) {
        ChoiceDialog(T.lockDelay, delayOptions(), vm.lockDelaySec, { showDelay = false }) {
            vm.updateLockDelay(it)
            showDelay = false
        }
    }
    if (showTheme) {
        ChoiceDialog(T.theme, themeOptions(), vm.themeMode, { showTheme = false }) {
            vm.updateTheme(it)
            showTheme = false
        }
    }
    if (showCountdown) {
        ChoiceDialog(T.countdown, countdownOptions(), vm.countdownSec, { showCountdown = false }) {
            vm.updateCountdown(it)
            showCountdown = false
        }
    }
    if (showFadeIn) {
        ChoiceDialog(T.fadeIn, fadeOptions(), vm.fadeInSec, { showFadeIn = false }) {
            vm.updateFadeIn(it)
            showFadeIn = false
        }
    }
    if (showFadeOut) {
        ChoiceDialog(T.fadeOut, fadeOptions(), vm.fadeOutSec, { showFadeOut = false }) {
            vm.updateFadeOut(it)
            showFadeOut = false
        }
    }
    if (showLang) {
        ChoiceDialog(
            T.language,
            Lang.values().map { it.ordinal to it.display },
            I18n.lang.ordinal,
            { showLang = false }
        ) {
            vm.updateLanguage(Lang.values()[it])
            showLang = false
        }
    }
    if (showWipe) {
        JimAlertDialog(
            onDismissRequest = { showWipe = false },
            title = { Text(T.wipeDialogTitle) },
            text = { Text(T.wipeDialogText(vm.tracks.size)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteAll()
                    showWipe = false
                }) { Text(T.deleteAll) }
            },
            dismissButton = { TextButton(onClick = { showWipe = false }) { Text(T.cancel) } }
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
        dismissButton = { TextButton(onClick = onDismiss) { Text(T.close) } }
    )
}
