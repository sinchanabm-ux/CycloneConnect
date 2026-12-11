
package com.example.cycloneconnect.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// --------------------------------------------------
// LIGHT COLOUR SCHEME
// --------------------------------------------------

private val LightColorScheme = lightColorScheme(

    primary = deepSpaceBlue,
    onPrimary = eggShell,

    secondary = blueState,
    onSecondary = pureWhite,

    tertiary = dustyDenim,
    onTertiary = inkBlack,

    background = lightBackground,
    onBackground = inkBlack,

    surface = lightSurface,
    onSurface = inkBlack,

    surfaceVariant = lightBlueContainer,
    onSurfaceVariant = blueState,

    primaryContainer = lightBlueContainer,
    onPrimaryContainer = deepSpaceBlue,

    secondaryContainer = lightBlueContainer,
    onSecondaryContainer = deepSpaceBlue,

    // Online status
    tertiaryContainer = onlineContainerLight,
    onTertiaryContainer = onOnlineContainerLight,

    surfaceTint = deepSpaceBlue,

    error = emergencyRed,
    onError = onEmergencyRed
)

// --------------------------------------------------
// DARK COLOUR SCHEME
// --------------------------------------------------

private val DarkColorScheme = darkColorScheme(

    primary = brightSkyBlue,
    onPrimary = inkBlack,

    secondary = blueState,
    onSecondary = eggShell,

    tertiary = mistBlue,
    onTertiary = inkBlack,

    background = inkBlack,
    onBackground = eggShell,

    surface = deepSpaceBlue,
    onSurface = eggShell,

    surfaceVariant = darkBlueContainer,
    onSurfaceVariant = darkOnSurfaceVariant,

    primaryContainer = darkBlueContainer,
    onPrimaryContainer = darkOnBlueContainer,

    secondaryContainer = darkBlueContainer,
    onSecondaryContainer = darkOnBlueContainer,

    // Online status
    tertiaryContainer = onlineContainerDark,
    onTertiaryContainer = onOnlineContainerDark,

    surfaceTint = mistBlue,

    error = emergencyRedDark,
    onError = onEmergencyRedDark
)

// --------------------------------------------------
// APPLICATION THEME
// --------------------------------------------------

@Composable
fun CycloneConnectTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {

    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
