package com.example.cycloneconnect.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme

@Composable
fun highContrastCardBorder(): BorderStroke? {
    return if (LocalHighContrast.current) {
        BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline
        )
    } else {
        null
    }
}

@Composable
fun Modifier.highContrastBorder(
    shape: Shape = RoundedCornerShape(12.dp)
): Modifier {
    return if (LocalHighContrast.current) {
        this.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline,
            shape = shape
        )
    } else {
        this
    }
}
