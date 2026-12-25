package de.koenidv.spheres.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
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
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = ((scrolled() - after.toPx()) / 24.dp.toPx()).coerceIn(0f, 1f) }
            .background(
                // Fades all the way down, and eases out so it doesn't end in a visible edge
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.95f),
                    0.25f to Color.White.copy(alpha = 0.86f),
                    0.5f to Color.White.copy(alpha = 0.62f),
                    0.75f to Color.White.copy(alpha = 0.26f),
                    0.9f to Color.White.copy(alpha = 0.07f),
                    1f to Color.White.copy(alpha = 0f)
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(32.dp)
    )
}
