package com.example.cycloneconnect.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

// A grey bar exactly as tall as one line of `style`, so it follows font scaling.
@Composable
fun SkeletonLine(
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    Text(
        text = " ",
        style = style,
        modifier = modifier
            .padding(vertical = 1.dp)
            .background(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                RoundedCornerShape(6.dp)
            )
            .clearAndSetSemantics { }
    )
}

// Mirrors the article card in RegionalNewsScreen.
@Composable
fun NewsSkeletonCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = highContrastCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column {
                SkeletonLine(MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth())
                SkeletonLine(MaterialTheme.typography.titleMedium, Modifier.fillMaxWidth(0.7f))
            }
            SkeletonLine(MaterialTheme.typography.labelMedium, Modifier.fillMaxWidth(0.3f))
            SkeletonLine(MaterialTheme.typography.bodySmall, Modifier.fillMaxWidth(0.45f))
            SkeletonLine(MaterialTheme.typography.labelMedium, Modifier.fillMaxWidth(0.5f))
        }
    }
}
