package de.koenidv.spheres.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.domain.AvatarConfig
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.parseHexColor
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sqrt

private const val PIXEL = 4f
private val Glide = spring<Offset>(stiffness = 520f, dampingRatio = 0.96f)

/**
 * The radar on anything bigger than a phone: real rings around yourself, cropped by the edges. If there are more people than fit, it can
 * be moved like a map.
 *
 * [header] is what lies on top of it, in dp. [headerHeight] is where the radar starts if it has to be moved around.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RingRadar(
    people: List<RadarPerson>,
    intervals: List<RadarInterval>,
    myName: String,
    myAvatar: AvatarConfig?,
    header: List<RingArea>,
    headerHeight: Float,
    onPersonClick: (String) -> Unit,
    onAddClick: (intervalDays: Int) -> Unit,
    onMeClick: () -> Unit,
    onScrollable: (Boolean) -> Unit,
    drag: PersonDrag,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val selectedId = LocalSelectedPersonId.current
    val (bands, hidden) = remember(people, intervals) { radarBands(people, intervals) }
    val bounce = rememberBadgeBounce(animated && people.any { it.status == DueStatus.OVERDUE })
    val density = LocalDensity.current
    var addSize by remember(hidden.isEmpty()) { mutableStateOf(if (hidden.isEmpty()) IntSize.Zero else null) }

    // What a tablet has at the bottom. The rings go on behind it, but nobody is there.
    val inset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val height = (maxHeight - inset).value
        // Already the width it's going to have while something opens beside it
        val width = LocalRadarTargetWidth.current?.value?.takeIf { it > 0f } ?: maxWidth.value
        val add = addSize
        val layout = remember(width, height, bands, header, headerHeight, add, density) {
            if (add == null) return@remember null
            val addW = add.width / density.density + 16f
            val addH = add.height / density.density
            fun addArea(w: Float, h: Float) =
                if (add == IntSize.Zero) emptyList() else listOf(RingArea((w - addW) / 2f, h - addH - 8f, (w + addW) / 2f, h))
            layoutRings(
                width = width,
                height = height,
                counts = bands.map { it.second.size },
                tagWidths = bands.map { (band, list) -> ((band.label.length + list.size.toString().length) * 7f + 8f) * density.fontScale },
                textScale = density.fontScale,
                blocked = header + addArea(width, height),
                scrollHeight = height - headerHeight,
                scrollBlocked = ::addArea
            )
        }

        if (layout != null) {
            val scrollable = layout.width != width || layout.height != height
            LaunchedEffect(scrollable) { onScrollable(scrollable) }
            val top = if (scrollable) headerHeight else 0f
            val maxPan = Offset(max(0f, (layout.width - width) / 2f), max(0f, (layout.height - (height - top)) / 2f))
            val pan = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
            val scope = rememberCoroutineScope()
            fun Offset.inside() = Offset(x.coerceIn(-maxPan.x, maxPan.x), y.coerceIn(-maxPan.y, maxPan.y))
            val move by rememberUpdatedState { by: Offset ->
                scope.launch { pan.snapTo((pan.value + by / density.density).inside()) }
                Unit
            }

            // Whoever is open stays in view
            LaunchedEffect(layout, selectedId) {
                val spot = bands.indices.firstNotNullOfOrNull { b ->
                    bands[b].second.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 }?.let { layout.bands[b].spots[it] }
                }
                var to = pan.value.inside()
                if (spot != null) {
                    val roomX = ((width - layout.cellW) / 2f - 16f).coerceAtLeast(0f)
                    val roomY = ((height - top - layout.cellH) / 2f - 16f).coerceAtLeast(0f)
                    to = Offset(to.x.coerceIn(-roomX - spot.x, roomX - spot.x), to.y.coerceIn(-roomY - spot.y, roomY - spot.y)).inside()
                }
                if (to != pan.value) pan.animateTo(to, Glide)
            }

            val middleY = animateFloatAsState(top + (height - top) / 2f, spring(stiffness = 520f, dampingRatio = 0.96f), label = "RingMiddle")
            val radii = bands.mapIndexed { i, (band, _) ->
                key(band.days) {
                    // The last ring often has no edge. It's drawn once it has one.
                    animateFloatAsState(
                        layout.bands[i].outer ?: 0f,
                        spring(stiffness = 520f, dampingRatio = 0.96f),
                        label = "RingRadius"
                    )
                }
            }

            /** Puts something in the middle of [spot], which is measured from the middle of the rings. */
            @Composable
            fun Modifier.at(spot: RingSpot): Modifier {
                val shown = animateOffsetAsState(Offset(spot.x, spot.y), Glide, label = "RingSpot")
                return layout { measurable, constraints ->
                    val placeable = measurable.measure(Constraints())
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val x = constraints.maxWidth / 2f + (shown.value.x + pan.value.x).dp.toPx()
                        val y = (middleY.value + shown.value.y + pan.value.y).dp.toPx()
                        placeable.place(round(x - placeable.width / 2f).toInt(), round(y - placeable.height / 2f).toInt())
                    }
                }
            }

            val area = remember { arrayOfNulls<LayoutCoordinates>(1) }
            SideEffect {
                drag.ringAt = { at ->
                    area[0]?.takeIf { it.isAttached }?.let { box ->
                        val local = box.windowToLocal(at) / density.density
                        val fromMiddle = local - Offset(box.size.width / density.density / 2f, middleY.value) - pan.value
                        ringAt(layout, fromMiddle.x, fromMiddle.y)?.let { bands.getOrNull(it)?.first?.days }
                    }
                }
            }
            if (scrollable) ScrollWhileDragging(drag) { pointer, seconds ->
                val at = (area[0]?.takeIf { it.isAttached } ?: return@ScrollWhileDragging).windowToLocal(pointer) / density.density
                val pull = Offset(edgePull(at.x, 0f, width, 64f), edgePull(at.y, top, height, 64f))
                if (pull != Offset.Zero) pan.snapTo((pan.value - pull * 600f * seconds).inside())
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { area[0] = it }
                    .then(
                        if (!scrollable) Modifier else Modifier
                            .trackpadGestures(onPan = { move(it) }, onZoom = { _, _ -> })
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    // A mouse moves the person it's on, fingers have to hold them first
                                    if (drag.mouseOnPerson) return@awaitEachGesture
                                    var over = Offset.Zero
                                    val first = awaitTouchSlopOrCancellation(down.id) { change, by ->
                                        change.consume()
                                        over = by
                                    } ?: return@awaitEachGesture
                                    move(over)
                                    drag(first.id) {
                                        move(it.positionChange())
                                        it.consume()
                                    }
                                }
                            }
                    )
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val middle = Offset(
                        round(size.width / 2f + pan.value.x.dp.toPx()),
                        round((middleY.value + pan.value.y).dp.toPx())
                    )
                    val edge = layout.bands.lastOrNull()?.outer
                    if (edge == null && bands.isNotEmpty()) {
                        drawRect(bandFill(bands.last().first, drag))
                    } else {
                        // Nobody is out there, but it goes on
                        val corner = hypot(layout.width, layout.height) / 2f
                        val first = edge ?: layout.step
                        val more = floor((corner - first) / layout.step).toInt()
                        for (k in more downTo 1) drawPixelCircle(middle, first + k * layout.step, Color.White, Color(0xFFEDEDED))
                    }
                    for (i in bands.indices.reversed()) {
                        if (layout.bands[i].outer == null) continue
                        drawPixelCircle(middle, radii[i].value, bandFill(bands[i].first, drag), parseHexColor(bands[i].first.colorHex))
                    }
                }

                bands.forEachIndexed { i, (band, list) ->
                    val ring = layout.bands[i]
                    val color = parseHexColor(band.colorHex)
                    if (ring.tag != null) key("tag-${band.days}") {
                        Box(Modifier.at(ring.tag)) { RadarTag(label = band.label, count = list.size, color = color) }
                    }
                    if (list.isEmpty()) key("add-${band.days}") {
                        Box(Modifier.at(ring.spots.first())) {
                            AddPersonCell(
                                color = color,
                                width = layout.cellW.dp,
                                height = layout.cellH.dp,
                                avatar = layout.avatar.dp,
                                onClick = { onAddClick(band.days) }
                            )
                        }
                    }
                    list.forEachIndexed { n, person ->
                        key(person.id) {
                            val hoverSource = remember { MutableInteractionSource() }
                            val hovered by hoverSource.collectIsHoveredAsState()
                            Box(Modifier.at(ring.spots[n])) {
                                Box(
                                    modifier = Modifier
                                        .size(layout.cellW.dp, layout.cellH.dp)
                                        .hoverable(hoverSource)
                                        .handCursor()
                                        .contextMenu(MenuSubject.OfPerson(person.id), avatarSize = layout.avatar.dp, source = DragSource(drag, person.id, band.days))
                                        .leavesTrace(drag, person.id)
                                        .pointerInput(person.id) { detectTapGestures { onPersonClick(person.id) } }
                                        .padding(top = 2.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    RadarPersonContent(
                                        person = person,
                                        band = band,
                                        avatarSize = layout.avatar.dp,
                                        labelSize = 14.sp,
                                        hovered = hovered && drag.personId == null,
                                        selected = person.id == selectedId,
                                        dimmed = selectedId != null && person.id != selectedId,
                                        bounce = bounce
                                    )
                                }
                            }
                        }
                    }
                }

                Box(Modifier.at(RingSpot(0f, 0f))) {
                    Box(
                        modifier = Modifier
                            .semantics { contentDescription = strings.changeYourLook }
                            .handCursor()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = onMeClick
                            )
                    ) {
                        PixelAvatar(name = myName, colorHex = "#9d7ce7", size = RING_ME.dp, config = myAvatar)
                    }
                }
            }
        }

        if (hidden.isNotEmpty()) {
            FlowRow(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = inset)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .onSizeChanged { addSize = IntSize(it.width, it.height + with(density) { 16.dp.roundToPx() }) },
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hidden.forEach { interval -> AddRhythmChip(interval, drag) { onAddClick(interval.days) } }
            }
        }
    }
}

