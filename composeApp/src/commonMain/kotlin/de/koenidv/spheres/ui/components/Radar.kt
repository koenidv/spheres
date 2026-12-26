package de.koenidv.spheres.ui.components

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.window.PopupPositionProvider
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.mixColors
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.State
import de.koenidv.spheres.ui.theme.SansFontFamily
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.domain.AvatarConfig
import de.koenidv.spheres.domain.INTERVALS
import de.koenidv.spheres.domain.UNTRACKED_COLOR
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

private const val STEP = 4f
private const val GUTTER = 12f
private const val CELL_H = 84f
private const val LABEL_LINE = 16f
val RADAR_AVATAR_SIZE = 48.dp

// On a phone the avatars are as big as they fit. With more room they grow along, instead of ever longer rows
private const val WIDE_FROM = 500f
private const val WIDE_AVATAR = 60f
private const val WIDE_CELL_H = 104f
private const val WIDE_PER_ROW = 7

// On a desktop the circle stays as round as on a phone and there's just more of it to see. The faces are as big
// as they fit on one screen.
private const val DESKTOP_FROM = 860f
private const val DESKTOP_RADIUS = 1200f
private val DESKTOP_AVATARS = listOf(84f, 72f, 60f)

/** How far a ring may drop towards the sides. Beyond that it looks like a hill. */
private const val MAX_DROP = 100f
private const val ROW_OFFSET = 36f
private const val SPHERE_GAP = 20f
private const val MIN_BAND = 140f
private const val TOP_PAD = 20f
private const val BOTTOM_PAD = 140f
private const val ADD_ROW = 48f
private const val FILL_EXTRA = 4000f

private fun snap(n: Float): Float = round(n / STEP) * STEP

fun arcOffset(radius: Float, cx: Float, x: Float): Float {
    val b = floor((x - cx) / STEP)
    val dx = abs(b * STEP + STEP / 2f)
    val dy = radius - sqrt(max(0f, radius * radius - dx * dx))
    return snap(dy)
}

data class RadarCell(val x: Float, val y: Float, val index: Int, val ghost: Boolean)
data class BandLayout(val id: String, val arcTop: Float, val bottom: Float, val cells: List<RadarCell>)
data class RadarLayout(
    val width: Float,
    val height: Float,
    val cx: Float,
    val radius: Float,
    val cellW: Float,
    val cellH: Float,
    val avatar: Float,
    val bands: List<BandLayout>
) {
    val wide: Boolean get() = avatar >= WIDE_AVATAR
}

/**
 * [textScale] is the system text size, names and labels need more room with a larger one.
 * [curveWidth] is the width the rings are curved for, if this is only a part of it.
 */
