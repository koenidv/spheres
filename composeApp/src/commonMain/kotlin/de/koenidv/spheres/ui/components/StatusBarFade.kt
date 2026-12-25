package de.koenidv.spheres.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Keeps the clock readable while content scrolls underneath. Put it on top of the content.
 * [scrolled] is in px, and nothing shows until it's past [after].
 */
@Composable
fun StatusBarFade(scrolled: () -> Int, after: Dp = 0.dp) {
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = ((scrolled() - after.toPx()) / 24.dp.toPx()).coerceIn(0f, 1f) }
    ) {
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Color.White.copy(alpha = SOLID)))
        Spacer(
            Modifier.fillMaxWidth().height(20.dp).background(
                // Eased, a straight fade ends in a visible edge
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = SOLID),
                    0.35f to Color.White.copy(alpha = 0.66f),
                    0.7f to Color.White.copy(alpha = 0.2f),
                    1f to Color.White.copy(alpha = 0f)
                )
            )
        )
    }
}

private const val SOLID = 0.94f
