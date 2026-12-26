package de.koenidv.spheres.ui.components

import de.koenidv.spheres.ui.theme.Ink
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class SteppedPolygonShape(
    val steps: Int = 3,
    val stepDp: Dp = 4.dp,
    val insetDp: Dp = 0.dp,
    val topOnly: Boolean = false
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val s = with(density) { stepDp.toPx() }
        val inset = with(density) { insetDp.toPx() }
        val r = steps * s
        val w = size.width
        val h = size.height

        fun l(v: Float) = v + inset
        fun rx(v: Float) = w - (v + inset)
        fun ry(v: Float) = h - (v + inset)

        val path = Path()

        path.moveTo(l(0f), l(r))
        for (k in 0 until steps) {
            path.lineTo(l(k * s), l(r - k * s))
            path.lineTo(l((k + 1) * s), l(r - k * s))
        }
        path.lineTo(l(r), l(0f))
        path.lineTo(rx(r), l(0f))

        for (k in 0 until steps) {
            path.lineTo(rx(r - k * s), l((k + 1) * s))
            path.lineTo(rx(r - (k + 1) * s), l((k + 1) * s))
        }

        if (topOnly) {
            path.lineTo(rx(0f), ry(0f))
            path.lineTo(l(0f), ry(0f))
            path.close()
            return Outline.Generic(path)
        }

        path.lineTo(rx(0f), ry(r))
        for (k in 0 until steps) {
            path.lineTo(rx((k + 1) * s), ry(r - k * s))
            path.lineTo(rx((k + 1) * s), ry(r - (k + 1) * s))
        }
        path.lineTo(rx(r), ry(0f))
        path.lineTo(l(r), ry(0f))

        for (k in 0 until steps) {
            path.lineTo(l(r - k * s), ry((k + 1) * s))
            path.lineTo(l(r - (k + 1) * s), ry((k + 1) * s))
        }
        path.close()

        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SteppedPolygonShape) return false
        return steps == other.steps &&
            stepDp == other.stepDp &&
            insetDp == other.insetDp &&
            topOnly == other.topOnly
    }

    override fun hashCode(): Int {
        var result = steps
        result = 31 * result + stepDp.hashCode()
        result = 31 * result + insetDp.hashCode()
        result = 31 * result + topOnly.hashCode()
        return result
    }
}

val PxClipShape = SteppedPolygonShape(steps = 1)
val PxClipInShape = SteppedPolygonShape(steps = 1, insetDp = 1.dp)
val PanelClipShape = SteppedPolygonShape(steps = 3)
val PanelClipInnerShape = SteppedPolygonShape(steps = 3, insetDp = 1.dp)
val PanelSelectedShape = SteppedPolygonShape(steps = 3, insetDp = 2.dp)
val SheetClipShape = SteppedPolygonShape(steps = 3, topOnly = true)

/**
 * Fills [shape] with [color], like `clip(shape).background(color)` but without clipping the content.
 * A clip along a stepped path makes Skia build a new mask for every element on every frame, which is
 * what scrolling lists spent most of their drawing time on. This only draws a few plain rectangles.
 */
fun Modifier.pixelFill(shape: SteppedPolygonShape, color: Color): Modifier = if (color.alpha == 0f) this else drawBehind {
    // The rectangles overlap, which would show in a see-through colour
    if (color.alpha < 1f) {
        drawOutline(shape.createOutline(size, layoutDirection, this), color)
        return@drawBehind
    }
    val s = shape.stepDp.toPx()
    val inset = shape.insetDp.toPx()
    for (k in 0..shape.steps) {
        val x = inset + k * s
        val y = inset + (shape.steps - k) * s
        val w = size.width - 2 * x
        val h = size.height - y - if (shape.topOnly) inset else y
        if (w > 0f && h > 0f) drawRect(color, Offset(x, y), Size(w, h))
    }
}

/**
 * A clickable [shape], filled with [fill]. Only the touch ripple needs the stepped corners clipped, so the
 * clip is only there while it shows (see [pixelFill]).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun Modifier.pixelClickable(
    shape: SteppedPolygonShape,
    fill: Color = Color.Transparent,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val tint = LocalRippleConfiguration.current?.color ?: Color.Unspecified
    val hover = if (tint.isSpecified) tint.copy(alpha = 0.12f) else Ink.copy(alpha = 0.045f)
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) touched = true
        else if (touched) {
            delay(600)
            touched = false
        }
    }
    return this
        .then(if (touched) Modifier.clip(shape) else Modifier)
        .pixelFill(shape, fill)
        .pixelFill(shape, if (hovered && enabled) hover else Color.Transparent)
        .handCursor(enabled)
        .combinedClickable(source, LocalIndication.current, enabled = enabled, role = role, onLongClick = onLongClick, onClick = onClick)
}
