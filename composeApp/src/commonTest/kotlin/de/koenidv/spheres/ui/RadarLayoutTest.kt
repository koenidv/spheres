package de.koenidv.spheres.ui

import de.koenidv.spheres.ui.components.arcOffset
import de.koenidv.spheres.ui.components.layoutRadar
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RadarLayoutTest {
    @Test
    fun everyRowIsCentred() {
        for (width in listOf(320f, 393f, 485f, 520f, 700f, 850f)) for (count in 1..23) {
            val layout = layoutRadar(width, listOf(count))
            val cells = layout.bands.single().cells
            assertEquals(count, cells.size)
            // Fills whole rows of 3, 5 and 7
            val perRow = layoutRadar(width, listOf(315)).bands.single().cells.map { it.x }.distinct().size
            cells.chunked(perRow).forEach { row ->
                val middle = (row.minOf { it.x } + row.maxOf { it.x }) / 2f
                assertTrue(abs(middle - layout.cx) < 0.01f, "$count people at $width")
                assertTrue(row.all { it.x - layout.cellW / 2f >= 0f && it.x + layout.cellW / 2f <= width })
            }
        }
    }

    @Test
    fun desktopRowsAreBalanced() {
        for (width in listOf(860f, 1000f, 1580f, 2200f)) for (count in 1..60) for (height in listOf(0f, 900f)) {
            val layout = layoutRadar(width, listOf(count), fitHeight = height)
            val cells = layout.bands.single().cells
            assertEquals((0 until count).toList(), cells.map { it.index })
            val rows = cells.groupBy { it.y - arcOffset(layout.radius, layout.cx, it.x) }.values
            assertTrue(rows.maxOf { it.size } - rows.minOf { it.size } <= 1, "$count people at $width")
            for (row in rows) {
                val xs = row.map { it.x }.sorted()
                assertTrue(abs((xs.first() + xs.last()) / 2f - layout.cx) < 0.01f, "$count people at $width")
                assertTrue(xs.first() - layout.cellW / 2f >= 0f && xs.last() + layout.cellW / 2f <= width)
                assertTrue(xs.zipWithNext().all { (a, b) -> b - a >= layout.cellW })
            }
        }
    }
}
