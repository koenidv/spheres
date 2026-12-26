package de.koenidv.spheres.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.ui.components.PanelClipShape
import de.koenidv.spheres.ui.components.arcRuns
import de.koenidv.spheres.ui.components.drawBand
import de.koenidv.spheres.ui.components.layoutRadar
import de.koenidv.spheres.ui.theme.tintColor

/** A little stage made of radar rings, for whoever a sheet is about. */
@Composable
internal fun Scene(accent: Color, height: Dp = 176.dp, content: @Composable BoxWithConstraintsScope.() -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(PanelClipShape)
            .background(tintColor(accent, 14)),
        contentAlignment = Alignment.BottomCenter
    ) {
        val width = maxWidth.value
        val runs = remember(width) { arcRuns(layoutRadar(width, emptyList())) }
        Canvas(Modifier.fillMaxSize()) {
            drawBand(runs, 34.dp.toPx(), size.height, tintColor(accent, 24), tintColor(accent, 55))
            drawBand(runs, 92.dp.toPx(), size.height, tintColor(accent, 38), tintColor(accent, 75))
        }
        content()
    }
}