fun layoutRadar(
    width: Float,
    counts: List<Int>,
    textScale: Float = 1f,
    curveWidth: Float = width,
    fitHeight: Float = 0f
): RadarLayout {
    if (width >= DESKTOP_FROM) return layoutDesktopRadar(width, counts, textScale, curveWidth, fitHeight)
    val extra = LABEL_LINE * (textScale - 1f).coerceAtLeast(0f)
    val wide = width >= WIDE_FROM
    val cellH = (if (wide) WIDE_CELL_H else CELL_H) + extra
    val rowOffset = ROW_OFFSET + extra
    val cx = floor(width / 2f)
    val radius = max(1.7f * curveWidth, (curveWidth * curveWidth / 4f + MAX_DROP * MAX_DROP) / (2f * MAX_DROP))
    val cellW = if (wide) floor((width - GUTTER * 2f) / WIDE_PER_ROW).coerceIn(84f, 112f)
    else min(84f, max(64f, floor((width - GUTTER * 2f) / 5f)))
    val kMax = max(0, floor((width / 2f - GUTTER - cellW / 2f) / cellW).toInt())
        .let { if (wide) min(it, WIDE_PER_ROW / 2) else it }
    val order = mutableListOf(0)
    for (k in 1..kMax) {
        order.add(k)
        order.add(-k)
    }
    val perRow = order.size
    val dip = order.map { k -> arcOffset(radius, cx, cx + k * cellW) }

    val out = mutableListOf<BandLayout>()
    var arcTop = TOP_PAD
    var lowest = TOP_PAD
    for (i in counts.indices) {
        // An empty ring has room to add someone
        val total = max(counts[i], 1)
        val rows = ceil(total.toFloat() / perRow).toInt()
        val cells = mutableListOf<RadarCell>()
        for (n in 0 until total) {
            val row = n / perRow
            val slot = n % perRow
            // An even last row would leave a hole on the left, so it moves half a cell over
            val inRow = min(perRow, total - row * perRow)
            val shift = if (inRow % 2 == 0) 0.5f else 0f
            val k = order[slot] - shift
            // As low as the next full cell further out, which keeps clear of the names above
            val low = if (shift == 0f) dip[slot] else arcOffset(radius, cx, cx + (abs(k) + shift) * cellW)
            cells.add(
                RadarCell(
                    x = cx + k * cellW,
                    y = arcTop + rowOffset + row * cellH + low,
                    index = n,
                    ghost = counts[i] == 0
                )
            )
        }
        val bottom = arcTop + rowOffset + rows * cellH
        lowest = max(lowest, cells.maxOfOrNull { it.y + cellH } ?: bottom)
        out.add(BandLayout(id = i.toString(), arcTop = arcTop, bottom = bottom, cells = cells))
        arcTop = snap(max(bottom + SPHERE_GAP, arcTop + MIN_BAND))
    }
    return RadarLayout(
        width = width,
        height = lowest + BOTTOM_PAD,
        cx = cx,
        radius = radius,
        cellW = cellW,
        cellH = cellH,
        avatar = if (wide) WIDE_AVATAR else RADAR_AVATAR_SIZE.value,
        bands = out
    )
}

private fun layoutDesktopRadar(
    width: Float,
    counts: List<Int>,
    textScale: Float,
    curveWidth: Float,
    fitHeight: Float
): RadarLayout {
    val extra = LABEL_LINE * (textScale - 1f).coerceAtLeast(0f)
    val rowOffset = ROW_OFFSET + extra
    val cx = floor(width / 2f)
    val radius = max(DESKTOP_RADIUS, curveWidth * 0.72f)

    fun build(avatar: Float, air: Float): RadarLayout {
        val cellW = avatar + 44f
        val cellH = avatar + 44f + extra
        val perRow = max(1, floor((width - 2 * GUTTER) / (cellW * 1.12f)).toInt())
        val bands = mutableListOf<BandLayout>()
        var arcTop = TOP_PAD
        var lowest = TOP_PAD
        for (i in counts.indices) {
            val total = max(counts[i], 1)
            val rows = ceil(total.toFloat() / perRow).toInt()
            val cells = mutableListOf<RadarCell>()
            for (row in 0 until rows) {
                // Every row about as long as the others, so nobody is left over
                val inRow = total / rows + if (row < total % rows) 1 else 0
                val gap = min(cellW * 1.4f, (width - 2 * GUTTER) / inRow)
                // From the middle outwards, whoever comes first is in the middle
                val places = (0 until inRow).map { (it - (inRow - 1) / 2f) * gap }.sortedBy { abs(it + 0.1f) }
                for (dx in places) {
                    cells.add(
                        RadarCell(
                            x = cx + dx,
                            y = arcTop + rowOffset + air / 2f + row * cellH + arcOffset(radius, cx, cx + dx),
                            index = cells.size,
                            ghost = counts[i] == 0
                        )
                    )
                }
            }
            val bottom = arcTop + rowOffset + rows * cellH + air
            lowest = max(lowest, cells.maxOf { it.y + cellH })
            bands.add(BandLayout(id = i.toString(), arcTop = arcTop, bottom = bottom, cells = cells))
            arcTop = snap(bottom + SPHERE_GAP)
        }
        return RadarLayout(
            width = width, height = lowest + BOTTOM_PAD, cx = cx, radius = radius,
            cellW = cellW, cellH = cellH, avatar = avatar, bands = bands
        )
    }

    // The bottom padding is mostly for the bar on phones
    fun left(layout: RadarLayout) = fitHeight - (layout.height - BOTTOM_PAD) - ADD_ROW - 28f
    val avatar = DESKTOP_AVATARS.firstOrNull { left(build(it, 0f)) >= 0f } ?: DESKTOP_AVATARS.last()
    val spare = left(build(avatar, 0f)).coerceAtLeast(0f)
    return build(avatar, if (counts.isEmpty()) 0f else (spare / counts.size).coerceAtMost(72f))
}

