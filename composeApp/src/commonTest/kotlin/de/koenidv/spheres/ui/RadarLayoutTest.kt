package de.koenidv.spheres.ui

import de.koenidv.spheres.ui.components.layoutRadar
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RadarLayoutTest {
    @Test
    fun everyRowIsCentred() {
        for (width in listOf(320f, 393f, 485f, 520f, 700f, 1000f, 2200f)) for (count in 1..23) {
            val layout = layoutRadar(width, listOf(count))
            val cells = layout.bands.single().cells
            assertEquals(count, cells.size)
            // Fills whole rows of 3, 5, 7 and 9
            val perRow = layoutRadar(width, listOf(315)).bands.single().cells.map { it.x }.distinct().size
            cells.chunked(perRow).forEach { row ->
                val middle = (row.minOf { it.x } + row.maxOf { it.x }) / 2f
                assertTrue(abs(middle - layout.cx) < 0.01f, "$count people at $width")
                assertTrue(row.all { it.x - layout.cellW / 2f >= 0f && it.x + layout.cellW / 2f <= width })
            }
        }
    }
}
