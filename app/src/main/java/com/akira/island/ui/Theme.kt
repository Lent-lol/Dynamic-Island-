package com.akira.island.ui

import android.app.Activity
import android.content.res.Resources
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
internal data class UiPalette(
    val Bg: Color,
    val Card: Color,
    val CardBorder: Color,
    val IconBg: Color,
    val Primary: Color,
    val OnPrimary: Color,
    val Text: Color,
    val Sub: Color,
    val Divider: Color,
    val Nav: Color,
    val Outline: Color,
    val InactiveTrack: Color,
    val ValueBg: Color,
    val PreviewStart: Color,
    val PreviewEnd: Color,
    val PreviewLight: Color,
    val PreviewBorder: Color,
    val isLight: Boolean,
)

private val DefaultPalette = UiPalette(
    Bg = Color(0xFF000000),
    Card = Color(0xFF151517),
    CardBorder = Color(0xFF2A2A2D),
    IconBg = Color(0xFF232326),
    Primary = Color(0xFFD71921),
    OnPrimary = Color(0xFFFFFFFF),
    Text = Color(0xFFFFFFFF),
    Sub = Color(0xFFA3A3A8),
    Divider = Color(0xFF2A2A2D),
    Nav = Color(0xFF0B0B0C),
    Outline = Color(0xFF6F6F75),
    InactiveTrack = Color(0xFF3A3A3E),
    ValueBg = Color(0xFF2B1214),
    PreviewStart = Color(0xFF1B1B1E),
    PreviewEnd = Color(0xFF0F0F11),
    PreviewLight = Color(0xFF3A3A3E),
    PreviewBorder = Color(0xFF2E2E31),
    isLight = false,
)

private val LocalPalette = staticCompositionLocalOf { DefaultPalette }

internal val Ui: UiPalette
    @Composable get() = LocalPalette.current

@Composable
internal fun Activity.AppSystemBars() {
    val light = Ui.isLight
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

/** Цвета значков у пунктов настроек — как в «Настройках» iPhone: у каждой категории свой. */
object Tile {
    private val Mono = Color(0xFFEDEDED)
    val Blue = Mono
    val Green = Mono
    val Orange = Mono
    val Red = Color(0xFFD71921)
    val Purple = Mono
    val Pink = Color(0xFFD71921)
    val Teal = Mono
    val Indigo = Mono
    val Yellow = Mono
    val Gray = Color(0xFFA3A3A8)
    val Battery = Mono
    val Connection = Mono
    val Music = Mono
    val Time = Mono
    val Device = Mono
}

private val DefaultScheme = darkColorScheme(
    primary = DefaultPalette.Primary,
    onPrimary = DefaultPalette.OnPrimary,
    primaryContainer = Color(0xFF3A1215),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = DefaultPalette.Primary,
    secondaryContainer = Color(0xFF2A2A2D),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = DefaultPalette.Primary,
    background = DefaultPalette.Bg,
    onBackground = DefaultPalette.Text,
    surface = DefaultPalette.Card,
    onSurface = DefaultPalette.Text,
    surfaceVariant = DefaultPalette.IconBg,
    onSurfaceVariant = DefaultPalette.Sub,
    surfaceContainerHigh = DefaultPalette.Card,
    outline = DefaultPalette.Outline,
    outlineVariant = DefaultPalette.CardBorder,
)

private fun ColorScheme.appPalette(dark: Boolean) = UiPalette(
    Bg = background,
    Card = surfaceContainer,
    CardBorder = outlineVariant,
    IconBg = surfaceContainerHighest,
    Primary = primary,
    OnPrimary = onPrimary,
    Text = onSurface,
    Sub = onSurfaceVariant,
    Divider = outlineVariant,
    Nav = surfaceContainerHigh,
    Outline = outline,
    InactiveTrack = lerp(surfaceVariant, outline, 0.36f),
    ValueBg = secondaryContainer,
    PreviewStart = lerp(surfaceContainer, primaryContainer, 0.48f),
    PreviewEnd = surfaceContainerHigh,
    PreviewLight = primaryContainer.copy(alpha = 0.72f),
    PreviewBorder = outlineVariant,
    isLight = !dark,
)

/** Settings follow Android's palette. The independent island window uses its own styling. */
@Composable
fun IslandTheme(followSystem: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val dark = isSystemInDarkTheme()
    val systemScheme = remember(context, configuration, dark, followSystem) {
        if (followSystem && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } catch (_: Resources.NotFoundException) {
                null
            }
        } else null
    }
    val palette = remember(systemScheme, dark) { systemScheme?.appPalette(dark) ?: DefaultPalette }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = systemScheme ?: DefaultScheme,
            typography = InterTypography,
            shapes = Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(20.dp),
                extraLarge = RoundedCornerShape(22.dp),
            ),
            content = content,
        )
    }
}
