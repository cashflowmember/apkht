package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.WebThemePalette

private fun blendColors(base: Color, overlay: Color, ratio: Float): Color {
    val inv = 1f - ratio
    return Color(
        red = base.red * inv + overlay.red * ratio,
        green = base.green * inv + overlay.green * ratio,
        blue = base.blue * inv + overlay.blue * ratio,
        alpha = 1f,
    )
}

private fun contrastInkFor(background: Color): Color =
    if (background.luminance() > 0.52f) Color(0xFF111318) else Color(0xFFF6F7FA)

private fun buildSyncedColorScheme(
    isDark: Boolean,
    syncedPalette: WebThemePalette?,
): ColorScheme {
    if (syncedPalette == null) {
        return if (isDark) {
            darkColorScheme(
                primary = BrandPrimary,
                onPrimary = Color.White,
                primaryContainer = BrandPrimaryContainer,
                onPrimaryContainer = BrandPrimaryLight,
                secondary = LiveFallbackAccent,
                onSecondary = Color.White,
                background = DarkBackground,
                onBackground = DarkOnBackground,
                surface = DarkSurface,
                onSurface = DarkOnSurface,
                surfaceVariant = DarkSurfaceVariant,
                onSurfaceVariant = DarkOnSurfaceVariant,
                outline = DarkOutline,
                outlineVariant = DarkOutlineSubtle,
                error = ErrorRed,
                onError = Color.White,
                errorContainer = ErrorContainerDark,
                onErrorContainer = Color(0xFFFFB4B4),
                surfaceContainerLowest = Color(0xFF090A0D),
                surfaceContainerLow = DarkBackground,
                surfaceContainer = DarkSurface,
                surfaceContainerHigh = DarkSurfaceVariant,
                surfaceContainerHighest = DarkSurfaceElevated,
            )
        } else {
            lightColorScheme(
                primary = BrandPrimary,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE5E5),
                onPrimaryContainer = Color(0xFF5E0B0B),
                secondary = LiveFallbackAccent,
                onSecondary = Color.White,
                background = LightBackground,
                onBackground = LightOnBackground,
                surface = LightSurface,
                onSurface = LightOnSurface,
                surfaceVariant = LightSurfaceVariant,
                onSurfaceVariant = LightOnSurfaceVariant,
                outline = LightOutline,
                outlineVariant = LightOutlineSubtle,
                error = ErrorRed,
                onError = Color.White,
                errorContainer = Color(0xFFFFE5E5),
                onErrorContainer = Color(0xFF6B0A0A),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = LightBackground,
                surfaceContainer = LightSurface,
                surfaceContainerHigh = LightSurfaceVariant,
                surfaceContainerHighest = Color(0xFFE0E4EC),
            )
        }
    }

    val bg = Color(syncedPalette.backgroundArgb)
    val surface = Color(syncedPalette.surfaceArgb)
    val accent = Color(syncedPalette.accentArgb)
    val text = Color(syncedPalette.textArgb)
    val onAccent = contrastInkFor(accent)

    val subtleLift = if (isDark) Color.White else Color.Black
    val surfaceHigh = blendColors(surface, subtleLift, if (isDark) 0.06f else 0.045f)
    val surfaceElevated = blendColors(surface, subtleLift, if (isDark) 0.11f else 0.08f)
    val outline = blendColors(surface, text, if (isDark) 0.20f else 0.18f)
    val outlineSubtle = blendColors(surface, text, if (isDark) 0.10f else 0.09f)
    val mutedText = blendColors(bg, text, 0.66f)
    val accentContainer = blendColors(surface, accent, if (isDark) 0.24f else 0.14f)

    return if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = blendColors(accent, Color.White, 0.45f),
            secondary = accent,
            onSecondary = onAccent,
            secondaryContainer = accentContainer,
            onSecondaryContainer = text,
            tertiary = accent,
            onTertiary = onAccent,
            background = bg,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = mutedText,
            outline = outline,
            outlineVariant = outlineSubtle,
            error = ErrorRed,
            onError = Color.White,
            errorContainer = ErrorContainerDark,
            onErrorContainer = Color(0xFFFFB4B4),
            surfaceContainerLowest = blendColors(bg, Color.Black, 0.25f),
            surfaceContainerLow = bg,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceElevated,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = blendColors(accent, Color.Black, 0.45f),
            secondary = accent,
            onSecondary = onAccent,
            secondaryContainer = accentContainer,
            onSecondaryContainer = text,
            tertiary = accent,
            onTertiary = onAccent,
            background = bg,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = mutedText,
            outline = outline,
            outlineVariant = outlineSubtle,
            error = ErrorRed,
            onError = Color.White,
            errorContainer = Color(0xFFFFE5E5),
            onErrorContainer = Color(0xFF6B0A0A),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = bg,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceElevated,
        )
    }
}

val HomeTofyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun HomeTofyTheme(
    darkTheme: Boolean = true,
    syncedPalette: WebThemePalette? = null,
    content: @Composable () -> Unit,
) {
    val targetScheme = buildSyncedColorScheme(darkTheme, syncedPalette)
    val animSpec = tween<Color>(durationMillis = 360)

    val animatedBg by animateColorAsState(targetScheme.background, animSpec, label = "theme_bg")
    val animatedSurface by animateColorAsState(targetScheme.surface, animSpec, label = "theme_surface")
    val animatedPrimary by animateColorAsState(targetScheme.primary, animSpec, label = "theme_primary")
    val animatedOnBg by animateColorAsState(targetScheme.onBackground, animSpec, label = "theme_on_bg")
    val animatedOnSurface by animateColorAsState(targetScheme.onSurface, animSpec, label = "theme_on_surface")
    val animatedSurfaceHigh by animateColorAsState(targetScheme.surfaceContainerHigh, animSpec, label = "theme_surface_high")
    val animatedOutline by animateColorAsState(targetScheme.outline, animSpec, label = "theme_outline")
    val animatedOutlineVariant by animateColorAsState(targetScheme.outlineVariant, animSpec, label = "theme_outline_var")

    val colorScheme = targetScheme.copy(
        background = animatedBg,
        surface = animatedSurface,
        primary = animatedPrimary,
        secondary = animatedPrimary,
        onBackground = animatedOnBg,
        onSurface = animatedOnSurface,
        surfaceContainer = animatedSurface,
        surfaceContainerLow = animatedBg,
        surfaceContainerHigh = animatedSurfaceHigh,
        outline = animatedOutline,
        outlineVariant = animatedOutlineVariant,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            val effectiveDark = colorScheme.background.luminance() < 0.5f
            insetsController.isAppearanceLightStatusBars = !effectiveDark
            insetsController.isAppearanceLightNavigationBars = !effectiveDark
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HomeTofyTypography,
        shapes = HomeTofyShapes,
        content = content,
    )
}
