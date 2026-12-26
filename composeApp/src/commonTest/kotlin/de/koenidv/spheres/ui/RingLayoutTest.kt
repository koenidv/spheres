package de.koenidv.spheres.ui

import de.koenidv.spheres.ui.components.RingArea
import de.koenidv.spheres.ui.components.layoutRings
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RingLayoutTest {
    private val rings = listOf(
        listOf(2, 2, 7, 10, 8, 6), listOf(2, 2, 7, 10, 8, 6, 20), listOf(1), listOf(0, 0, 0), listOf(12, 1, 8),
        listOf(30, 0, 60), listOf(1, 1, 200), listOf(5, 400), emptyList()
    )

    @Test
    fun everyoneHasTheirOwnPlace() {
        for ((w, h) in listOf(1580f to 1052f, 1020f to 1052f, 975f to 760f, 555f to 760f, 2300f to 1300f)) for (counts in rings) {
            val blocked = { width: Float, height: Float ->
                listOf(RingArea(width / 2f - 150f, height - 60f, width / 2f + 150f, height))
            }
            val header = RingArea(0f, 0f, 500f, 160f)
            val layout = layoutRings(w, h, counts, counts.map { 80f }, blocked = blocked(w, h) + header, scrollHeight = h - 160f, scrollBlocked = blocked)
            val name = "$counts in $w x $h"
            assertEquals(counts.map { maxOf(it, 1) }, layout.bands.map { it.spots.size }, name)
            val areas = layout.bands.flatMap { it.spots }.map {
                val x = layout.width / 2f + it.x
                val y = layout.height / 2f + it.y
                RingArea(x - layout.cellW / 2f, y - layout.cellH / 2f, x + layout.cellW / 2f, y + layout.cellH / 2f)
            }
            for (a in areas) {
                assertTrue(a.left >= 0f && a.top >= 0f && a.right <= layout.width && a.bottom <= layout.height, name)
                assertTrue(blocked(layout.width, layout.height).none { it.overlaps(a) }, name)
                if (layout.width == w && layout.height == h) assertTrue(!header.overlaps(a), name)
            }
            val all = layout.bands.flatMap { it.spots }
            for (i in all.indices) for (j in 0 until i) {
                assertTrue(abs(all[i].x - all[j].x) >= layout.cellW - 0.5f || abs(all[i].y - all[j].y) >= layout.cellH - 0.5f, name)
            }
        }
    }

    @Test
    fun aUsualRadarFitsOnOneScreen() {
        val layout = layoutRings(1580f, 1052f, listOf(2, 2, 7, 10, 8, 6), List(6) { 80f }, blocked = listOf(RingArea(0f, 0f, 500f, 160f)))
        assertEquals(1580f, layout.width)
        assertEquals(1052f, layout.height)
        assertEquals(60f, layout.avatar)
    }
}
