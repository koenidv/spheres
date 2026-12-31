package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.domain.lists
import de.koenidv.spheres.domain.OTHER_TYPE
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.readable
import de.koenidv.spheres.domain.allInteractionTypes
import de.koenidv.spheres.domain.isBuiltInType
import de.koenidv.spheres.domain.addLabel
import de.koenidv.spheres.domain.GIFTS_LIST
import de.koenidv.spheres.ui.components.DeleteButton
import de.koenidv.spheres.domain.sameDay
import de.koenidv.spheres.domain.origin
import de.koenidv.spheres.domain.EntryOrigin
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.EDITED_BY_USER
import de.koenidv.spheres.ui.components.HoldBackWhile
import de.koenidv.spheres.ui.components.TileLabel
import de.koenidv.spheres.ui.components.Tile
import de.koenidv.spheres.ui.components.tileRows
import de.koenidv.spheres.ui.components.iconNamed
import de.koenidv.spheres.domain.ListItem
import de.koenidv.spheres.domain.exampleFor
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
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.MoodFace
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.domain.Person
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

private val NOTE get() = TileOption("note", strings.note, IconName.NOTE, MonthlyPurple)

/** Changes something that was logged before, in the form it was logged with. */
@Composable
fun EditEntrySheet(sheet: SheetState.EditEntry) {
    // Stays the same while the sheet closes, even if it was just deleted
    val entry = remember(sheet) { SpheresStore.state.value.entries.firstOrNull { it.id == sheet.entryId } } ?: return
    LogSheet(
        sheet = SheetState.Log(entry.personId, if (entry.kind.isNote) LogMode.NOTE else LogMode.INTERACTION),
        existing = entry
    )
}

