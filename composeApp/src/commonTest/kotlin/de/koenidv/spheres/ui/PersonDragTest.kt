package de.koenidv.spheres.ui

import de.koenidv.spheres.ui.components.edgePull
import de.koenidv.spheres.ui.components.layoutRadar
import de.koenidv.spheres.ui.components.layoutRings
import de.koenidv.spheres.ui.components.ringAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PersonDragTest {
    @Test
    fun everyoneIsInTheirOwnRingOnAPhone() {
        for (width in listOf(320f, 393f, 700f)) {
            val layout = layoutRadar(width, listOf(3, 12, 1, 8))
            layout.bands.forEachIndexed { i, band ->
                for (c in band.cells) assertEquals(i, ringAt(layout, c.x, c.y + layout.avatar / 2f), "$width")
            }
            assertNull(ringAt(layout, layout.cx, 0f))
        }
    }

    @Test
    fun everyoneIsInTheirOwnRingOnADesktop() {
        for (counts in listOf(listOf(2, 5, 9), listOf(20, 30, 40, 10))) {
            val layout = layoutRings(1200f, 800f, counts, counts.map { 60f })
            layout.bands.forEachIndexed { i, band ->
                for (s in band.spots) assertEquals(i, ringAt(layout, s.x, s.y))
            }
            assertNull(ringAt(layout, 0f, 0f))
        }
    }

    @Test
    fun onlyScrollsCloseToAnEdge() {
        assertEquals(0f, edgePull(500f, 0f, 1000f, 100f))
        assertEquals(-0.5f, edgePull(50f, 0f, 1000f, 100f))
        assertEquals(1f, edgePull(1200f, 0f, 1000f, 100f))
        // Too little space to have a middle
        assertEquals(0f, edgePull(10f, 0f, 150f, 100f))
    }
}
