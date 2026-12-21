package com.voidexplorer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voidexplorer.app.data.local.prefs.VoidAccentPreset
import com.voidexplorer.app.data.local.prefs.VoidCornerPreset
import com.voidexplorer.app.data.local.prefs.VoidSettings
import com.voidexplorer.app.data.local.prefs.VoidThemeMode

@Immutable
data class VoidPalette(
    val canvas: Color,
    val secondaryCanvas: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val border: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color = Color(0xFFFF5252),
    val success: Color = Color(0xFF4CAF50),
    val warning: Color = Color(0xFFFFB74D),
    val isDark: Boolean = true
)

val LocalVoidPalette = staticCompositionLocalOf {
    VoidPalette(
        canvas = Color(0xFF000000),
        secondaryCanvas = Color(0xFF080808),
        surface = Color(0xFF111111),
        elevatedSurface = Color(0xFF181818),
        border = Color(0xFF242424),
        primaryText = Color(0xFFFFFFFF),
        secondaryText = Color(0xFFA0A0A0),
        tertiaryText = Color(0xFF707070),
        accent = Color(0xFF4DD0E1),
        onAccent = Color(0xFF000000),
        isDark = true
    )
}

val LocalVoidSettings = staticCompositionLocalOf { VoidSettings() }

private val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

val VoidTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    )
)

fun TextStyle.tabular(): TextStyle = merge(TabularStyle)

@Composable
fun VoidTheme(
    settings: VoidSettings,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        VoidThemeMode.AMOLED, VoidThemeMode.DARK -> true
        VoidThemeMode.LIGHT -> false
        VoidThemeMode.SYSTEM -> systemDark
    }
    val accentColor = Color(settings.accentPreset.hex)
    val onAccentColor = if (settings.accentPreset == VoidAccentPreset.ICE_WHITE ||
        settings.accentPreset == VoidAccentPreset.CYAN ||
        settings.accentPreset == VoidAccentPreset.AMBER
    ) Color(0xFF000000) else Color(0xFFFFFFFF)

    val palette = when {
        settings.themeMode == VoidThemeMode.AMOLED || (settings.themeMode == VoidThemeMode.SYSTEM && systemDark) -> VoidPalette(
            canvas = Color(0xFF000000),
            secondaryCanvas = Color(0xFF080808),
            surface = Color(0xFF111111),
            elevatedSurface = Color(0xFF181818),
            border = Color(0xFF242424),
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA0A0A0),
            tertiaryText = Color(0xFF707070),
            accent = accentColor,
            onAccent = onAccentColor,
            isDark = true
        )
        useDark -> VoidPalette(
            canvas = Color(0xFF0C0D10),
            secondaryCanvas = Color(0xFF121419),
            surface = Color(0xFF181B22),
            elevatedSurface = Color(0xFF20242D),
            border = Color(0xFF2C313C),
            primaryText = Color(0xFFF5F7FA),
            secondaryText = Color(0xFFA5ABB8),
            tertiaryText = Color(0xFF707785),
            accent = accentColor,
            onAccent = onAccentColor,
            isDark = true
        )
        else -> VoidPalette(
            canvas = Color(0xFFF6F7F9),
            secondaryCanvas = Color(0xFFECEEF2),
            surface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFF0F2F6),
            border = Color(0xFFDDE1E7),
            primaryText = Color(0xFF0C0E12),
            secondaryText = Color(0xFF4F5663),
            tertiaryText = Color(0xFF7A8291),
            accent = if (settings.accentPreset == VoidAccentPreset.ICE_WHITE) Color(0xFF111318) else accentColor,
            onAccent = Color(0xFFFFFFFF),
            isDark = false
        )
    }

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.secondaryText,
            background = palette.canvas,
            onBackground = palette.primaryText,
            surface = palette.surface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.elevatedSurface,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.secondaryText,
            background = palette.canvas,
            onBackground = palette.primaryText,
            surface = palette.surface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.elevatedSurface,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.border,
            error = palette.danger
        )
    }

    val corner = settings.cornerPreset
    val shapes = Shapes(
        small = RoundedCornerShape(corner.buttonDp.dp),
        medium = RoundedCornerShape(corner.cardDp.dp),
        large = RoundedCornerShape((corner.cardDp + 4).coerceAtMost(24).dp)
    )

    CompositionLocalProvider(
        LocalVoidPalette provides palette,
        LocalVoidSettings provides settings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VoidTypography,
            shapes = shapes,
            content = content
        )
    }
}

object VoidThemeTokens {
    val palette: VoidPalette
        @Composable get() = LocalVoidPalette.current

    val settings: VoidSettings
        @Composable get() = LocalVoidSettings.current

    val corner: VoidCornerPreset
        @Composable get() = LocalVoidSettings.current.cornerPreset
}
