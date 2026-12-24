package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.ui.components.rememberDatePicker
import de.koenidv.spheres.domain.formatDay
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.theme.tintColor
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.mixColors
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.ui.components.moodColor
import de.koenidv.spheres.ui.components.layoutRadar
import de.koenidv.spheres.ui.components.drawBand
import de.koenidv.spheres.ui.components.arcRuns
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PanelClipShape
import de.koenidv.spheres.ui.components.MoodFace
import de.koenidv.spheres.ui.components.FitText
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.domain.Person
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Canvas
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.DAY
import de.koenidv.spheres.domain.EntryKind
import de.koenidv.spheres.domain.Gift
import de.koenidv.spheres.domain.InteractionKind
import de.koenidv.spheres.domain.Quality
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.domain.toEntryKind
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.platform.randomUuid
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PersonAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelTextArea
import de.koenidv.spheres.ui.components.autoFocus
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.PixelFontFamily

private class TileOption<T>(val value: T, val label: String, val icon: IconName, val color: Color)

private val KINDS = listOf(
    TileOption(InteractionKind.MEET, "Met up", IconName.COFFEE, WeeklyPink),
    TileOption(InteractionKind.CALL, "Call", IconName.PHONE, QuarterlyBlue),
    TileOption(InteractionKind.MESSAGE, "Chat", IconName.MESSAGE, HalfYearlyGreen),
    TileOption(InteractionKind.OTHER, "Other", IconName.SPARKLE, MonthlyPurple),
)

private val NOTE_TYPES = listOf(
    TileOption("note", "Note", IconName.NOTE, MonthlyPurple),
    TileOption("gift", "Gift idea", IconName.GIFT, WeeklyPink),
)

@Composable
fun LogSheet(
    sheet: SheetState.Log
) {
    val state by SpheresStore.state.collectAsState()
    val targetIds = sheet.personIds.ifEmpty { listOf(sheet.personId) }
    val selectedPeople = targetIds.mapNotNull { id -> state.people.firstOrNull { it.id == id } }
    val person = selectedPeople.firstOrNull()
    val name = firstName(person?.name ?: "them")
    val isGroup = selectedPeople.size > 1
    val isNote = sheet.mode == LogMode.NOTE

    var kind by remember { mutableStateOf(InteractionKind.CHECKIN) }
    var whenChoice by remember { mutableStateOf("today") }
    var dateMillis by remember { mutableStateOf(currentTimeMillis()) }
    var text by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf<Quality?>(null) }
    var noteType by remember { mutableStateOf("note") }

    val save = {
        if (selectedPeople.isNotEmpty()) {
            haptic(Haptic.SUCCESS)
            if (isNote && noteType == "gift" && person != null) {
                val newGift = Gift(
                    id = randomUuid(),
                    text = text.trim(),
                    done = false
                )
                SpheresStore.updatePerson(person.id) { it.copy(gifts = it.gifts + newGift) }
                SpheresStore.showToast("Great idea! Saved for $name")
                SpheresStore.closeSheet()
            } else {
                val at = when (whenChoice) {
                    "today" -> currentTimeMillis()
                    "yesterday" -> currentTimeMillis() - DAY
                    else -> dateMillis
                }
                val entryKind = if (isNote) EntryKind.NOTE else kind.toEntryKind()
                val trimmedText = text.trim()
                val entryAt = if (isNote) null else at
                selectedPeople.forEach { target ->
                    SpheresStore.logEntry(
                        personId = target.id,
                        kind = entryKind,
                        text = trimmedText,
                        at = entryAt,
                        quality = quality
                    )
                }
                SpheresStore.showToast(
                    when {
                        isNote -> "Got it, noted for $name"
                        isGroup && kind == InteractionKind.CHECKIN -> "Checked in with ${selectedPeople.size} people"
                        isGroup -> "Interaction with ${selectedPeople.size} people saved!"
                        kind == InteractionKind.CHECKIN -> "Checked in with $name"
                        else -> "Interaction with $name saved!"
                    }
                )
                SpheresStore.closeSheet()
            }
        }
    }

    val others = selectedPeople.size - 2
    val titleText = when {
        isNote -> "A note about $name"
        others == 0 -> "You, $name & ${firstName(selectedPeople[1].name)}"
        others > 0 -> "You, $name & ${others + 1} more"
        else -> "You & $name"
    }
    val lastAt = remember(state.entries, targetIds) {
        state.entries.filter { it.personId in targetIds && !it.kind.isNote }.maxOfOrNull { it.at }
    }
    val subtitle = when {
        isNote -> "Little things make big friendships"
        isGroup -> "The more the merrier!"
        lastAt == null -> "Your first one here!"
        else -> relativeDays(lastAt).let { if (it == "today") "You already talked today" else "Last time was $it" }
    }
    val accent = parseHexColor(intervalInfo(person?.intervalDays).color)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            CatchUpScene(
                people = selectedPeople,
                accent = accent,
                mood = quality,
                activity = if (isNote) NOTE_TYPES.first { it.value == noteType }.icon else KINDS.firstOrNull { it.value == kind }?.icon
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = titleText,
                style = TextStyle(
                    fontFamily = PixelFontFamily(),
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    color = Ink,
                    textAlign = TextAlign.Center
                )
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = Muted,
                    textAlign = TextAlign.Center
                )
            )
        }

        if (isNote) {
            Tiles(options = NOTE_TYPES, selected = noteType, onSelect = { noteType = it })
        } else {
            Tiles(
                options = KINDS,
                selected = kind,
                onSelect = { kind = if (kind == it) InteractionKind.CHECKIN else it }
            )

            Question("How was it?") {
                MoodPicker(value = quality, onChange = { quality = it })
            }

            Question("When?") {
                val pickDate = rememberDatePicker(initialDateMillis = dateMillis) {
                    dateMillis = it
                    whenChoice = "pick"
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val strong = remember { labelColors(Amber) }
                    listOf(
                        "today" to "Today",
                        "yesterday" to "Yesterday",
                        "pick" to if (whenChoice == "pick") formatDay(dateMillis) else "Earlier…"
                    ).forEach { (value, label) ->
                        val on = whenChoice == value
                        Tile(
                            on = on,
                            fill = if (on) strong.fill else tintColor(Amber, 20),
                            shadow = if (on) mixColors(strong.fill, Ink, 0.7f) else tintColor(Amber, 48),
                            onClick = { if (value == "pick") pickDate() else whenChoice = value },
                            modifier = Modifier.weight(1f)
                        ) {
                            TileLabel(label, if (on) strong.text else Ink)
                        }
                    }
                }
            }
        }

        PixelTextArea(
            value = text,
            onValueChange = { text = it },
            placeholder = when {
                !isNote -> "Any stories to remember?"
                noteType == "note" -> "Loves oat milk, hates Mondays…"
                else -> "What would make $name smile?"
            },
            minLines = if (isNote && noteType == "note") 4 else 2,
            modifier = Modifier.autoFocus(enabled = isNote)
        )

        PixelButton(
            text = "Save",
            icon = IconName.HEART,
            size = ButtonSize.LG,
            fullWidth = true,
            enabled = person != null && (!isNote || text.isNotBlank()),
            onClick = save
        )
    }
}

