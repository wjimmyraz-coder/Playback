package com.jimpraise.instru

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** Thème (skin) iray: loko rehetra ilain'ny design 3D premium. */
data class Skin(
    val id: Int,
    val name: String,
    val bg: Color,
    val bg2: Color,
    val surface: Color,
    val button: Color,
    val button2: Color,
    val onButton: Color,
    val border: Color,
    val border2: Color,
    val icon: Color,
    val text: Color,
    val light: Boolean = false,
    val rainbow: Boolean = false
) {
    fun toScheme(b: ColorScheme): ColorScheme {
        fun raise(c: Color, f: Float) = if (light) darken(c, f * 0.6f) else lighten(c, f)
        return b.copy(
            primary = button, onPrimary = onButton, primaryContainer = button2, onPrimaryContainer = text,
            secondary = border2, onSecondary = onButton,
            secondaryContainer = raise(surface, 0.10f), onSecondaryContainer = text,
            tertiary = border, onTertiary = onButton,
            background = bg, onBackground = text,
            surface = surface, onSurface = text,
            surfaceVariant = raise(surface, 0.08f), onSurfaceVariant = text.copy(alpha = 0.72f),
            outline = border2, outlineVariant = border2.copy(alpha = 0.45f),
            surfaceContainerLowest = bg, surfaceContainerLow = surface,
            surfaceContainer = raise(surface, 0.04f), surfaceContainerHigh = raise(surface, 0.07f),
            surfaceContainerHighest = raise(surface, 0.10f),
            inverseSurface = text, inverseOnSurface = bg
        )
    }

    fun bgBrush(): Brush = Brush.verticalGradient(listOf(bg, bg2))

    /** Bordure lumineuse 3D: mazava eo ambony havia, maizina eo ambany havanana. */
    fun borderBrush(): Brush =
        if (rainbow) Brush.linearGradient(RAINBOW) else Brush.linearGradient(listOf(lighten(border, 0.25f), border, border2))

    /** Dégradé métallique ho an'ny boutons. */
    fun fillBrush(): Brush =
        if (rainbow) Brush.horizontalGradient(RAINBOW.map { darken(it, 0.18f) })
        else Brush.verticalGradient(listOf(lighten(button, 0.30f), button, button2))

    /** Effet verre: translucide + reflet. */
    fun glassBrush(): Brush {
        val top = (if (light) surface else lighten(surface, 0.10f)).copy(alpha = 0.82f)
        val bottom = surface.copy(alpha = 0.58f)
        return Brush.verticalGradient(listOf(top, bottom))
    }

    val glow: Color get() = if (rainbow) Color(0xFFBF5AF2) else border
}

fun lighten(c: Color, f: Float): Color = lerp(c, Color.White, f.coerceIn(0f, 1f))
fun darken(c: Color, f: Float): Color = lerp(c, Color.Black, f.coerceIn(0f, 1f))

val RAINBOW = listOf(
    Color(0xFFFF3B30), Color(0xFFFF9500), Color(0xFFFFD60A), Color(0xFF34C759),
    Color(0xFF32ADE6), Color(0xFF5E5CE6), Color(0xFFBF5AF2)
)

object Skins {
    const val DEFAULT_ID = 0
    const val CUSTOM_ID = 10
    const val FIRST_RUN_ID = 1

    val names = listOf(
        "Défaut", "Gold Premium", "Blue Neon", "Purple 3D", "Emerald", "Red Concert",
        "Silver Luxury", "White Premium", "Rose Gold", "Rainbow", "Personnalisé"
    )

    fun nameOf(id: Int) = when (id) {
        DEFAULT_ID -> T.skinDefault
        CUSTOM_ID -> T.skinCustom
        else -> names.getOrElse(id) { names[0] }
    }

    /** Loko par défaut ho an'ny thème personnalisé: [fond, boutons, bordures, icônes, texte]. */
    val customDefaults = listOf(0xFF0B0B12.toInt(), 0xFFFF7A00.toInt(), 0xFFFFC266.toInt(), 0xFFFFC266.toInt(), 0xFFF5F5F5.toInt())

    private fun c(v: Long) = Color(v)

