package de.koenidv.spheres.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.SPHERE_COLORS
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.theme.parseHexColor
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The color of a sphere, an event or something from Customize: a ready-made one, one that's in use, or any other. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ColorField(value: String, onChange: (String) -> Unit) {
    val used = remember { ownColorsInUse() }
    var open by remember { mutableStateOf(false) }
    val intoView = remember { BringIntoViewRequester() }
    LaunchedEffect(open) {
        if (open) {
            delay(300)
            intoView.bringIntoView()
        }
    }
    Field(label = strings.color) {
        Column {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val known = SPHERE_COLORS + used
                for ((i, hex) in (if (value in known) known else known + value).withIndex()) {
                    val selected = value == hex
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = if (hex in SPHERE_COLORS) strings.colorNumber(i + 1) else strings.yourColor(hex) }
                            .handCursor().selectable(
                                selected = selected,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.RadioButton,
                                onClick = {
                                    if (!selected) haptic()
                                    onChange(hex)
                                }
                            )
                            .then(if (selected) Modifier.border(2.dp, Ink, PxClipShape).padding(4.dp) else Modifier)
                            .pixelFill(PxClipShape, parseHexColor(hex))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = if (open) strings.closeColorPicker else strings.pickOwnColor }
                        .clip(PxClipShape)
                        .handCursor().clickable(role = Role.Button) {
                            haptic()
                            open = !open
                        }
                        .drawBehind { cells(5, 5) { x, y -> Color.hsv((x + y) * 40f, 0.6f, 0.95f) } },
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(26.dp).pixelFill(PxClipShape, Color.White), contentAlignment = Alignment.Center) {
                        PixelIcon(name = if (open) IconName.CLOSE else IconName.PLUS_THIN, size = 14.dp, tint = Ink)
                    }
                }
            }
            AnimatedVisibility(open) {
                ColorPicker(value, onChange, Modifier.padding(top = 16.dp).bringIntoViewRequester(intoView))
            }
        }
    }
}

/** Colors someone picked before, so that things can match. */
private fun ownColorsInUse(): List<String> {
    val state = SpheresStore.state.value
    val custom = state.customization
    val all = state.spheres.map { it.color } + state.events.map { it.color } + custom.blocks.map { it.color } +
        custom.rhythms.map { it.color } + custom.interactionTypes.map { it.color }
    return all.map { it.lowercase() }.filter { HEX.matches(it) && it !in SPHERE_COLORS }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6).map { it.key }
}

private val HEX = Regex("#[0-9a-f]{6}")

// Only what works on white and as a tint can be picked in the field. A code can be anything.
private val Strength = 0.2f..1f
private val Brightness = 0.4f..1f

private val Thumb = 30.dp

/**
 * Any color: how strong and how bright it is in the field, the hue on the bar below, or its code.
 */
