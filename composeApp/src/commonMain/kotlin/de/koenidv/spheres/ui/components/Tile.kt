package de.koenidv.spheres.ui.components

import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.theme.SansFontFamily

/** A big pixel button that sinks when pressed and stays a little lower while picked. */
@Composable
fun Tile(
    on: Boolean,
    fill: Color,
    shadow: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** One of several to pick from, rather than something to do. */
    isOption: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val sink = if (pressed) 4.dp else if (on) 2.dp else if (hovered) 1.dp else 0.dp
    Column(
        modifier = modifier
            .handCursor()
            .then(
                if (isOption) {
                    Modifier.selectable(
                        selected = on,
                        interactionSource = source,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = {
                            haptic()
                            onClick()
                        }
                    )
                } else {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                }
            )
            .padding(bottom = 4.dp)
            .offset(y = sink)
            .drawBehind {
                val s = 4.dp.toPx()
                val drop = s - sink.toPx()
                drawRect(shadow, Offset(s, size.height - s), Size(size.width - s * 2, s + drop))
                drawRect(shadow, Offset(0f, size.height - s * 2), Size(size.width, s + drop))
            }
            .pixelFill(PxClipShape, fill)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
fun TileLabel(text: String, color: Color) {
    FitText(
        text = text,
        style = TextStyle(
            fontFamily = SansFontFamily(),
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = color,
            textAlign = TextAlign.Center
        )
    )
}

/** Splits options over rows of up to [most], as evenly as possible, with the longer rows on top. */
fun <T> tileRows(options: List<T>, most: Int = 4): List<List<T>> {
    if (options.isEmpty()) return emptyList()
    val rows = (options.size + most - 1) / most
    val short = options.size / rows
    val longer = options.size % rows
    var from = 0
    return List(rows) { i ->
        val size = if (i < longer) short + 1 else short
        options.subList(from, from + size).also { from += size }
    }
}
