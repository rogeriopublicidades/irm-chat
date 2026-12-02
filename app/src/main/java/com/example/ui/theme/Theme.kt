package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.data.local.IrcFontScale
import com.example.data.local.IrcThemeOption

val LocalIrcColors = staticCompositionLocalOf { TerminalDarkPalette }
val LocalIrcShowSeconds = staticCompositionLocalOf { false }

private val IrcShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp),
)

@Composable
fun IrcChatTheme(
    themeOption: IrcThemeOption = IrcThemeOption.TERMINAL_DARK,
    fontScale: IrcFontScale = IrcFontScale.MEDIUM,
    showSeconds: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = paletteForTheme(themeOption)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.nickSelf,
            onPrimary = palette.topBarText,
            secondary = palette.onlineSuccess,
            onSecondary = palette.badgeText,
            tertiary = palette.systemMessage,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error,
        )
    } else {
        lightColorScheme(
            primary = palette.nickSelf,
            onPrimary = palette.topBarText,
            secondary = palette.onlineSuccess,
            onSecondary = palette.badgeText,
            tertiary = palette.systemMessage,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error,
        )
    }

    CompositionLocalProvider(
        LocalIrcColors provides palette,
        LocalIrcShowSeconds provides showSeconds,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildIrcTypography(fontScale.multiplier),
            shapes = IrcShapes,
            content = content,
        )
    }
}
