package de.koenidv.spheres.ui.components

import de.koenidv.spheres.platform.PlatformBackOverKeyboard
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import de.koenidv.spheres.platform.PlatformPredictiveBackHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/** Moves quickly at first, then resists, so a preview never looks like a finished back. */
val PredictiveBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** False while a screen is only previewed by a back gesture or on its way out. */
val LocalScreenActive = compositionLocalOf { true }

/**
 * Handles back for an overlay and returns the eased gesture progress (0..1). A cancelled gesture
 * settles back to 0; a committed one keeps its value so the exit animation continues from there.
 */
@Composable
fun rememberPredictiveBack(
    enabled: Boolean,
    /** Goes back even while the keyboard is open, instead of only closing that. */
    overKeyboard: Boolean = false,
    /** Whether what moves with the gesture is still there after [onBack], and has to return to its place. */
    stays: () -> Boolean = { false },
    onBack: () -> Unit
): State<Float> {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(enabled) {
        if (enabled) progress.snapTo(0f)
    }

    PlatformPredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.conflate().collect { progress.snapTo(PredictiveBackEasing.transform(it)) }
        } catch (e: CancellationException) {
            scope.launch { progress.animateTo(0f, spring(stiffness = 550f, dampingRatio = 1f)) }
            throw e
        }
        val moveBack = stays()
        onBack()
        if (moveBack) scope.launch { progress.animateTo(0f, spring(stiffness = 550f, dampingRatio = 1f)) }
    }
    PlatformBackOverKeyboard(enabled = enabled && overKeyboard, onBack = onBack)

    return progress.asState()
}

/** Shrinks a floating overlay a little while it is being dismissed by a back gesture. */
fun Modifier.predictiveBackShrink(
    progress: State<Float>,
    origin: TransformOrigin = TransformOrigin.Center
): Modifier = graphicsLayer {
    val scale = 1f - 0.1f * progress.value
    scaleX = scale
    scaleY = scale
    alpha = 1f - 0.2f * progress.value
    transformOrigin = origin
}

/** Lets a scrim thin out along with the overlay above it. */
fun Modifier.predictiveBackScrim(progress: State<Float>): Modifier = graphicsLayer {
    alpha = 1f - 0.3f * progress.value
}
