
package com.smartzone.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SmartZoneColorScheme = darkColorScheme(
    primary = SmartZonePrimary,
    onPrimary = SmartZoneBackground,

    primaryContainer = SmartZonePrimaryContainer,
    onPrimaryContainer = SmartZonePrimary,

    secondary = SmartZoneTextSecondary,
    onSecondary = SmartZoneBackground,

    background = SmartZoneBackground,
    onBackground = SmartZoneTextPrimary,

    surface = SmartZoneSurface,
    onSurface = SmartZoneTextPrimary,

    surfaceVariant = SmartZoneSurfaceVariant,
    onSurfaceVariant = SmartZoneTextSecondary,

    outline = SmartZoneBorder,
    outlineVariant = SmartZoneBorder,

    error = SmartZoneDanger,
    onError = SmartZoneWhite
)

@Composable
fun SmartZoneTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SmartZoneColorScheme,
        typography = Typography,
        content = content
    )
}
