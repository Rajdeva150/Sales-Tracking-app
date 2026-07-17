package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val OrganicColorScheme = lightColorScheme(
    primary = OrganicPrimary,
    onPrimary = OrganicOnPrimary,
    secondary = OrganicTextSecondary,
    tertiary = VegOrange,
    background = OrganicBg,
    onBackground = OrganicOnBg,
    surface = OrganicCardBg,
    onSurface = OrganicOnBg,
    surfaceVariant = OrganicCardItemBg,
    onSurfaceVariant = OrganicTextSecondary,
    outline = OrganicBorder
)

// We set both schemas to OrganicColorScheme to guarantee the app uses the clean Light theme
private val LightColorScheme = OrganicColorScheme
private val DarkColorScheme = OrganicColorScheme

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false, // Force false so we always use the light green organic theme
    dynamicColor: Boolean = false, // Set to false so our custom palette is always applied
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = OrganicColorScheme,
        typography = Typography,
        content = content
    )
}
