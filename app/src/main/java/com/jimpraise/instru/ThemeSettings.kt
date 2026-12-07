package com.jimpraise.instru

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PALETTE = listOf(
    0xFF000000, 0xFF111111, 0xFF3A3A3A, 0xFFFFFFFF, 0xFFC0C6CF, 0xFFD4AF37,
    0xFFFF9500, 0xFFFF3B30, 0xFFE91E63, 0xFFBF5AF2, 0xFF7C4DFF, 0xFF1E90FF,
    0xFF00BCD4, 0xFF1DB373, 0xFF8BC34A, 0xFFFFEB3B, 0xFF0B0B12, 0xFF0A1424,
    0xFF1B0A0D, 0xFF0B1A13
).map { Color(it) }

private val TARGETS = listOf("Fond", "Boutons", "Bordures", "Icônes", "Texte")

/** Rubrique « Thèmes et apparence »: safidy thème + personnalisation + aperçu en temps réel. */
@Composable
fun ThemePicker(vm: AppViewModel) {
    val base = LocalBaseScheme.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Safidio ny thème. Miova miaraka amin'izany ny application manontolo, ary voatahiry ho azy.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (id in 0..Skins.CUSTOM_ID) {
                ThemeChip(Skins.resolve(id, vm.custom, base), vm.skinId == id) { vm.updateSkin(id) }
            }
        }
        if (vm.skinId == Skins.CUSTOM_ID) CustomEditor(vm)
    }
}

@Composable
private fun ThemeChip(s: Skin, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .width(98.dp)
            .clip(shape)
            .background(s.bgBrush())
            .border(if (selected) 3.dp else 1.5.dp, s.borderBrush(), shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(s.fillBrush()).border(1.5.dp, s.borderBrush(), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                androidx.compose.material3.Icon(Icons.Default.Check, null, tint = s.onButton)
            } else {
                androidx.compose.material3.Icon(Icons.Default.MusicNote, null, tint = s.onButton.copy(alpha = 0.8f))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            s.name,
            color = s.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2
        )
    }
}

@Composable
private fun CustomEditor(vm: AppViewModel) {
    val skin = LocalSkin.current
    var target by remember { mutableStateOf(0) }
    val current = Color(vm.custom[target])

    JimCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Thème personnalisé", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            // Aperçu en temps réel (mampiasa ny thème mivantana)
            Text("Aperçu en temps réel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                JimButton(onClick = {}) {
                    JimIcon(Icons.Default.MusicNote, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Bouton")
                }
                JimOutlinedButton(onClick = {}) { Text("Contour") }
                Text("Soratra", fontWeight = FontWeight.SemiBold)
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TARGETS.forEachIndexed { i, label ->
                    val sel = i == target
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier
                            .clip(shape)
                            .background(if (sel) skin.fillBrush() else skin.glassBrush())
                            .border(1.5.dp, skin.borderBrush(), shape)
                            .clickable { target = i }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (sel) skin.onButton else skin.text, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Palette de couleurs
            Text("Palette", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PALETTE.chunked(6).forEach { rowColors ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowColors.forEach { c ->
                        val picked = c.toArgb() == current.toArgb()
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (picked) 3.dp else 1.dp, if (picked) skin.border else skin.border2, CircleShape)
                                .clickable { vm.updateCustom(target, c.toArgb()) }
                        )
                    }
                }
            }

            // Réglage fin RVB
            RgbSlider("R", current.red) { vm.updateCustom(target, Color(it, current.green, current.blue).toArgb()) }
            RgbSlider("V", current.green) { vm.updateCustom(target, Color(current.red, it, current.blue).toArgb()) }
            RgbSlider("B", current.blue) { vm.updateCustom(target, Color(current.red, current.green, it).toArgb()) }

            TextButton(onClick = { vm.resetCustom() }) { Text("Réinitialiser les couleurs") }
        }
    }
}

@Composable
private fun RgbSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(20.dp), fontWeight = FontWeight.SemiBold)
        Slider(value = value, onValueChange = onChange, modifier = Modifier.weight(1f))
        Text("${(value * 255).toInt()}", Modifier.width(36.dp), textAlign = TextAlign.End)
    }
}