@Composable
fun LogSheet(
    sheet: SheetState.Log,
    existing: Entry? = null
) {
    val state by SpheresStore.state.collectAsState()
    val targetIds = sheet.personIds.ifEmpty { listOf(sheet.personId) }
    val selectedPeople = targetIds.mapNotNull { id -> state.people.firstOrNull { it.id == id } }
    val person = selectedPeople.firstOrNull()
    val name = firstName(person?.name ?: strings.someone)
    val isGroup = selectedPeople.size > 1
    val isNote = sheet.mode == LogMode.NOTE

    var kind by remember { mutableStateOf(InteractionKind.entries.firstOrNull { it.toEntryKind() == existing?.kind } ?: InteractionKind.OTHER) }
    // Kept as it was, even if the type was deleted since, until another tile is picked
    var typeId by remember { mutableStateOf(existing?.typeId) }
    var whenChoice by remember { mutableStateOf(
            when {
                existing == null || sameDay(existing.at, currentTimeMillis()) -> "today"
                sameDay(existing.at, currentTimeMillis() - DAY) -> "yesterday"
                else -> "pick"
            }
        ) }
    var dateMillis by remember { mutableStateOf(existing?.at ?: currentTimeMillis()) }
    var text by remember { mutableStateOf(existing?.text.orEmpty()) }
    var quality by remember { mutableStateOf(existing?.quality) }
    var noteType by remember { mutableStateOf("note") }

    // "Other" is what it is without picking anything, so there's no need to offer it
    val types = allInteractionTypes.filter { it != OTHER_TYPE }
    val kindOptions = remember(types) { types.map { TileOption(it.id, it.label, iconNamed(it.icon), parseHexColor(it.color)) } }
    val pickedKind = typeId?.takeIf { id -> kind == InteractionKind.OTHER && types.any { it.id == id } } ?: kind.value

    val ownLists = state.customization.lists.filter { it.id == GIFTS_LIST || state.isUnlimited }
    val noteOptions = remember(ownLists) {
        listOf(NOTE) + ownLists.map { TileOption("list:${it.id}", it.addLabel, iconNamed(it.icon), parseHexColor(it.color)) }
    }
    val noteList = ownLists.firstOrNull { "list:${it.id}" == noteType }
    val isGift = noteList?.id == GIFTS_LIST
    // A list that is gone falls back to a plain note
    val noteChoice = if (noteType.startsWith("list:") && noteList == null) "note" else noteType

    HoldBackWhile(text.isNotBlank() && text != existing?.text)

    val save = {
        if (existing != null) {
            haptic(Haptic.SUCCESS)
            val picked = when (whenChoice) {
                "today" -> currentTimeMillis()
                "yesterday" -> currentTimeMillis() - DAY
                else -> dateMillis
            }
            val changed = existing.copy(
                kind = if (isNote) EntryKind.NOTE else kind.toEntryKind(),
                typeId = if (isNote) existing.typeId else typeId.takeIf { kind == InteractionKind.OTHER },
                text = text.trim(),
                quality = quality,
                // Keeps the time of day as long as the day is the same
                at = if (sameDay(picked, existing.at)) existing.at else picked,
            )
            if (changed != existing) {
                SpheresStore.updateEntry(existing.id) { changed.copy(source = EDITED_BY_USER) }
                SpheresStore.showToast(strings.saved)
            }
            SpheresStore.closeSheet()
        } else if (selectedPeople.isNotEmpty()) {
            haptic(Haptic.SUCCESS)
            if (isNote && noteList != null && !isGift && person != null) {
                SpheresStore.saveItem(
                    ListItem(
                        id = randomUuid(),
                        personId = person.id,
                        listId = noteList.id,
                        text = text.trim(),
                        createdAt = currentTimeMillis()
                    )
                )
                SpheresStore.showToast(strings.nameForText(name))
                SpheresStore.closeSheet()
            } else if (isNote && isGift && person != null) {
                val newGift = Gift(
                    id = randomUuid(),
                    text = text.trim(),
                    done = false
                )
                SpheresStore.updatePerson(person.id) { it.copy(gifts = it.gifts + newGift) }
                SpheresStore.showToast(strings.greatIdea(name))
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
                        quality = quality,
                        typeId = typeId.takeIf { !isNote && kind == InteractionKind.OTHER }
                    )
                }
                SpheresStore.showToast(
                    when {
                        isNote -> strings.notedFor(name)
                        isGroup -> strings.groupSaved(selectedPeople.size)
                        else -> strings.interactionSaved(name)
                    }
                )
                SpheresStore.closeSheet()
            }
        }
    }

    val others = selectedPeople.size - 2
    val titleText = when {
        isNote && isGift && noteList?.addLabel != noteList?.name -> strings.giftFor(name)
        isNote && noteList != null -> "${noteList.name} · $name"
        isNote -> strings.noteAbout(name)
        others == 0 -> strings.youAndTwo(name, firstName(selectedPeople[1].name))
        others > 0 -> strings.youAndMore(name, others + 1)
        else -> strings.youAnd(name)
    }
    val lastAt = remember(state.entries, targetIds) {
        state.entries.filter { it.personId in targetIds && !it.kind.isNote }.maxOfOrNull { it.at }
    }
    val subtitle = when {
        existing != null -> when (existing.origin) {
            EntryOrigin.CALL_DETECTION -> strings.detectedAutomatically
            EntryOrigin.ASSISTANT -> strings.addedByAssistant
            null -> relativeDays(existing.at).replaceFirstChar { it.uppercase() }
        }
        isNote -> strings.littleThings
        isGroup -> strings.theMoreTheMerrier
        lastAt == null -> strings.yourFirstOne
        else -> if (sameDay(lastAt, currentTimeMillis())) strings.alreadyTalkedToday else strings.lastTimeWas(relativeDays(lastAt))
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
                activity = if (isNote) noteOptions.firstOrNull { it.value == noteChoice }?.icon
                    else kindOptions.firstOrNull { it.value == pickedKind }?.icon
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
                ).readable(titleText)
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

        if (isNote && existing != null) {
            // Stays a note
        } else if (isNote) {
            Tiles(
                options = noteOptions,
                selected = noteChoice,
                onSelect = { noteType = it },
                most = if (noteOptions.size > 2) 3 else 4
            )
        } else {
            Tiles(
                options = kindOptions,
                selected = pickedKind,
                onSelect = { picked ->
                    if (picked == pickedKind) {
                        kind = InteractionKind.OTHER
                        typeId = null
                    } else if (isBuiltInType(picked)) {
                        kind = InteractionKind.fromValue(picked)
                        typeId = null
                    } else {
                        kind = InteractionKind.OTHER
                        typeId = picked
                    }
                }
            )

            Question(strings.howWasIt) {
                MoodPicker(value = quality, onChange = { quality = it })
            }

            Question(strings.whenWasIt) {
                val pickDate = rememberDatePicker(initialDateMillis = dateMillis) {
                    dateMillis = it
                    whenChoice = "pick"
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val strong = remember { labelColors(Amber) }
                    listOf(
                        "today" to strings.today,
                        "yesterday" to strings.yesterday,
                        "pick" to if (whenChoice == "pick") formatDay(dateMillis) else strings.earlier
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
                !isNote -> strings.anyStories
                noteList != null -> exampleFor(noteList.id)
                noteChoice == "note" -> strings.exampleNote
                else -> strings.makeSmile(name)
            },
            minLines = if (isNote && noteChoice == "note") 4 else 2,
            modifier = Modifier.autoFocus(enabled = isNote && existing == null)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton(
                text = strings.save,
                icon = IconName.HEART,
                size = ButtonSize.LG,
                fullWidth = true,
                enabled = person != null && (!isNote || text.isNotBlank()),
                onClick = save
            )
            if (existing != null) {
                DeleteButton(if (isNote) strings.deleteNote else strings.deleteInteraction, onClick = {
                    SpheresStore.closeSheet()
                    SpheresStore.deleteEntry(existing.id)
                })
            }
        }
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
    Scene(accent) {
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
internal fun Question(text: String, content: @Composable () -> Unit) {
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
private fun <T> Tiles(options: List<TileOption<T>>, selected: T, onSelect: (T) -> Unit, most: Int = 4) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tileRows(options, most).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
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
