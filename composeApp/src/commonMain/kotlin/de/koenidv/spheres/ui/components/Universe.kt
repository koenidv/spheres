package de.koenidv.spheres.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.size
import de.koenidv.spheres.domain.AvatarConfig
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.tintColor
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

private class Ring(val radius: Float, val color: Color, val fill: Int)

// From the outside in, so that the inner ones are drawn on top
private val Rings = listOf(
    Ring(210f, HalfYearlyGreen, 14),
    Ring(168f, QuarterlyBlue, 18),
    Ring(126f, MonthlyPurple, 24),
    Ring(84f, WeeklyPink, 30),
)

/** Where people are: how far from the middle, and at which angle. The first ones are filled first. */
private val Places = listOf(
    105f to 42f, 105f to 138f, 147f to 66f, 147f to 114f, 147f to 18f, 147f to 162f, 189f to 90f, 189f to 44f, 189f to 136f
)

private const val PIXEL = 6f

/** Someone in the middle of their own rings, with [people] around them. */
@Composable
fun Universe(name: String, avatar: AvatarConfig?, people: List<Person>, onOpen: (Person) -> Unit, onEditSelf: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(212.dp).clipToBounds(), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) { for (ring in Rings) drawRing(ring) }
        Places.zip(people).forEachIndexed { i, (place, person) ->
            key(person.id) {
                val (distance, degrees) = place
                val angle = degrees / 180f * PI.toFloat()
                val size = 38.dp
                val shown = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    delay(80L + i * 45L)
                    shown.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f))
                }
                PersonAvatar(
                    person = person,
                    colorHex = intervalInfo(person.intervalDays).color,
                    size = size,
                    modifier = Modifier
                        .offset(x = (cos(angle) * distance).dp, y = -(sin(angle) * distance).dp + size / 2)
                        .graphicsLayer {
                            scaleX = shown.value
                            scaleY = shown.value
                        }
                        .semantics { contentDescription = person.name }
                        .handCursor().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpen(person) }
                )
            }
        }
        Box(
            modifier = Modifier
                .semantics { contentDescription = strings.changeYourLook }
                .handCursor().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onEditSelf)
        ) {
            PixelAvatar(name = name, colorHex = "#9d7ce7", size = 72.dp, config = avatar)
        }
    }
}

/** Half a circle of big pixels that stands on the bottom edge. */
private fun DrawScope.drawRing(ring: Ring) {
    val fill = tintColor(ring.color, ring.fill)
    val line = tintColor(ring.color, 62)
    // Whole pixels, or the rows would show as lines
    val pixel = round(PIXEL * density)
    val stroke = round(density).coerceAtLeast(1f)
    val middle = round(size.width / 2f)
    val rows = (ring.radius / PIXEL).toInt()
    fun half(row: Int): Float {
        val y = (row + 0.5f) * PIXEL
        return if (row >= rows) 0f else round(sqrt(ring.radius * ring.radius - y * y) / PIXEL) * pixel
    }
    for (row in 0 until rows) {
        val x = half(row)
        val above = half(row + 1)
        val top = size.height - (row + 1) * pixel
        drawRect(line, Offset(middle - x, top), Size(x * 2, pixel))
        // What's left of the line is the edge: at the sides, and on top where the next row is shorter
        drawRect(fill, Offset(middle - x + stroke, top + stroke), Size(x * 2 - stroke * 2, pixel - stroke))
        if (above > 0f) drawRect(fill, Offset(middle - above + stroke, top), Size(above * 2 - stroke * 2, stroke))
    }
}