private class RadarMorph {
    var last: RadarLayout? = null
    var from: RadarLayout? = null
}

/** A flat piece of a pixel arc from [x0] to [x1], [y] below the top of the arc. All in dp. */
class ArcRun(val x0: Float, val x1: Float, val y: Float)

fun arcRuns(layout: RadarLayout): List<ArcRun> {
    val cx = layout.cx
    val b0 = floor(-cx / STEP).toInt()
    val b1 = ceil((layout.width - cx) / STEP).toInt()
    val runs = mutableListOf<ArcRun>()
    for (b in b0 until b1) {
        val x0 = max(0f, cx + b * STEP)
        val x1 = min(layout.width, cx + (b + 1) * STEP)
        val y = arcOffset(layout.radius, cx, cx + b * STEP + 1f) + 1f
        val last = runs.lastOrNull()
        if (last != null && last.y == y) runs[runs.lastIndex] = ArcRun(last.x0, x1, y) else runs.add(ArcRun(x0, x1, y))
    }
    return runs
}

/**
 * Fills a band from its arc at [top] down to [bottom] (in px) and draws the arc's line. Plain rectangles,
 * because one stepped path over the whole page is slow to fill.
 */
internal fun DrawScope.drawBand(runs: List<ArcRun>, top: Float, bottom: Float, fill: Color, line: Color) {
    if (runs.isEmpty()) return
    val stroke = 1.dp.toPx()
    val flat = round(top + runs.maxOf { it.y } * density)
    if (bottom > flat) drawRect(fill, Offset(0f, flat), Size(size.width, bottom - flat))
    var lastY = Float.NaN
    for (run in runs) {
        val x0 = round(run.x0 * density)
        val x1 = round(run.x1 * density)
        val y = round(top + run.y * density)
        if (flat > y) drawRect(fill, Offset(x0, y), Size(x1 - x0, flat - y))
        if (!lastY.isNaN()) drawRect(line, Offset(x0 - stroke / 2f, min(y, lastY) - stroke / 2f), Size(stroke, abs(y - lastY) + stroke))
        lastY = y
    }
    for (run in runs) {
        val x0 = round(run.x0 * density)
        drawRect(line, Offset(x0, round(top + run.y * density) - stroke / 2f), Size(round(run.x1 * density) - x0, stroke))
    }
}

/** A dashed pixel frame that starts and ends each side with a dash, leaving out [corner] at the corners. */
private fun DrawScope.drawDashedFrame(color: Color, stroke: Float, corner: Float = 0f) {
    fun dashes(length: Float, draw: (start: Float, length: Float) -> Unit) {
        val count = max(1, round((length / 4.dp.toPx() + 1f) / 2f).toInt())
        val dash = length / (count * 2 - 1)
        for (i in 0 until count) draw(corner + i * 2 * dash, dash)
    }
    dashes(size.width - corner * 2) { x, w ->
        drawRect(color, Offset(x, 0f), Size(w, stroke))
        drawRect(color, Offset(x, size.height - stroke), Size(w, stroke))
    }
    dashes(size.height - corner * 2) { y, h ->
        drawRect(color, Offset(0f, y), Size(stroke, h))
        drawRect(color, Offset(size.width - stroke, y), Size(stroke, h))
    }
}