/** The people this is about, peeking out from their ring. They hop when something is picked. */
@Composable
private fun CatchUpScene(people: List<Person>, accent: Color, mood: Quality?, activity: IconName?) {
    val hop = remember { Animatable(0f) }
    LaunchedEffect(mood, activity) {
        if (mood == null && activity == null) return@LaunchedEffect
        hop.animateTo(if (mood == Quality.BAD) 3f else -10f, tween(110))
        hop.animateTo(0f, spring(stiffness = 420f, dampingRatio = 0.42f))
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(PanelClipShape)
            .background(tintColor(accent, 14)),
        contentAlignment = Alignment.BottomCenter
    ) {
        val width = maxWidth.value
        val runs = remember(width) { arcRuns(layoutRadar(width, emptyList())) }
        Canvas(Modifier.fillMaxSize()) {
            drawBand(runs, 34.dp.toPx(), size.height, tintColor(accent, 24), tintColor(accent, 55))
            drawBand(runs, 92.dp.toPx(), size.height, tintColor(accent, 38), tintColor(accent, 75))
        }

        val shown = people.take(4)
        val avatarSize = when (shown.size) {
            0, 1 -> 148.dp
            2 -> 112.dp
            3 -> 92.dp
            else -> 80.dp
        }
        Row(
            modifier = Modifier.graphicsLayer { translationY = hop.value.dp.toPx() },
            horizontalArrangement = Arrangement.spacedBy((-8).dp)
        ) {
            shown.forEach {
                // Pixel people stand on the edge, photos hang in a frame
                val frame = if (it.photoUrl.isNullOrBlank()) Modifier else {
                    Modifier.padding(bottom = 10.dp).pixelFill(PxClipShape, Color.White).padding(4.dp)
                }
                Box(modifier = frame) {
                    PersonAvatar(person = it, colorHex = intervalInfo(it.intervalDays).color, size = avatarSize)
                }
            }
        }

        // What they're up to, in a bubble on the right, and the mood on the left
        val group = shown.size > 1
        val side = if (group) maxWidth / 2 - 32.dp else avatarSize / 2 + 34.dp
        val up = if (group) avatarSize + 14.dp else 96.dp
        val heartSide = if (group) side - 38.dp else side + 30.dp
        Pop(visible = activity != null, modifier = Modifier.offset(x = side, y = -up)) {
            val icon = remember { mutableStateOf(activity) }.also { if (activity != null) it.value = activity }.value
            Box(
                modifier = Modifier.size(40.dp).pixelFill(PxClipShape, Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (icon != null) PixelIcon(name = icon, size = 24.dp, tint = labelColors(accent).fill)
            }
        }
        Pop(visible = mood != null, modifier = Modifier.offset(x = -side, y = -up)) {
            val face = remember { mutableStateOf(mood) }.also { if (mood != null) it.value = mood }.value
            if (face != null) MoodFace(quality = face, size = 40.dp)
        }
        Pop(visible = mood == Quality.AMAZING, modifier = Modifier.offset(x = -heartSide, y = -up - 34.dp)) {
            PixelIcon(name = IconName.HEART, size = 18.dp, tint = Quality.AMAZING.moodColor)
        }
        Pop(visible = mood == Quality.AMAZING, modifier = Modifier.offset(x = heartSide, y = if (group) -up - 24.dp else -up + 44.dp)) {
            PixelIcon(name = IconName.HEART, size = 24.dp, tint = Quality.AMAZING.moodColor)
        }
    }
}

@Composable
private fun Pop(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(spring(stiffness = 500f, dampingRatio = 0.5f)) + fadeIn(tween(80)),
        exit = scaleOut(tween(120)) + fadeOut(tween(120))
    ) { content() }
}