/** Phones have the rings on top of each other, everything bigger has real ones. Unless it's flat, like a phone on its side. */
@Composable
fun showsRings(height: Dp): Boolean = !LocalWindowClass.current.isCompact && height >= 520.dp

/** Three quiet rings while the people are loading. */
@Composable
fun RingSkeleton(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val layout = remember(maxWidth, maxHeight) {
            layoutRings(maxWidth.value, maxHeight.value, listOf(2, 3, 5), List(3) { 56f }, blocked = listOf(RingArea(0f, 0f, 480f, 170f)))
        }
        Canvas(Modifier.fillMaxSize()) {
            val middle = Offset(round(size.width / 2f), round(size.height / 2f))
            if (layout.bands.last().outer == null) drawRect(SkeletonFills.last())
            layout.bands.forEachIndexed { i, _ ->
                val at = layout.bands.lastIndex - i
                layout.bands[at].outer?.let { drawPixelCircle(middle, it, SkeletonFills[at], Color(0xFFE0E0E0)) }
            }
        }
        for (spot in layout.bands.flatMap { it.spots } + RingSpot(0f, 0f)) {
            Box(Modifier.offset(spot.x.dp, spot.y.dp).size(layout.avatar.dp).pixelFill(PxClipShape, Color(0xFFE4E4E4)))
        }
    }
}

