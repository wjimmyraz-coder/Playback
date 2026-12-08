package com.jimpraise.instru

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
private fun KeyButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun PinPad(
    title: String,
    subtitle: String?,
    errorText: String?,
    onComplete: (String) -> Unit,
    onFingerprint: (() -> Unit)? = null
) {
    var pin by remember { mutableStateOf("") }

    fun press(d: String) {
        if (pin.length < PIN_LEN) {
            pin += d
            if (pin.length == PIN_LEN) {
                val done = pin
                pin = ""
                onComplete(done)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Lock, null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(PIN_LEN) { i ->
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (i < pin.length) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            errorText ?: " ",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(16.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { d ->
                        KeyButton(onClick = { press(d) }) {
                            Text(d, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                if (onFingerprint != null) {
                    KeyButton(onClick = onFingerprint) { Icon(Icons.Default.Fingerprint, "Empreinte") }
                } else {
                    Spacer(Modifier.size(72.dp))
                }
                KeyButton(onClick = { press("0") }) {
                    Text("0", style = MaterialTheme.typography.headlineSmall)
                }
                KeyButton(onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) }) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, "Effacer")
                }
            }
        }
    }
}

@Composable
fun PinSetupScreen(onDone: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    PinPad(
        title = if (first == null) "Mamorona PIN" else "Hamafiso ny PIN",
        subtitle = "PIN $PIN_LEN isa hiaro ny audio-nao",
        errorText = err,
        onComplete = { p ->
            if (first == null) {
                first = p
                err = null
            } else if (first == p) {
                onDone(p)
            } else {
                first = null
                err = "Tsy mitovy ny PIN roa. Avereno."
            }
        }
    )
}

@Composable
fun LockScreen(vm: AppViewModel, canBiometric: () -> Boolean, onBiometric: () -> Unit) {
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        delay(350)
        if (canBiometric()) onBiometric()
    }
    PinPad(
        title = "Jim Praise Instru",
        subtitle = "Ampidiro ny PIN na ny rantsan-tanana",
        errorText = err,
        onComplete = { err = vm.tryUnlock(it) },
        onFingerprint = if (canBiometric()) onBiometric else null
    )
}
