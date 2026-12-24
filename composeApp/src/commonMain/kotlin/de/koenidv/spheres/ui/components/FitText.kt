package de.koenidv.spheres.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/** Labels never shrink below this share of their size at the system's default text size. */
internal const val MIN_LABEL_SCALE = 0.8f

/**
 * A one-line label for buttons, tabs and titles. It follows the system text size like any other text,
 * but where that doesn't fit it shrinks instead of wrapping or being cut off. [style] needs a font size.
 */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val largest = style.fontSize
    val smallest = (largest.value * MIN_LABEL_SCALE / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp
    BasicText(
        text = text,
        modifier = modifier,
        style = LocalTextStyle.current.merge(style),
        maxLines = 1,
        softWrap = false,
        // Not Ellipsis: auto-size takes ellipsized text as fitting and wouldn't shrink it
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = largest, stepSize = 0.5.sp),
    )
}