private val SkeletonFills = listOf(Color(0xFFEFEFEF), Color(0xFFF3F3F3), Color(0xFFF8F8F8))

/** A circle of big pixels around [middle] (in px) with a thin line around it. Only rectangles, which are quick to fill. */
internal fun DrawScope.drawPixelCircle(middle: Offset, radius: Float, fill: Color, line: Color) {
    val pixel = round(PIXEL * density).coerceAtLeast(1f)
    val stroke = round(density).coerceAtLeast(1f)
    val r = radius * density / pixel
    val rows = r.toInt()
    // Rows of the same width are drawn as one
    val parts = mutableListOf<Pair<Offset, Size>>()
    fun half(row: Int): Float {
        val y = row + 0.5f
        return if (y >= r) 0f else round(sqrt(r * r - y * y)) * pixel
    }
    var from = 0
    for (row in 1..rows + 1) {
        val w = half(from)
        if (row <= rows && half(row) == w) continue
        if (w > 0f) {
            if (from == 0) {
                parts.add(Offset(middle.x - w, middle.y - row * pixel) to Size(w * 2, row * 2 * pixel))
            } else {
                val size = Size(w * 2, (row - from) * pixel)
                parts.add(Offset(middle.x - w, middle.y - row * pixel) to size)
                parts.add(Offset(middle.x - w, middle.y + from * pixel) to size)
            }
        }
        from = row
    }
    for ((at, size) in parts) {
        drawRect(line, at - Offset(stroke, stroke), Size(size.width + stroke * 2, size.height + stroke * 2))
    }
    for ((at, size) in parts) drawRect(fill, at, size)
}