    private fun preset(id: Int): Skin = when (id) {
        1 -> Skin(1, names[1], c(0xFF0B0B0D), c(0xFF1A1407), c(0xFF17140C), c(0xFFD4AF37), c(0xFF8C6D1F), c(0xFF1A1200),
            c(0xFFFFD86B), c(0xFF8C6D1F), c(0xFFFFD86B), c(0xFFF6EBD0))
        2 -> Skin(2, names[2], c(0xFF03060F), c(0xFF061A33), c(0xFF0A1424), c(0xFF1E90FF), c(0xFF0A4DA3), Color.White,
            c(0xFF3DDCFF), c(0xFF1E5BFF), c(0xFF5CC8FF), c(0xFFE6F3FF))
        3 -> Skin(3, names[3], c(0xFF0F0618), c(0xFF22103A), c(0xFF1C1030), c(0xFF8E44EC), c(0xFF4B1A8F), Color.White,
            c(0xFFD0A5FF), c(0xFF7A3FD0), c(0xFFD7B5FF), c(0xFFF1E8FF))
        4 -> Skin(4, names[4], c(0xFF030B07), c(0xFF06251A), c(0xFF0B1A13), c(0xFF1DB373), c(0xFF0B6B45), Color.White,
            c(0xFF59F0A8), c(0xFF138A58), c(0xFF6DF2B4), c(0xFFE3FFF1))
        5 -> Skin(5, names[5], c(0xFF0A0305), c(0xFF2A070C), c(0xFF1B0A0D), c(0xFFE02B3A), c(0xFF8E1020), Color.White,
            c(0xFFFF6B77), c(0xFFB01626), c(0xFFFF8A93), c(0xFFFFE9EA))
        6 -> Skin(6, names[6], c(0xFF0A0B0D), c(0xFF1C1F24), c(0xFF16181C), c(0xFFC0C6CF), c(0xFF6E7681), c(0xFF101114),
            c(0xFFE8ECF2), c(0xFF7D8590), c(0xFFDDE2E9), c(0xFFF1F3F6))
        7 -> Skin(7, names[7], c(0xFFFFFFFF), c(0xFFE9ECF1), c(0xFFFFFFFF), c(0xFF8E98A6), c(0xFF5B6470), Color.White,
            c(0xFFB8C0CC), c(0xFF8E98A6), c(0xFF5B6470), c(0xFF14171C), light = true)
        8 -> Skin(8, names[8], c(0xFF0C0807), c(0xFF2A1613), c(0xFF1D1210), c(0xFFE8A598), c(0xFFA85F52), c(0xFF1F0E0B),
            c(0xFFFFC9B8), c(0xFFB76E79), c(0xFFFFC9B8), c(0xFFFFEDE6))
        9 -> Skin(9, names[9], c(0xFF08060F), c(0xFF14102A), c(0xFF120E22), c(0xFFFF4D8D), c(0xFF7A5CFF), Color.White,
            c(0xFFFF6BCB), c(0xFF7A5CFF), Color.White, Color.White, rainbow = true)
        else -> preset(1)
    }

    private fun custom(v: List<Int>): Skin {
        val bg = Color(v[0]); val btn = Color(v[1]); val bor = Color(v[2]); val ic = Color(v[3]); val tx = Color(v[4])
        val light = bg.luminance() > 0.5f
        return Skin(
            CUSTOM_ID, names[CUSTOM_ID],
            bg = bg, bg2 = if (light) darken(bg, 0.08f) else darken(bg, 0.35f),
            surface = if (light) bg else lighten(bg, 0.06f),
            button = btn, button2 = darken(btn, 0.40f),
            onButton = if (btn.luminance() > 0.45f) Color(0xFF101010) else Color.White,
            border = bor, border2 = darken(bor, 0.35f), icon = ic, text = tx, light = light
        )
    }

    /** Thème "Défaut": mitazona ny loko Material efa misy (Système / Clair / Sombre). */
    private fun fromBase(b: ColorScheme): Skin = Skin(
        DEFAULT_ID, names[0], b.background, b.surface, b.surface, b.primary, darken(b.primary, 0.35f), b.onPrimary,
        lighten(b.primary, 0.3f), b.primary, b.primary, b.onSurface, light = b.background.luminance() > 0.5f
    )

    fun resolve(id: Int, customColors: List<Int>, base: ColorScheme): Skin = when (id) {
        DEFAULT_ID -> fromBase(base)
        CUSTOM_ID -> custom(customColors)
        else -> preset(id)
    }
}

val LocalSkin = staticCompositionLocalOf { Skins.resolve(1, Skins.customDefaults, lightColorScheme()) }
val LocalBaseScheme = staticCompositionLocalOf<ColorScheme> { lightColorScheme() }
val LocalIconTint = compositionLocalOf<Color?> { null }

private val JimShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

/** Mamono ny application manontolo amin'ny thème voafidy (miova avy hatrany, tsy mila redémarrage). */
@Composable
fun JimSkin(vm: AppViewModel, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val skin = remember(vm.skinId, vm.custom, base) { Skins.resolve(vm.skinId, vm.custom, base) }
    val scheme = remember(skin, base) { if (skin.id == Skins.DEFAULT_ID) base else skin.toScheme(base) }
    val view = LocalView.current
    SideEffect {
        if (skin.id != Skins.DEFAULT_ID) {
            val w = (view.context as? Activity)?.window
            if (w != null) {
                val c = WindowCompat.getInsetsController(w, view)
                c.isAppearanceLightStatusBars = skin.light
                c.isAppearanceLightNavigationBars = skin.light
            }
        }
    }
    CompositionLocalProvider(LocalBaseScheme provides base) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = JimShapes) {
            CompositionLocalProvider(
                LocalSkin provides skin,
                LocalIconTint provides skin.icon,
                LocalContentColor provides skin.text
            ) {
                Box(Modifier.fillMaxSize().background(skin.bgBrush())) { content() }
            }
        }
    }
}

/** Fond dégradé an'ny écran feno (Player / Concert). */
@Composable
fun Modifier.skinBackground(): Modifier = this.background(LocalSkin.current.bgBrush())
