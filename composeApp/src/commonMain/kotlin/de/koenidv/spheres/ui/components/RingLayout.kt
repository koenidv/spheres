package de.koenidv.spheres.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Where the names of the rings and people can't be, in dp from the top left. */
data class RingArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun overlaps(o: RingArea) = left < o.right && o.left < right && top < o.bottom && o.top < bottom
}

/** A place on the radar. Measured from the middle, so that it stays put when the space around it changes. */
data class RingSpot(val x: Float, val y: Float)

/** [outer] is null for the last ring if it fills everything that's left. */
data class RingBand(val outer: Float?, val tag: RingSpot?, val spots: List<RingSpot>)

data class RingLayout(
    /** Bigger than the space there is if it has to be moved around. */
    val width: Float,
    val height: Float,
    val avatar: Float,
    val cellW: Float,
    val cellH: Float,
    /** How far apart rings with one row are. */
    val step: Float,
    val bands: List<RingBand>,
)

const val RING_ME = 84f
private const val EDGE = 8f
private const val TAG_H = 16f
private const val SAMPLES = 720

/** The bar and the name below a face. */
private const val BELOW_FACE = 34f

/**
 * Real rings around the middle, cropped by the edges of the space. Tries big faces with a lot of air first. If even
 * small ones don't fit, the area gets bigger than the space.
 *
 * [tagWidths] are the widths of the rings' names. [blocked] is what lies on top of the radar. [scrollBlocked] is that for
 * an area that can be moved around, which starts below the title.
 */
fun layoutRings(
    width: Float,
    height: Float,
    counts: List<Int>,
    tagWidths: List<Float>,
    textScale: Float = 1f,
    blocked: List<RingArea> = emptyList(),
    scrollHeight: Float = height,
    scrollBlocked: (width: Float, height: Float) -> List<RingArea> = { _, _ -> emptyList() },
): RingLayout {
    for (avatar in listOf(84f, 72f, 60f)) for (air in listOf(56f, 42f, 28f, 14f, 0f)) {
        RingPlanner(width, height, avatar, air, textScale, blocked).plan(counts, tagWidths, whole = true)?.let { return it }
    }
    RingPlanner(width, height, 60f, 0f, textScale, blocked).plan(counts, tagWidths, whole = false)?.let { return it }
    for (avatar in listOf(60f, 54f, 48f, 44f)) {
        RingPlanner(width, height, avatar, null, textScale, blocked).plan(counts, tagWidths, whole = false)?.let { return it }
    }
    var scale = 1f
    while (true) {
        val w = width * scale
        val h = scrollHeight * scale
        RingPlanner(w, h, 54f, null, textScale, scrollBlocked(w, h)).plan(counts, tagWidths, whole = false)?.let { return it }
        scale *= 1.1f
    }
}

/** The ring at a place, measured from the middle. Null for the middle itself and outside of the last ring. */
fun ringAt(layout: RingLayout, x: Float, y: Float): Int? {
    val r = hypot(x, y)
    if (r < RING_ME / 2f) return null
    return layout.bands.indexOfFirst { it.outer == null || r <= it.outer }.takeIf { it >= 0 }
}

