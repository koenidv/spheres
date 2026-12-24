package de.koenidv.spheres.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.domain.Quality
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.mixColors
import kotlin.math.round

/** The colour each mood has wherever its face shows up. */
val Quality.moodColor: Color
    get() = when (this) {
        Quality.BAD -> Color(0xFF8DB8F5)
        Quality.REGULAR -> Color(0xFFFFC94D)
        Quality.GOOD -> Color(0xFF6FD6A8)
        Quality.AMAZING -> Color(0xFFFF9CC8)
    }

// #: eyes and mouth, w: white, o: cheeks, h: hearts and tongue, t: tear
private val FACES = mapOf(
    Quality.BAD to listOf(
        "................",
        "................",
        "................",
        "................",
        ".....#....#.....",
        "...##......##...",
        "................",
        "....w#....w#....",
        "....##....##....",
        "....##....##....",
        "...........tt...",
        "......####.tt...",
        ".....#....#.....",
        "................",
        "................",
        "................",
    ),
    Quality.REGULAR to listOf(
        "................",
        "................",
        "................",
        "................",
        "................",
        "....w#....w#....",
        "....##....##....",
        "....##....##....",
        "................",
        "................",
        "..........#.....",
        ".....#####......",
        "................",
        "................",
        "................",
        "................",
    ),
    Quality.GOOD to listOf(
        "................",
        "................",
        "................",
        "................",
        "................",
        "....w#....w#....",
        "....##....##....",
        "....##....##....",
        "................",
        "..oo........oo..",
        "..oo#......#oo..",
        ".....#....#.....",
        "......####......",
        "................",
        "................",
        "................",
    ),
    Quality.AMAZING to listOf(
        "................",
        "................",
        "................",
        "................",
        "...h.h....h.h...",
        "..hhhhh..hhhhh..",
        "...hhh....hhh...",
        "....h......h....",
        "................",
        "....########....",
        "....#wwwwww#....",
        ".....#hhhh#.....",
        "......####......",
        "................",
        "................",
        "................",
    ),
)

// First and last pixel of every row of the round head
private val HEAD = listOf(
    5 to 10, 3 to 12, 2 to 13, 1 to 14, 1 to 14, 0 to 15, 0 to 15, 0 to 15,
    0 to 15, 0 to 15, 0 to 15, 1 to 14, 1 to 14, 2 to 13, 3 to 12, 5 to 10
)

@Composable
fun MoodFace(quality: Quality, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val face = FACES.getValue(quality)
    val skin = quality.moodColor
    val rim = mixColors(skin, Ink, 0.72f)
    val shade = mixColors(skin, Ink, 0.88f)
    val shine = mixColors(skin, Color.White, 0.45f)
    val dark = mixColors(skin, Ink, 0.16f)
    Canvas(modifier.size(size)) {
        fun edge(i: Int) = round(i * this.size.width / 16f)
        fun pixels(x: Int, y: Int, width: Int, color: Color) =
            drawRect(color, Offset(edge(x), edge(y)), Size(edge(x + width) - edge(x), edge(y + 1) - edge(y)))
        HEAD.forEachIndexed { y, (from, to) ->
            pixels(from, y, to - from + 1, rim)
            // The rim is as thick as the step to the next row
            val above = HEAD.getOrNull(y - 1)
            val below = HEAD.getOrNull(y + 1)
            if (above != null && below != null) {
                val inner = maxOf(from + 1, above.first, below.first)
                pixels(inner, y, 16 - inner * 2, if (y >= 13) shade else skin)
            }
        }
        pixels(4, 2, 3, shine)
        pixels(3, 3, 1, shine)
        face.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                when (c) {
                    '#' -> pixels(x, y, 1, dark)
                    'w' -> pixels(x, y, 1, Color.White)
                    'o' -> pixels(x, y, 1, Color(0xFFFF9AA8))
                    'h' -> pixels(x, y, 1, Color(0xFFE0245E))
                    't' -> pixels(x, y, 1, Color(0xFFE9F5FF))
                }
            }
        }
    }
}
