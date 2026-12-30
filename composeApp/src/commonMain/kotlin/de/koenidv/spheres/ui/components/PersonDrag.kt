package de.koenidv.spheres.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.SansFontFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Moves people on the radar from one rhythm to another. Everything is measured in the window, in px. */
@Stable
class PersonDrag(private val scope: CoroutineScope, private val onDrop: (personId: String, days: Int) -> Unit) {
    /** Who is being moved. Also while they fly to where they belong after letting go. */
    var personId by mutableStateOf<String?>(null)
        private set
    var dragging by mutableStateOf(false)
        private set

    /** The days of the ring they came from. */
    var from by mutableStateOf(0)
        private set

    /** The days of the ring they'd end up in. Null if nothing would change. */
    var target by mutableStateOf<Int?>(null)
        private set
    var pointer = Offset.Zero
        private set

    /** The middle of the picture that's moved. */
    var center by mutableStateOf(Offset.Zero)
        private set

    var pictureSize by mutableStateOf(RADAR_AVATAR_SIZE)
        private set

    /** A mouse is down on someone, so it won't move the whole radar. */
    var mouseOnPerson = false

    /** Which ring is at a place in the window, set by the radar that's shown. */
    var ringAt: (Offset) -> Int? = { null }

    /** The rhythms nobody has yet. They lie on top of the rings. */
    val chips = mutableMapOf<Int, LayoutCoordinates>()
    private val cells = mutableMapOf<String, Pair<LayoutCoordinates, Float>>()
    private var grip = Offset.Zero
    private var settling: Job? = null

    /** [pictureY] is how far the middle of the picture is below the top of the cell. */
    fun placed(id: String, cell: LayoutCoordinates, pictureY: Float) {
        cells[id] = cell to pictureY
    }

    private fun pictureOf(id: String): Offset? = cells[id]?.takeIf { it.first.isAttached }
        ?.let { (cell, y) -> cell.localToWindow(Offset(cell.size.width / 2f, y)) }

    fun start(id: String, days: Int, picture: Dp, at: Offset) {
        settling?.cancel()
        grip = (pictureOf(id) ?: at) - at
        personId = id
        from = days
        pictureSize = picture
        dragging = true
        move(at)
    }

    fun move(to: Offset) {
        // The button can still be down after Esc
        if (!dragging) return
        pointer = to
        center = to + grip
        update()
    }

    /** Looks again at what's under the pointer, as the radar may have moved below it. */
    fun update() {
        if (!dragging) return
        val chip = chips.entries.firstOrNull { it.value.isAttached && it.value.boundsInWindow().contains(pointer) }?.key
        target = (chip ?: ringAt(pointer)).takeIf { it != from }
    }

    fun end(drop: Boolean) {
        val id = personId ?: return
        if (!dragging) return
        dragging = false
        if (!drop) target = null
        target?.let { onDrop(id, it) }
        settling = scope.launch {
            // By then the radar has its new layout
            repeat(3) { withFrameNanos { } }
            pictureOf(id)?.let { home ->
                Animatable(center, Offset.VectorConverter).animateTo(home, spring(stiffness = 520f, dampingRatio = 0.86f)) { center = value }
            }
            personId = null
            target = null
        }
    }
}

/** Someone who can be moved with [drag], and the ring they're in. */
class DragSource(val drag: PersonDrag, val personId: String, val days: Int)

@Composable
fun rememberPersonDrag(onDrop: (personId: String, days: Int) -> Unit): PersonDrag {
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(onDrop)
    return remember(scope) { PersonDrag(scope) { id, days -> current(id, days) } }
}

/** What stays behind while someone is moved. */
internal fun Modifier.leavesTrace(drag: PersonDrag, personId: String): Modifier =
    graphicsLayer { alpha = if (drag.personId == personId) 0.25f else 1f }

/** How fast to scroll for something held at [at], from -1 to 1. Only close to an edge. */
fun edgePull(at: Float, start: Float, end: Float, zone: Float): Float = when {
    zone <= 0f || end - start < zone * 2 -> 0f
    at < start + zone -> -((start + zone - at) / zone).coerceAtMost(1f)
    at > end - zone -> ((at - end + zone) / zone).coerceAtMost(1f)
    else -> 0f
}

/** Calls [scroll] with the pointer and the seconds since the last frame, for as long as someone is moved. */
@Composable
internal fun ScrollWhileDragging(drag: PersonDrag, scroll: suspend Density.(pointer: Offset, seconds: Float) -> Unit) {
    val current by rememberUpdatedState(scroll)
    val density = LocalDensity.current
    LaunchedEffect(drag.dragging) {
        if (!drag.dragging) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            density.current(drag.pointer, ((now - last) / 1e9f).coerceAtMost(0.05f))
            drag.update()
            last = now
        }
    }
}

/** The picture of who is moved, with the name of the rhythm they'd get. Goes on top of the radar. */
@Composable
internal fun DraggedPerson(drag: PersonDrag, people: List<RadarPerson>, intervals: List<RadarInterval>) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) {
        val person = people.firstOrNull { it.id == drag.personId } ?: return@Box
        val ring = intervals.firstOrNull { it.days == (drag.target ?: drag.from) }
        val lift by animateFloatAsState(if (drag.dragging) 1.12f else 1f, spring(stiffness = 580f, dampingRatio = 0.7f), label = "DragLift")

        @Composable
        fun Centered(above: Dp, content: @Composable () -> Unit) = Box(
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints())
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val at = drag.center - origin
                    var x = (at.x - placeable.width / 2f).roundToInt()
                    // The name can always be read
                    if (above > 0.dp) x = x.coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                    val y = if (above > 0.dp) at.y - above.toPx() - placeable.height else at.y - placeable.height / 2f
                    placeable.place(x, y.roundToInt())
                }
            }
        ) { content() }

        val size = drag.pictureSize
        Centered(0.dp) {
            Box(Modifier.graphicsLayer { scaleX = lift; scaleY = lift }) {
                AvatarRender(name = person.name, colorHex = ring?.colorHex ?: UNTRACKED_RING.colorHex, config = person.avatar, photoUrl = person.photoUrl, size = size)
            }
        }
        if (drag.dragging && drag.target != null && ring != null) Centered(size / 2 + 12.dp) {
            Box(Modifier.background(Ink).padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = ring.label,
                    style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, color = Color.White),
                    maxLines = 1
                )
            }
        }
    }
}
