
package com.example.cycloneconnect.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.cycloneconnect.R

// --------------------------------------------------
// APPLICATION FONT
// --------------------------------------------------

val AppFont = FontFamily(
    Font(
        R.font.atkinson_hyperlegible,
        FontWeight.Normal
    ),
    Font(
        R.font.atkinson_hyperlegible_bold,
        FontWeight.Bold
    ),
    Font(
        R.font.atkinson_hyperlegible_italic,
        FontWeight.Normal,
        FontStyle.Italic
    ),
    Font(
        R.font.atkinson_hyperlegible_bold_italic,
        FontWeight.Bold,
        FontStyle.Italic
    )
)

// --------------------------------------------------
// APPLICATION TYPOGRAPHY
// --------------------------------------------------

private val BaseTypography = Typography()

val Typography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = AppFont),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = AppFont),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = AppFont),

    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = AppFont),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = AppFont),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = AppFont),

    titleLarge = BaseTypography.titleLarge.copy(fontFamily = AppFont),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = AppFont),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = AppFont),

    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = AppFont),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = AppFont),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = AppFont),

    labelLarge = BaseTypography.labelLarge.copy(fontFamily = AppFont),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = AppFont),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = AppFont)
)