@Composable
private fun Question(text: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = Ink
            ),
            modifier = Modifier.padding(bottom = 8.dp)
        )
        content()
    }
}

@Composable
private fun <T> Tiles(options: List<TileOption<T>>, selected: T, onSelect: (T) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val on = option.value == selected
            val strong = remember(option.color) { labelColors(option.color) }
            Tile(
                on = on,
                fill = if (on) strong.fill else tintColor(option.color, 18),
                shadow = if (on) mixColors(strong.fill, Ink, 0.7f) else tintColor(option.color, 42),
                onClick = { onSelect(option.value) },
                modifier = Modifier.weight(1f)
            ) {
                PixelIcon(name = option.icon, size = 28.dp, tint = if (on) strong.text else strong.fill)
                TileLabel(option.label, if (on) strong.text else Ink)
            }
        }
    }
}

@Composable
private fun MoodPicker(value: Quality?, onChange: (Quality?) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Quality.entries.forEach { mood ->
            val on = value == mood
            val size by animateFloatAsState(if (on) 1.12f else 1f, spring(stiffness = 500f, dampingRatio = 0.45f))
            val fade by animateFloatAsState(if (value == null || on) 1f else 0.45f)
            Tile(
                on = on,
                fill = if (on) tintColor(mood.moodColor, 45) else FieldBg,
                shadow = if (on) mood.moodColor else Color(0xFFDDDDDD),
                onClick = { onChange(if (on) null else mood) },
                modifier = Modifier.weight(1f)
            ) {
                MoodFace(
                    quality = mood,
                    size = 34.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = size
                        scaleY = size
                        alpha = fade
                    }
                )
                TileLabel(mood.label, if (value == null || on) Ink else Muted)
            }
        }
    }
}

/** A big pixel button that sinks when pressed and stays a little lower while picked. */
@Composable
private fun Tile(
    on: Boolean,
    fill: Color,
    shadow: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink = if (pressed) 4.dp else if (on) 2.dp else 0.dp
    Column(
        modifier = modifier
            .selectable(
                selected = on,
                interactionSource = source,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    haptic()
                    onClick()
                }
            )
            .padding(bottom = 4.dp)
            .offset(y = sink)
            .drawBehind {
                val s = 4.dp.toPx()
                val drop = s - sink.toPx()
                drawRect(shadow, Offset(s, size.height - s), Size(size.width - s * 2, s + drop))
                drawRect(shadow, Offset(0f, size.height - s * 2), Size(size.width, s + drop))
            }
            .pixelFill(PxClipShape, fill)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
private fun TileLabel(text: String, color: Color) {
    FitText(
        text = text,
        style = TextStyle(
            fontFamily = SansFontFamily(),
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = color,
            textAlign = TextAlign.Center
        )
    )
}