@Composable
private fun ColorPicker(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    // A grey doesn't have a hue, and rounding would make the thumbs jump. So these are kept, and only change along with
    // the color when it was changed somewhere else.
    var hue by remember { mutableFloatStateOf(0f) }
    var strength by remember { mutableFloatStateOf(0f) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var sent by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    if (sent != value) {
        val color = parseHexColor(value)
        val high = maxOf(color.red, color.green, color.blue)
        val range = high - minOf(color.red, color.green, color.blue)
        if (range > 0f) hue = hueOf(color, high, range)
        strength = if (high == 0f) 0f else range / high
        brightness = high
        code = value.removePrefix("#").uppercase()
        sent = value
    }
    fun pick(newHue: Float = hue, newStrength: Float = strength, newBrightness: Float = brightness) {
        if ((newHue / 30f).toInt() != (hue / 30f).toInt()) haptic()
        hue = newHue.coerceIn(0f, 360f)
        strength = newStrength.coerceIn(Strength)
        brightness = newBrightness.coerceIn(Brightness)
        val hex = Color.hsv(hue % 360f, strength, brightness).toHex()
        code = hex.removePrefix("#").uppercase()
        sent = hex
        onChange(hex)
    }

    Column(modifier = modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val shownHue = hue % 360f
        PickArea(
            at = Offset(Strength.fractionOf(strength), 1f - Brightness.fractionOf(brightness)),
            color = parseHexColor(value),
            height = 168.dp,
            onPick = { pick(newStrength = Strength.at(it.x), newBrightness = Brightness.at(1f - it.y)) },
            modifier = Modifier.semantics {
                contentDescription = strings.strengthAndBrightness
                customActions = listOf(
                    CustomAccessibilityAction(strings.stronger) { pick(newStrength = strength + 0.1f); true },
                    CustomAccessibilityAction(strings.softer) { pick(newStrength = strength - 0.1f); true },
                    CustomAccessibilityAction(strings.brighter) { pick(newBrightness = brightness + 0.1f); true },
                    CustomAccessibilityAction(strings.darker) { pick(newBrightness = brightness - 0.1f); true }
                )
            }
        ) {
            val columns = (size.width / 10.dp.toPx()).roundToInt().coerceAtLeast(2)
            val rows = (size.height / 10.dp.toPx()).roundToInt().coerceAtLeast(2)
            cells(columns, rows) { x, y ->
                Color.hsv(shownHue, Strength.at(x / (columns - 1f)), Brightness.at(1f - y / (rows - 1f)))
            }
        }
        PickArea(
            at = Offset(hue / 360f, 0.5f),
            color = Color.hsv(shownHue, 0.65f, 0.95f),
            height = Thumb,
            onPick = { pick(newHue = it.x * 360f) },
            modifier = Modifier.semantics {
                contentDescription = strings.hue
                progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
                setProgress { pick(newHue = it); true }
            }
        ) {
            val columns = (size.width / 10.dp.toPx()).roundToInt().coerceAtLeast(2)
            cells(columns, 1) { x, _ -> Color.hsv((x / (columns - 1f) * 360f) % 360f, 0.65f, 0.95f) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(48.dp).pixelFill(PxClipShape, parseHexColor(value)))
            PixelTextInput(
                value = "#$code",
                onValueChange = { typed ->
                    code = typed.filter { it.isDigit() || it.uppercaseChar() in 'A'..'F' }.take(6).uppercase()
                    val hex = "#${code.lowercase()}"
                    if (HEX.matches(hex)) onChange(hex)
                },
                placeholder = "#9D7CE7",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                modifier = Modifier.weight(1f).semantics { contentDescription = strings.colorCode }
            )
        }
    }
}

/** Something to drag a thumb around on. [at] and what's picked go from 0 to 1 in both directions. */
@Composable
private fun PickArea(at: Offset, color: Color, height: Dp, onPick: (Offset) -> Unit, modifier: Modifier = Modifier, draw: DrawScope.() -> Unit) {
    val currentOnPick by rememberUpdatedState(onPick)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(Unit) {
                val thumb = Thumb.toPx()
                fun pick(position: Offset) {
                    val width = (size.width - thumb).coerceAtLeast(1f)
                    val tall = (size.height - thumb).coerceAtLeast(1f)
                    currentOnPick(Offset(((position.x - thumb / 2) / width).coerceIn(0f, 1f), ((position.y - thumb / 2) / tall).coerceIn(0f, 1f)))
                }
                awaitEachGesture {
                    // Taken right away, or the sheet would scroll instead
                    val down = awaitFirstDown()
                    down.consume()
                    haptic()
                    pick(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        pick(change.position)
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(PxClipShape).drawBehind(draw))
        val density = LocalDensity.current
        val offset = with(density) {
            IntOffset(
                ((maxWidth - Thumb).toPx() * at.x.coerceIn(0f, 1f)).roundToInt(),
                ((maxHeight - Thumb).toPx() * at.y.coerceIn(0f, 1f)).roundToInt()
            )
        }
        Box(
            modifier = Modifier
                .offset { offset }
                .size(Thumb)
                .pixelFill(PxClipShape, Ink)
                .padding(2.dp)
                .pixelFill(PxClipShape, Color.White)
                .padding(3.dp)
                .pixelFill(PxClipShape, color)
        )
    }
}

/** Fills everything with [columns] times [rows] big pixels. */
private fun DrawScope.cells(columns: Int, rows: Int, color: (Int, Int) -> Color) {
    val width = size.width / columns
    val height = size.height / rows
    // A bit bigger than they are, or there would be hairlines between them
    val cell = Size(ceil(width) + 1f, ceil(height) + 1f)
    for (y in 0 until rows) for (x in 0 until columns) drawRect(color(x, y), Offset(x * width, y * height), cell)
}

private fun hueOf(color: Color, high: Float, range: Float): Float = 60f * when (high) {
    color.red -> ((color.green - color.blue) / range + 6f) % 6f
    color.green -> (color.blue - color.red) / range + 2f
    else -> (color.red - color.green) / range + 4f
}

private fun Color.toHex(): String = "#" + listOf(red, green, blue).joinToString("") { (it * 255).roundToInt().toString(16).padStart(2, '0') }

private fun ClosedFloatingPointRange<Float>.at(fraction: Float) = start + (endInclusive - start) * fraction
private fun ClosedFloatingPointRange<Float>.fractionOf(value: Float) = ((value - start) / (endInclusive - start)).coerceIn(0f, 1f)