/** A ring's name, just inside its line. Quiet, the people are what matters. */
@Composable
private fun RadarTag(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    val tint = remember(color) { mixColors(labelColors(color).fill, Ink, 0.82f) }
    val style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, color = tint)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text = label, style = style, maxLines = 1)
        if (count > 0) {
            Text(text = count.toString(), style = style.copy(fontWeight = FontWeight.Medium, color = tint.copy(alpha = 0.65f)), maxLines = 1)
        }
    }
}

enum class DueStatus {
    OVERDUE, SOON, OK
}

data class RadarPerson(
    val id: String,
    val name: String,
    /** Null for someone without a rhythm. */
    val intervalDays: Int?,
    val score: Int,
    val status: DueStatus,
    val avatar: AvatarConfig? = null,
    val photoUrl: String? = null,
)

data class RadarInterval(
    val days: Int,
    val label: String,
    val colorHex: String
)

val DEFAULT_RADAR_INTERVALS = INTERVALS.map { RadarInterval(it.days, it.label, it.color) }

/** Where people without a rhythm are, if they're on the radar at all. Days is 0, which no rhythm has. */
val UNTRACKED_RING = RadarInterval(0, "No rhythm", UNTRACKED_COLOR)

private fun statusLabel(status: DueStatus): String = when (status) {
    DueStatus.OVERDUE -> "Overdue"
    DueStatus.SOON -> "Due soon"
    DueStatus.OK -> "On track"
}

/**
 * Above what it belongs to, or below if there's no room. Never on top of it: that takes the mouse away from
 * what's underneath, which closes the popup, which gives the mouse back and opens it again.
 */
private class BesideAnchor(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val above = anchorBounds.top - gap - popupContentSize.height
        return IntOffset(
            x = (anchorBounds.center.x - popupContentSize.width / 2)
                .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y = if (above >= 0) above else anchorBounds.bottom + gap
        )
    }
}

/** What a mouse resting on someone gets to see. */
@Composable
internal fun HoverTooltip(name: String, detail: String) {
    if (LocalContextMenu.current.target != null) return
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    Popup(popupPositionProvider = remember(gap) { BesideAnchor(gap) }) {
        Column(
            modifier = Modifier
                .background(Ink)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = name,
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, color = Color.White),
                maxLines = 1
            )
            Text(
                text = detail,
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, color = Color.White.copy(alpha = 0.7f)),
                maxLines = 1
            )
        }
    }
}

// Pixel-stepped ring with notched corners, floating outside the avatar; opens a gap where the status badge sits
private fun DrawScope.drawSelectionRing(progress: Float, leaveBadgeRoom: Boolean) {
    val stroke = 2.dp.toPx()
    val gap = (3f + 5f * (1f - progress)).dp.toPx()
    val a = size.width
    val l = -(gap + stroke)
    val t = l
    val r = a + gap + stroke
    val b = r
    val ink = Ink.copy(alpha = progress.coerceIn(0f, 1f))
    val topEnd = if (leaveBadgeRoom) a - 18.dp.toPx() else r - stroke
    val rightStart = if (leaveBadgeRoom) 18.dp.toPx() else t + stroke
    drawRect(ink, Offset(l + stroke, t), Size(topEnd - (l + stroke), stroke))
    drawRect(ink, Offset(l + stroke, b - stroke), Size(r - stroke - (l + stroke), stroke))
    drawRect(ink, Offset(l, t + stroke), Size(stroke, b - stroke - (t + stroke)))
    drawRect(ink, Offset(r - stroke, rightStart), Size(stroke, b - stroke - rightStart))
}

fun firstName(name: String): String = name.trim().split("\\s+".toRegex()).firstOrNull() ?: name

