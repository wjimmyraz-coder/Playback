package com.jimpraise.instru

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Composants 3D Premium. Mitovy anarana amin'ny composants Material (Icon, Button, OutlinedButton,
 * Card, FilledIconButton, FilledTonalIconButton, ExtendedFloatingActionButton, AlertDialog) ka
 * ireo no ampiasain'ny écrans (tsy misy import Material ho an'ireo) -> miova ny endrika manontolo
 * nefa tsy mikasika ny logique.
 */

private val ButtonShape = RoundedCornerShape(18.dp)
private val CardShape = RoundedCornerShape(24.dp)

/** Fond verre + bordure lumineuse + ombre colorée (tsy misy animation mitohy -> tsy mandany batterie). */
@Composable
fun Modifier.glass(shape: Shape = CardShape, elevation: Dp = 10.dp): Modifier {
    val s = LocalSkin.current
    return this
        .shadow(elevation, shape, ambientColor = s.glow.copy(alpha = 0.30f), spotColor = s.glow.copy(alpha = 0.55f))
        .clip(shape)
        .background(s.glassBrush())
        .border(1.5.dp, s.borderBrush(), shape)
}

@Composable
fun JimIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified
) {
    val t = if (tint != Color.Unspecified) tint else (LocalIconTint.current ?: LocalContentColor.current)
    androidx.compose.material3.Icon(imageVector, contentDescription, modifier, t)
}

@Composable
fun JimCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.glass(CardShape, 10.dp), content = content)
}

/** Bouton 3D générique: relief, dégradé métallique, bordure lumineuse, animation d'appui. */
@Composable
private fun Pressable3D(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    shape: Shape,
    filled: Boolean,
    containerColor: Color?,
    content: @Composable () -> Unit
) {
    val s = LocalSkin.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) 0.94f else 1f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    val lift by animateFloatAsState(if (pressed && enabled) 0f else 1f, label = "lift")
    val fill: Brush? = when {
        !filled -> null
        containerColor != null -> Brush.verticalGradient(listOf(lighten(containerColor, 0.25f), containerColor, darken(containerColor, 0.35f)))
        else -> s.fillBrush()
    }
    val contentColor = if (filled) (if (containerColor != null) Color.White else s.onButton) else s.text
    val base = Modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = (1f - lift) * 2.dp.toPx()
            alpha = if (enabled) 1f else 0.42f
        }
        .shadow(
            (2 + 8 * lift).dp, shape,
            ambientColor = s.glow.copy(alpha = 0.30f), spotColor = s.glow.copy(alpha = 0.60f)
        )
        .clip(shape)
        .let { if (fill != null) it.background(fill) else it.background(s.glassBrush()) }
        .border(1.5.dp, s.borderBrush(), shape)
        .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
    Box(modifier.then(base), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides contentColor, LocalIconTint provides contentColor) {
            content()
        }
    }
}

@Composable
fun JimButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    Pressable3D(onClick, modifier.defaultMinSize(minHeight = 44.dp), enabled, ButtonShape, true, containerColor) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun JimOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Pressable3D(onClick, modifier.defaultMinSize(minHeight = 40.dp), enabled, ButtonShape, false, null) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun JimFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Pressable3D(onClick, modifier.defaultMinSize(48.dp, 48.dp), enabled, CircleShape, true, null) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun JimFilledTonalIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Pressable3D(onClick, modifier.defaultMinSize(48.dp, 48.dp), enabled, CircleShape, false, null) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun JimExtendedFloatingActionButton(
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Pressable3D(onClick, modifier.defaultMinSize(minHeight = 56.dp), true, RoundedCornerShape(20.dp), true, null) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            text()
        }
    }
}

@Composable
fun JimAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null
) {
    val s = LocalSkin.current
    val shape = RoundedCornerShape(28.dp)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.border(1.5.dp, s.borderBrush(), shape),
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = shape,
        containerColor = s.surface.copy(alpha = 0.96f),
        titleContentColor = s.text,
        textContentColor = s.text.copy(alpha = 0.88f)
    )
}
