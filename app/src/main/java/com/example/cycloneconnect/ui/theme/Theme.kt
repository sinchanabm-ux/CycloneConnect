package com.example.cycloneconnect.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.example.cycloneconnect.data.preferences.AccessibilityPreferences
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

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
    tertiaryContainer = onlineContainerDark,
    onTertiaryContainer = onOnlineContainerDark,
    surfaceTint = mistBlue,
    // Light red: dark red text is unreadable on dark surfaces
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

// --------------------------------------------------
// ACCESSIBILITY TYPOGRAPHY
// --------------------------------------------------

private fun TextStyle.scaled(factor: Float): TextStyle {
    return copy(
        fontSize = TextUnit(fontSize.value * factor, fontSize.type),
        lineHeight = TextUnit(lineHeight.value * factor, lineHeight.type)
    )
}

private fun Typography.scaled(factor: Float): Typography {
    return Typography(
        displayLarge = displayLarge.scaled(factor),
        displayMedium = displayMedium.scaled(factor),
        displaySmall = displaySmall.scaled(factor),

        headlineLarge = headlineLarge.scaled(factor),
        headlineMedium = headlineMedium.scaled(factor),
        headlineSmall = headlineSmall.scaled(factor),

        titleLarge = titleLarge.scaled(factor),
        titleMedium = titleMedium.scaled(factor),
        titleSmall = titleSmall.scaled(factor),

        bodyLarge = bodyLarge.scaled(factor),
        bodyMedium = bodyMedium.scaled(factor),
        bodySmall = bodySmall.scaled(factor),

        labelLarge = labelLarge.scaled(factor),
        labelMedium = labelMedium.scaled(factor),
        labelSmall = labelSmall.scaled(factor)
    )
}

// --------------------------------------------------
// APPLICATION THEME
// --------------------------------------------------

val LocalReduceAnimations = staticCompositionLocalOf {
    false
}

val LocalHighContrast = staticCompositionLocalOf {
    false
}

@Composable
fun CycloneConnectTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accessibilityPreferences: AccessibilityPreferences = AccessibilityPreferences(),
    content: @Composable () -> Unit
) {

    val baseColorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    val colorScheme = if (accessibilityPreferences.highContrast) {
        if (darkTheme) {
            baseColorScheme.copy(
                background = highContrastDarkBackground,
                onBackground = highContrastDarkOnBackground,
                surface = highContrastDarkSurface,
                onSurface = highContrastDarkOnSurface,
                surfaceVariant = highContrastDarkSurfaceVariant,
                onSurfaceVariant = highContrastDarkOnSurfaceVariant,
                primary = highContrastDarkPrimary,
                onPrimary = highContrastDarkOnPrimary,
                secondary = highContrastDarkSecondary,
                onSecondary = highContrastDarkOnSecondary,
                outline = highContrastDarkOutline,
                outlineVariant = highContrastDarkOutlineVariant,
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF000000),
                errorContainer = Color(0xFF690005),
                onErrorContainer = Color(0xFFFFDAD6),
                tertiaryContainer = Color(0xFF003D30),
                onTertiaryContainer = Color(0xFFC8FFE9)
            )
        } else {
            baseColorScheme.copy(
                background = highContrastLightBackground,
                onBackground = highContrastLightOnBackground,
                surface = highContrastLightSurface,
                onSurface = highContrastLightOnSurface,
                surfaceVariant = highContrastLightSurfaceVariant,
                onSurfaceVariant = highContrastLightOnSurfaceVariant,
                primary = highContrastLightPrimary,
                onPrimary = highContrastLightOnPrimary,
                secondary = highContrastLightSecondary,
                onSecondary = highContrastLightOnSecondary,
                outline = highContrastLightOutline,
                outlineVariant = highContrastLightOutlineVariant,
                error = Color(0xFF8C0009),
                onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002),
                tertiaryContainer = Color(0xFFB8F0DC),
                onTertiaryContainer = Color(0xFF002117)
            )
        }
    } else {
        baseColorScheme
    }


    val textScale = when (accessibilityPreferences.textSize) {
        "Large" -> 1.15f
        "Extra Large" -> 1.30f
        else -> 1f
    }

    CompositionLocalProvider(
        LocalReduceAnimations provides accessibilityPreferences.reduceAnimations,
        LocalHighContrast provides accessibilityPreferences.highContrast
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography.scaled(textScale),
            content = content
        )
    }
}