@Composable
fun RadarBadge(status: DueStatus, bounce: State<Float>, modifier: Modifier = Modifier) {
    when (status) {
        DueStatus.OVERDUE -> {
            Canvas(
                modifier = modifier
                    .size(18.dp)
                    .graphicsLayer { translationY = bounce.value.dp.toPx() }
            ) {
                val step = size.width / 9f
                drawRect(Color.White, Offset(step, 0f), Size(7 * step, step))
                drawRect(Color.White, Offset(8 * step, step), Size(step, 7 * step))
                drawRect(Color.White, Offset(step, 8 * step), Size(7 * step, step))
                drawRect(Color.White, Offset(0f, step), Size(step, 7 * step))
                drawRect(Color(0xFFE36F73), Offset(step, step), Size(7 * step, 7 * step))
                drawRect(Color.White, Offset(4 * step, 2 * step), Size(step, 3 * step))
                drawRect(Color.White, Offset(4 * step, 6 * step), Size(step, step))
            }
        }
        DueStatus.SOON -> {
            Canvas(modifier = modifier.size(14.dp)) {
                val step = size.width / 7f
                drawRect(Color.White, Offset(2 * step, 0f), Size(3 * step, step))
                drawRect(Color.White, Offset(5 * step, step), Size(step, step))
                drawRect(Color.White, Offset(6 * step, 2 * step), Size(step, 3 * step))
                drawRect(Color.White, Offset(5 * step, 5 * step), Size(step, step))
                drawRect(Color.White, Offset(2 * step, 6 * step), Size(3 * step, step))
                drawRect(Color.White, Offset(step, 5 * step), Size(step, step))
                drawRect(Color.White, Offset(0f, 2 * step), Size(step, 3 * step))
                drawRect(Color.White, Offset(step, step), Size(step, step))
                drawRect(Color(0xFFF0A83C), Offset(2 * step, step), Size(3 * step, 5 * step))
                drawRect(Color(0xFFF0A83C), Offset(step, 2 * step), Size(5 * step, 3 * step))
            }
        }
        DueStatus.OK -> {}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Radar(
    people: List<RadarPerson>,
    onPersonClick: (String) -> Unit,
    onAddClick: (intervalDays: Int) -> Unit,
    modifier: Modifier = Modifier,
    minHeightDp: Float = 0f,
    intervals: List<RadarInterval> = DEFAULT_RADAR_INTERVALS,
    scrollOffsetDp: () -> Float = { 0f },
    viewportHeightDp: Float = Float.MAX_VALUE,
    animated: Boolean = true,
) {
    val selectedId = LocalSelectedPersonId.current
    val density = LocalDensity.current.density
    val scrollBucket by remember(scrollOffsetDp, viewportHeightDp) {
        derivedStateOf { (scrollOffsetDp() / CELL_H).toInt() }
    }
    val visTopDp = scrollBucket * CELL_H - 240f
    val visBottomDp = scrollBucket * CELL_H + viewportHeightDp + 240f

    val bandsWithPeople = remember(people, intervals) {
        val map = intervals.associateWith { interval ->
            people.filter { p ->
                val days = p.intervalDays
                if (days == null) interval.days == 0
                else interval.days > 0 && intervals.filter { it.days > 0 }.minByOrNull { abs(it.days - days) } == interval
            }.let { list ->
                if (interval.days == 0) list.sortedBy { it.name }
                else list.sortedWith(compareByDescending<RadarPerson> { 100 - it.score }.thenBy { it.name })
            }
        }
        val empty = map.values.all { it.isEmpty() }
        val shownIntervals = intervals.filter { i ->
            if (empty) i.days > 0 && intervals.filter { it.days > 0 }.indexOf(i) < 3 else (map[i]?.isNotEmpty() == true)
        }
        val list = shownIntervals.map { i -> Pair(i, map[i] ?: emptyList()) }
        val hidden = if (empty) emptyList() else intervals.filter { it.days > 0 && !shownIntervals.contains(it) }
        Pair(list, hidden)
    }

    val shownBands = bandsWithPeople.first
    val hiddenIntervals = bandsWithPeople.second

    // One bounce for all badges. It only moves their layers, and rests while something covers the radar.
    val bounce = remember { mutableFloatStateOf(0f) }
    val bouncing = animated && people.any { it.status == DueStatus.OVERDUE }
    LaunchedEffect(bouncing) {
        if (bouncing) {
            animate(
                initialValue = 0f,
                targetValue = -2f,
                animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse)
            ) { v, _ -> bounce.floatValue = v }
        }
    }
    var addRowDp by remember { mutableFloatStateOf(ADD_ROW) }

    val targetWidthDp = LocalRadarTargetWidth.current?.value
    val morph = remember { mutableFloatStateOf(1f) }
    val tracker = remember { RadarMorph() }

    BoxWithConstraints(
        modifier = modifier
    ) {
        val widthDp = maxWidth.value
        val layoutWidthDp = targetWidthDp?.takeIf { it > 0f } ?: widthDp
        val textScale = LocalDensity.current.fontScale
        val curveWidthDp = max(layoutWidthDp, LocalRadarFullWidth.current?.value ?: 0f)
        val layout = remember(layoutWidthDp, curveWidthDp, shownBands, textScale, minHeightDp) {
            if (layoutWidthDp > 0f) layoutRadar(layoutWidthDp, shownBands.map { it.second.size }, textScale, curveWidthDp, minHeightDp) else null
        }

        if (layout != null && targetWidthDp != null) {
            val prev = tracker.last
            if (prev != null && prev.width != layout.width && prev.bands.size == layout.bands.size) {
                tracker.from = prev
                morph.floatValue = 0f
            }
        }
        tracker.last = layout
        LaunchedEffect(layout?.width) {
            if (tracker.from != null) {
                animate(0f, 1f, animationSpec = spring(stiffness = 520f, dampingRatio = 0.96f)) { v, _ ->
                    morph.floatValue = v
                }
                tracker.from = null
            }
        }

        val minContentHeightDp = (layout?.height ?: 400f) + (if (hiddenIntervals.isNotEmpty()) addRowDp else 0f)
        val totalHeightDp = max(minHeightDp, minContentHeightDp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp.dp)
        ) {
            if (layout != null) {
                // Cells keep the target layout and glide from the previous one while the area resizes
                val shiftDp = (widthDp - layout.width) / 2f
                val arcLayout = remember(layout, widthDp) {
                    if (layout.width == widthDp) layout else layout.copy(width = widthDp, cx = floor(widthDp / 2f))
                }
                fun fromBand(si: Int): BandLayout? = tracker.from?.bands?.getOrNull(si)
                fun Density.arcTopPx(si: Int): Int {
                    val to = layout.bands[si].arcTop
                    val f = fromBand(si)?.arcTop ?: to
                    return (f + (to - f) * morph.floatValue).dp.roundToPx()
                }
                fun Density.cellOffset(si: Int, c: RadarCell): IntOffset {
                    val t = morph.floatValue
                    val nx = c.x - layout.cellW / 2f + shiftDp
                    val f = fromBand(si)?.cells?.getOrNull(c.index)
                    val from = tracker.from
                    return if (f == null || from == null) {
                        IntOffset(nx.dp.roundToPx(), c.y.dp.roundToPx())
                    } else {
                        val fx = f.x - from.cellW / 2f
                        IntOffset((fx + (nx - fx) * t).dp.roundToPx(), (f.y + (c.y - f.y) * t).dp.roundToPx())
                    }
                }

                val runs = remember(arcLayout) { arcRuns(arcLayout) }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dip = (runs.maxOfOrNull { it.y } ?: 0f).dp.toPx()
                    shownBands.forEachIndexed { si, (band, _) ->
                        val color = parseHexColor(band.colorHex)
                        // The next band covers everything below its own arc
                        val bottom = if (si < shownBands.lastIndex) arcTopPx(si + 1) + dip else size.height + FILL_EXTRA.dp.toPx()
                        drawBand(runs, arcTopPx(si).toFloat(), bottom, tintColor(color, if (band.days == 0) 11 else 20), color)
                    }
                }

                    shownBands.forEachIndexed { si, (band, personList) ->
                        val bl = layout.bands[si]
                        val color = parseHexColor(band.colorHex)

                        key(band.days) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    // Between the line and the first people
                                    .layout { measurable, constraints ->
                                        val tag = measurable.measure(constraints)
                                        layout(tag.width, tag.height) { tag.place(0, arcTopPx(si) + 7.dp.roundToPx()) }
                                    },
                                contentAlignment = Alignment.TopCenter
                            ) {
                                RadarTag(label = band.label, count = personList.size, color = color)
                            }

                            bl.cells.forEach { c ->
                                if (c.y + layout.cellH < visTopDp || c.y > visBottomDp) return@forEach
                                val person = if (c.ghost) null else personList.getOrNull(c.index)

                                key(person?.id ?: "ghost-${band.days}-${c.index}") {
                                    if (person == null) {
                                        val interactionSource = remember { MutableInteractionSource() }
                                        val isPressed by interactionSource.collectIsPressedAsState()
                                        val pressOffset = if (isPressed) 2.dp else 0.dp

                                        Box(
                                            modifier = Modifier
                                                .offset { cellOffset(si, c) }
                                                .size(layout.cellW.dp, layout.cellH.dp)
                                                .handCursor().clickable(
                                                    interactionSource = interactionSource,
                                                    indication = null,
                                                    onClick = { onAddClick(band.days) }
                                                )
                                                .padding(top = 2.dp),
                                            contentAlignment = Alignment.TopCenter
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(layout.avatar.dp)
                                                        .offset(y = pressOffset)
                                                        .background(Color.White.copy(alpha = if (isPressed) 0.8f else 0.5f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                                        drawDashedFrame(color, 2.dp.toPx())
                                                    }
                                                    PixelIcon(name = IconName.PLUS, size = 24.dp, tint = color)
                                                }
                                                Text(
                                                    text = "Add",
                                                    style = TextStyle(
                                                        fontFamily = SansFontFamily(),
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        color = Ink.copy(alpha = 0.4f)
                                                    ),
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        val hoverSource = remember(person.id) { MutableInteractionSource() }
                                        val hovered by hoverSource.collectIsHoveredAsState()

                                        Box(
                                            modifier = Modifier
                                                .offset { cellOffset(si, c) }
                                                .size(layout.cellW.dp, layout.cellH.dp)
                                                .hoverable(hoverSource)
                                                .pointerHoverIcon(PointerIcon.Hand)
                                                .contextMenu(MenuSubject.OfPerson(person.id), avatarSize = layout.avatar.dp)
                                                .pointerInput(person.id) { detectTapGestures { onPersonClick(person.id) } }
                                                .padding(top = 2.dp),
                                            contentAlignment = Alignment.TopCenter
                                        ) {
                                            RadarPersonContent(
                                                person = person,
                                                band = band,
                                                avatarSize = layout.avatar.dp,
                                                labelSize = if (layout.wide) 14.sp else 12.sp,
                                                hovered = hovered,
                                                selected = person.id == selectedId,
                                                dimmed = selectedId != null && person.id != selectedId,
                                                bounce = bounce
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hiddenIntervals.isNotEmpty()) {
                        val contentBottom = layout.height - BOTTOM_PAD
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = (contentBottom + 8f).dp)
                                .onSizeChanged { addRowDp = it.height / density + 12f }
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            hiddenIntervals.forEach { interval ->
                                val color = parseHexColor(interval.colorHex)
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .pixelClickable(PxClipShape, tintColor(color, 12)) { onAddClick(interval.days) }
                                        .drawBehind { drawDashedFrame(color, 2.dp.toPx(), corner = 4.dp.toPx()) }
                                        .padding(start = 12.dp, end = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PixelIcon(name = IconName.PLUS, size = 16.dp, tint = color)
                                    Text(
                                        text = interval.label,
                                        style = TextStyle(
                                            fontFamily = SansFontFamily(),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                            color = Ink
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

/** Everything inside a person's cell. Its own function so that scrolling skips the people already on screen. */
@Composable
private fun RadarPersonContent(
    person: RadarPerson,
    band: RadarInterval,
    avatarSize: Dp,
    labelSize: TextUnit,
    hovered: Boolean,
    selected: Boolean,
    dimmed: Boolean,
    bounce: State<Float>,
) {
    if (hovered) {
        HoverTooltip(
            name = person.name,
            detail = if (person.intervalDays == null) "No rhythm" else "${statusLabel(person.status)} · ${band.label}"
        )
    }
    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.7f),
        label = "RadarSelection"
    )
    val dim by animateFloatAsState(
        targetValue = if (dimmed) 0.55f else 1f,
        animationSpec = tween(220),
        label = "RadarDim"
    )
    Column(
        modifier = Modifier.graphicsLayer { alpha = dim },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .drawBehind {
                    if (selection > 0.01f) {
                        drawSelectionRing(progress = selection, leaveBadgeRoom = person.status != DueStatus.OK)
                    }
                }
        ) {
            AvatarRender(
                name = person.name,
                colorHex = band.colorHex,
                config = person.avatar,
                photoUrl = person.photoUrl,
                size = avatarSize
            )
            if (person.status != DueStatus.OK) {
                RadarBadge(
                    status = person.status,
                    bounce = bounce,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp)
                )
            }
        }

        if (person.intervalDays != null) {
            Box(modifier = Modifier.padding(top = 4.dp)) {
                HealthBar(score = person.score)
            }
        }

        Text(
            text = firstName(person.name),
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.SemiBold,
                fontSize = labelSize,
                lineHeight = labelSize * 4f / 3f,
                color = Ink
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
        )
    }
}

private val SKELETON_BANDS = listOf(Color(0xFFF6F6F6), Color(0xFFF0F0F0), Color(0xFFEAEAEA))

@Composable
fun RadarSkeleton(modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val widthDp = maxWidth.value
        val viewportHeightDp = maxHeight.value
        val textScale = LocalDensity.current.fontScale
        val curveWidthDp = max(widthDp, LocalRadarFullWidth.current?.value ?: 0f)
        val layout = remember(widthDp, curveWidthDp, textScale) {
            if (widthDp > 0f) layoutRadar(widthDp, listOf(2, 4, 3), textScale, curveWidthDp) else null
        }

        if (layout != null) {
            val totalHeightDp = max(viewportHeightDp, layout.height)
            val runs = remember(layout) { arcRuns(layout) }
            Canvas(modifier = Modifier.fillMaxWidth().height(totalHeightDp.dp)) {
                layout.bands.forEachIndexed { i, b ->
                    drawBand(runs, b.arcTop.dp.toPx(), size.height, SKELETON_BANDS[i % SKELETON_BANDS.size], Color(0xFFE0E0E0))
                }
            }

            layout.bands.forEach { b ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (b.arcTop + 9f).dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp, 12.dp)
                            .pixelFill(PxClipShape, Color(0xFFE4E4E4))
                    )
                }

                b.cells.filter { !it.ghost }.forEach { c ->
                    Column(
                        modifier = Modifier
                            .offset(x = (c.x - layout.cellW / 2f).dp, y = c.y.dp)
                            .width(layout.cellW.dp)
                            .padding(top = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(layout.avatar.dp)
                                .pixelFill(PxClipShape, Color(0xFFE4E4E4))
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(40.dp, 12.dp)
                                .background(Color(0xFFE9E9E9))
                        )
                    }
                }
            }
        }
    }
}