private class RingPlanner(
    private val width: Float,
    private val height: Float,
    private val avatar: Float,
    /** Null puts the rings as close together as they go. */
    private val air: Float?,
    textScale: Float,
    private val blocked: List<RingArea>,
) {
    private val extra = 16f * (textScale - 1f).coerceAtLeast(0f)
    private val cellW = avatar + 24f + extra
    private val cellH = avatar + BELOW_FACE + extra

    // With some air, it's as far as the diagonal of a cell. Then people on the next ring can't touch at any angle.
    private val step = if (air == null) max(cellW, cellH) + 6f else sqrt(cellW * cellW + cellH * cellH) + 2f + air
    private val cx = width / 2f
    private val cy = height / 2f
    private val taken = mutableListOf<RingArea>()
    private val people = mutableListOf(RingSpot(0f, 0f))

    private fun areaOf(x: Float, y: Float, w: Float = cellW, h: Float = cellH) =
        RingArea(cx + x - w / 2f, cy + y - h / 2f, cx + x + w / 2f, cy + y + h / 2f)

    private fun isFree(a: RingArea) = a.left >= EDGE && a.top >= EDGE && a.right <= width - EDGE && a.bottom <= height - EDGE &&
        blocked.none { it.overlaps(a) } && taken.none { it.overlaps(a) }

    fun plan(counts: List<Int>, tagWidths: List<Float>, whole: Boolean): RingLayout? {
        val corner = hypot(cx, cy)
        val bands = mutableListOf<RingBand>()
        var inner = 0f
        var track = RING_ME / 2f + max(cellW, cellH) / 2f + 10f + (air ?: 0f) / 2f
        counts.forEachIndexed { i, count ->
            val total = max(count, 1)
            val last = i == counts.lastIndex
            taken.clear()
            bands.lastOrNull()?.spots?.forEach { taken.add(areaOf(it.x, it.y)) }

            // The name is there first, people make room for it
            val firstOuter = track + step / 2f
            val tag = findTag(inner, firstOuter, tagWidths.getOrElse(i) { 60f })
            if (tag != null) taken.add(areaOf(tag.x, tag.y, tagWidths.getOrElse(i) { 60f } + 12f, TAG_H + 4f))

            val tracks = mutableListOf<Track>()
            var room = 0
            while (room < total) {
                if (track > corner) return null
                if (whole && track + cellH / 2f + EDGE > min(cx, cy)) return null
                val t = Track(track)
                tracks.add(t)
                room += t.room
                track += step
            }
            // Every row about as full as the others. Each one makes room for the row before it, so another may be needed.
            var left = total
            var roomLeft = room
            val spots = mutableListOf<RingSpot>()
            var row = 0
            while (left > 0) {
                if (row == tracks.size) {
                    if (track > corner || whole && track + cellH / 2f + EDGE > min(cx, cy)) return null
                    tracks.add(Track(track))
                    roomLeft = tracks.last().room
                    track += step
                }
                val planned = tracks[row]
                val n = if (roomLeft <= 0) 0 else (left * planned.room.toFloat() / roomLeft).roundToInt()
                    .coerceIn(max(0, min(planned.room, left - (roomLeft - planned.room))), min(left, planned.room))
                val t = if (row == 0) planned else Track(planned.r)
                val placed = t.place(min(n, t.room)) ?: return null
                spots.addAll(placed)
                people.addAll(placed)
                placed.forEach { taken.add(areaOf(it.x, it.y)) }
                left -= placed.size
                roomLeft -= planned.room
                row++
            }
            val outer = track - step / 2f
            bands.add(RingBand(outer.takeUnless { last && outer > min(cx, cy) - EDGE }, tag, spots))
            inner = outer
        }
        return RingLayout(width, height, avatar, cellW, cellH, step, bands)
    }

    /** At the top of the ring like on a phone, or wherever it's first in view from there. */
    private fun findTag(inner: Float, outer: Float, w: Float): RingSpot? {
        val top = -outer + 7f + TAG_H / 2f
        if (isFree(areaOf(0f, top, w, TAG_H))) return RingSpot(0f, top)
        for (step in 0..180) for (side in listOf(1, -1)) for (r in listOf(outer - 18f, (inner + outer) / 2f, inner + 18f)) {
            val a = step / 180f * PI.toFloat()
            val x = sin(a) * r * side
            val y = -cos(a) * r
            val inside = listOf(-1, 1).all { sx ->
                listOf(-1, 1).all { sy -> hypot(x + sx * w / 2f, y + sy * TAG_H / 2f) in (inner + 5f)..(outer - 5f) }
            }
            if (inside && isFree(areaOf(x, y, w, TAG_H))) return RingSpot(x, y)
        }
        return null
    }

    /** One circle people can be on. */
    private inner class Track(val r: Float) {
        // Every free angle, clockwise from the top, with how much of a cell lies before it
        private val angles = mutableListOf<Float>()
        private val before = mutableListOf<Float>()
        private var length = 0f

        init {
            val part = 2f * PI.toFloat() / SAMPLES
            for (k in 0 until SAMPLES) {
                val a = (k + 0.5f) * part
                if (!isFree(areaOf(sin(a) * r, -cos(a) * r))) continue
                angles.add(a)
                before.add(length)
                length += max(abs(cos(a)) * r / cellW, abs(sin(a)) * r / cellH) * part
            }
        }

        val room: Int = run {
            var n = if (angles.isEmpty()) 0 else floor(length).toInt() + 1
            while (n > 0 && spread(n, 0.5f) == null) n--
            n
        }

        private fun spread(n: Int, phase: Float): List<RingSpot>? {
            val spots = ArrayList<RingSpot>(n)
            var k = 0
            for (i in 0 until n) {
                val at = (i + phase) * length / n
                while (k < angles.lastIndex && before[k + 1] <= at) k++
                val spot = RingSpot(sin(angles[k]) * r, -cos(angles[k]) * r)
                if (spots.any { abs(it.x - spot.x) < cellW && abs(it.y - spot.y) < cellH }) return null
                spots.add(spot)
            }
            return spots
        }

        /** Turned so that everyone is as far as possible from the people further in. */
        fun place(n: Int): List<RingSpot>? {
            if (n == 0) return emptyList()
            var best: List<RingSpot>? = null
            var bestGap = 0f
            for (phase in listOf(0.5f, 0.25f, 0.75f, 0.375f, 0.625f, 0.125f, 0.875f, 0f)) {
                val spots = spread(n, phase) ?: continue
                val gap = spots.minOf { s -> people.minOf { hypot(it.x - s.x, it.y - s.y) } }
                if (best == null || gap > bestGap + 3f) {
                    best = spots
                    bestGap = gap
                }
            }
            return best
        }
    }
}
