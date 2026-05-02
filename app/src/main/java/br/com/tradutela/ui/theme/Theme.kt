package br.com.tradutela.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = CyanAccent,
    secondary = SkyAccent,
    background = Sand,
    surface = ColorWhite,
    onPrimary = ColorWhite,
    onSecondary = Ink,
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = ColorGray,
)

private val DarkColors = darkColorScheme(
    primary = SkyAccent,
    secondary = CyanAccent,
    background = Ink,
    surface = SurfaceBlue,
    onPrimary = Ink,
    onSecondary = Ink,
    onBackground = Sand,
    onSurface = Sand,
    onSurfaceVariant = Slate,
)

@Composable
fun TraduTelaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        content = content,
    )
}
