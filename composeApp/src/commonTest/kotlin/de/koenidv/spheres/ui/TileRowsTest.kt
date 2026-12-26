package de.koenidv.spheres.ui

import de.koenidv.spheres.ui.components.tileRows
import kotlin.test.Test
import kotlin.test.assertEquals

class TileRowsTest {

    private fun sizes(n: Int) = tileRows((1..n).toList()).map { it.size }

    @Test
    fun optionsAreSpreadEvenlyWithLongerRowsOnTop() {
        assertEquals(listOf(4, 3), sizes(7))
        assertEquals(listOf(3, 2), sizes(5))
        assertEquals(listOf(3, 3, 3), sizes(9))
        assertEquals(listOf(4), sizes(4))
        assertEquals(listOf(1), sizes(1))
        assertEquals(emptyList(), sizes(0))
    }

    @Test
    fun keepsTheOrder() {
        assertEquals(listOf(listOf(1, 2, 3, 4), listOf(5, 6, 7)), tileRows((1..7).toList()))
    }
}
