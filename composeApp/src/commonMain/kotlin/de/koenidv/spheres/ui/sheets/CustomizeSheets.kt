package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.domain.listCardKey
import de.koenidv.spheres.domain.CARD_DETAILS
import de.koenidv.spheres.domain.CARD_ABOUT
import de.koenidv.spheres.domain.CARD_BIRTHDAY
import de.koenidv.spheres.ui.theme.readable
import de.koenidv.spheres.domain.type
import de.koenidv.spheres.domain.GIFTS_LIST
import de.koenidv.spheres.ui.components.DeleteDialog
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.CustomList
import de.koenidv.spheres.domain.CustomRhythm
import de.koenidv.spheres.domain.Customization
import de.koenidv.spheres.domain.InteractionType
import de.koenidv.spheres.domain.RhythmUnit
import de.koenidv.spheres.domain.SPHERE_COLORS
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.exampleFor
import de.koenidv.spheres.domain.rhythmText
import de.koenidv.spheres.domain.rhythmUnits
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.platform.randomUuid
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ColorField
import de.koenidv.spheres.ui.components.DeleteButton
import de.koenidv.spheres.ui.components.Field
import de.koenidv.spheres.ui.components.HoldBackWhile
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PICKABLE_ICONS
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PixelSwitch
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.PixelToggle
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.Segmented
import de.koenidv.spheres.ui.components.SegmentedOption
import de.koenidv.spheres.ui.components.SheetForm
import de.koenidv.spheres.ui.components.autoFocus
import de.koenidv.spheres.ui.components.iconNamed
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.ui.screens.LookIcon
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor

// ---- What's on a person's page ----


internal class PersonCard(val key: String, val label: String, val icon: IconName, val color: Color)

/** Every card a person's page can have, in the order the user wants them. */
internal fun personCards(c: Customization): List<PersonCard> {
    val all = listOf(PersonCard(CARD_BIRTHDAY, "Birthday", IconName.CAKE, Amber)) + c.lists.map { PersonCard(listCardKey(it.id), it.name, iconNamed(it.icon), parseHexColor(it.color)) } + listOf(
        PersonCard(CARD_ABOUT, "About", IconName.HEART, MonthlyPurple),
        PersonCard(CARD_DETAILS, "Details", IconName.USER, QuarterlyBlue),
    )
    return all.sortedBy { card -> c.cardOrder.indexOf(card.key).let { if (it < 0) Int.MAX_VALUE else it } }
}

/** Cards to drag into place and to switch on or off. Every change counts right away. */
@Composable
fun PersonPageSheet() {
    val state by SpheresStore.state.collectAsState()
    val custom = state.customization
    val cards = personCards(custom)
    val byKey = cards.associateBy { it.key }
    var order by remember(cards.map { it.key }) { mutableStateOf(cards.map { it.key }) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }

    val rowHeight = 56.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val step = rowHeight + 8.dp
    val stepPx = with(LocalDensity.current) { step.toPx() }
    fun save() = SpheresStore.customize { it.copy(cardOrder = order) }
    fun move(key: String, by: Int): Boolean {
        val from = order.indexOf(key)
        val to = from + by
        if (to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    SheetForm {
        Text(
            text = "Drag to rearrange. Cards you switch off wait at the bottom of the page until there's something on them.",
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
        )
        Box(modifier = Modifier.fillMaxWidth().height(step * order.size)) {
            order.forEachIndexed { index, cardKey ->
                val card = byKey[cardKey] ?: return@forEachIndexed
                key(cardKey) {
                    val held = dragged == cardKey
                    val y by animateDpAsState(step * index, if (held) snap() else spring(stiffness = 700f, dampingRatio = 0.85f))
                    val hidden = cardKey in custom.quietCards
                    Row(
                        modifier = Modifier
                            .zIndex(if (held) 1f else 0f)
                            .offset(y = y)
                            .graphicsLayer { translationY = if (held) dragY else 0f }
                            .fillMaxWidth()
                            .height(rowHeight)
                            .pixelFill(PxClipShape, if (hidden) FieldBg else tintColor(card.color, if (held) 40 else 20))
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = rowHeight)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .semantics {
                                    contentDescription = "Move ${card.label}"
                                    customActions = listOf(
                                        CustomAccessibilityAction("Move up") { move(cardKey, -1).also { if (it) save() } },
                                        CustomAccessibilityAction("Move down") { move(cardKey, 1).also { if (it) save() } }
                                    )
                                }
                                .pointerInput(cardKey, stepPx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            dragged = cardKey
                                            dragY = 0f
                                            haptic()
                                        },
                                        onDragEnd = {
                                            dragged = null
                                            save()
                                        },
                                        onDragCancel = {
                                            dragged = null
                                            save()
                                        }
                                    ) { change, amount ->
                                        change.consume()
                                        dragY += amount.y
                                        while (dragY > stepPx / 2 && move(cardKey, 1)) {
                                            dragY -= stepPx
                                            haptic()
                                        }
                                        while (dragY < -stepPx / 2 && move(cardKey, -1)) {
                                            dragY += stepPx
                                            haptic()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) { PixelIcon(name = IconName.HANDLE, size = 18.dp, tint = Ink.copy(alpha = 0.35f)) }
                        PixelIcon(name = card.icon, size = 22.dp, tint = if (hidden) Ink.copy(alpha = 0.3f) else labelColors(card.color).fill)
                        Text(
                            text = card.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontFamily = SansFontFamily(),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                color = if (hidden) Ink.copy(alpha = 0.45f) else Ink
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        PixelSwitch(on = !hidden, label = "Show ${card.label}", onChange = { show ->
                            haptic(if (show) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                            SpheresStore.customize { it.copy(quietCards = if (show) it.quietCards - cardKey else it.quietCards - cardKey + cardKey) }
                        })
                    }
                }
            }
        }
        PixelButton(text = "Done", size = ButtonSize.LG, fullWidth = true, onClick = { SpheresStore.closeSheet() })
    }
}

private val MORE_DETAILS = listOf("Job", "Partner", "Kids", "Pets", "Allergies", "Favourite food", "Coffee order", "Hobbies", "Shoe size", "How we met")

/** What everyone's page asks for. Every change counts right away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailSuggestionsSheet() {
    val state by SpheresStore.state.collectAsState()
    val picked = state.customization.detailSuggestions
    var own by remember { mutableStateOf("") }
    // Those that were typed stay in view after they're switched off, until the sheet closes
    var shown by remember { mutableStateOf((MORE_DETAILS + picked).distinctBy { it.lowercase() }) }
    HoldBackWhile(own.isNotBlank())

    fun add() {
        val label = own.trim()
        if (label.isEmpty()) return
        val known = shown.firstOrNull { it.equals(label, ignoreCase = true) }
        if (known == null) shown = shown + label
        haptic(Haptic.TOGGLE_ON)
        SpheresStore.customize { c -> c.copy(detailSuggestions = c.detailSuggestions - (known ?: label) + (known ?: label)) }
        own = ""
    }

    SheetForm {
        Text(
            text = "Pick what matters to you. It's at the bottom of everyone's page until you fill it in.",
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (label in shown) {
                val on = label in picked
                PixelToggle(label = label, on = on, color = QuarterlyBlue, onToggle = {
                    SpheresStore.customize { c -> c.copy(detailSuggestions = if (on) c.detailSuggestions - label else c.detailSuggestions + label) }
                })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelTextInput(value = own, onValueChange = { own = it }, placeholder = "Something else…", modifier = Modifier.weight(1f), keyboardActions = KeyboardActions(onDone = { add() }))
            if (own.isNotBlank()) SmallAction(IconName.PLUS, "Add", onClick = ::add)
        }
        PixelButton(text = "Done", size = ButtonSize.LG, fullWidth = true, onClick = {
            add()
            SpheresStore.closeSheet()
        })
    }
}

// ---- Things with a name, an icon and a color ----

/** How it's going to look, above the form. */
@Composable
private fun LookPreview(icon: IconName, color: Color, title: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().pixelFill(PxClipShape, tintColor(color, 22)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LookIcon(icon, color, size = 52.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 22.sp, lineHeight = 28.sp, color = Ink).readable(title)
            )
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Ink.copy(alpha = 0.65f))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconField(value: String, color: Color, onChange: (String) -> Unit) {
    val strong = remember(color) { labelColors(color) }
    Field(label = "Icon") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (icon in PICKABLE_ICONS) {
                val selected = iconNamed(value) == icon
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = icon.name.lowercase() }
                        .selectable(
                            selected = selected,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton,
                            onClick = {
                                if (!selected) haptic()
                                onChange(icon.name.lowercase())
                            }
                        )
                        .pixelFill(PxClipShape, if (selected) strong.fill else FieldBg),
                    contentAlignment = Alignment.Center
                ) { PixelIcon(name = icon, size = 24.dp, tint = if (selected) strong.text else Ink.copy(alpha = 0.6f)) }
            }
        }
    }
}

@Composable
private fun SaveAndDelete(saveLabel: String, canSave: Boolean, onSave: () -> Unit, deleteLabel: String, deleteTitle: String, deleteText: String, onDelete: (() -> Unit)?) {
    var asking by remember { mutableStateOf(false) }
    if (asking && onDelete != null) DeleteDialog(deleteTitle, deleteText, deleteLabel, onCancel = { asking = false }, onConfirm = {
        asking = false
        SpheresStore.closeSheet()
        onDelete()
    })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(text = saveLabel, size = ButtonSize.LG, fullWidth = true, enabled = canSave, modifier = Modifier.alpha(if (canSave) 1f else 0.35f), onClick = {
            haptic(Haptic.SUCCESS)
            SpheresStore.closeSheet()
            onSave()
        })
        if (onDelete != null) DeleteButton(deleteLabel, onClick = { asking = true })
    }
}

/** The colour that's used the least so far. */
private fun nextColor(used: List<String>): String = SPHERE_COLORS.minBy { c -> used.count { it == c } }

@Composable
fun ListSheet(sheet: SheetState.ListEdit) {
    val before = remember { SpheresStore.state.value.customization }
    val existing = remember { before.lists.firstOrNull { it.id == sheet.listId } }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var icon by remember { mutableStateOf(existing?.icon ?: "star") }
    var color by remember { mutableStateOf(existing?.color ?: nextColor(before.lists.map { it.color })) }
    HoldBackWhile(name != existing?.name.orEmpty())

    SheetForm {
        LookPreview(iconNamed(icon), parseHexColor(color), name.ifBlank { "Your list" }, if (existing != null) exampleFor(existing.id) else "On everyone's page")
        PixelTextInput(value = name, onValueChange = { name = it }, placeholder = "Books to swap", modifier = Modifier.autoFocus(enabled = existing == null))
        IconField(icon, parseHexColor(color)) { icon = it }
        ColorField(value = color, onChange = { color = it })
        SaveAndDelete(
            saveLabel = if (existing != null) "Save" else "Add list",
            canSave = name.isNotBlank(),
            onSave = {
                val next = CustomList(existing?.id ?: randomUuid(), name.trim(), icon, color)
                if (next != existing && SpheresStore.customize { c ->
                        c.copy(lists = if (existing == null) c.lists + next else c.lists.map { if (it.id == next.id) next else it })
                    }) SpheresStore.showToast(if (existing != null) "Saved" else "${next.name} is now on everyone's page")
            },
            deleteLabel = "Delete list",
            deleteTitle = "Delete ${existing?.name}?",
            deleteText = remember {
                val state = SpheresStore.state.value
                val count = if (sheet.listId == GIFTS_LIST) state.people.sumOf { it.gifts.size } else state.items.count { it.listId == sheet.listId }
                when (count) {
                    0 -> "There's nothing on it yet."
                    1 -> "The one thing on it will be deleted too."
                    else -> "All $count things on it will be deleted too, for everyone."
                }
            },
            onDelete = existing?.let { { SpheresStore.deleteList(it) } }
        )
    }
}

@Composable
fun InteractionTypeSheet(sheet: SheetState.InteractionTypeEdit) {
    val before = remember { SpheresStore.state.value.customization }
    val existing = remember { before.interactionTypes.firstOrNull { it.id == sheet.typeId } }
    var name by remember { mutableStateOf(existing?.label.orEmpty()) }
    var icon by remember { mutableStateOf(existing?.icon ?: "game") }
    var color by remember { mutableStateOf(existing?.color ?: nextColor(before.interactionTypes.map { it.color })) }
    HoldBackWhile(name != existing?.label.orEmpty())

    SheetForm {
        LookPreview(iconNamed(icon), parseHexColor(color), name.ifBlank { "Your interaction" }, "When you log an interaction")
        PixelTextInput(value = name, onValueChange = { name = it }, placeholder = "Game night", modifier = Modifier.autoFocus(enabled = existing == null))
        IconField(icon, parseHexColor(color)) { icon = it }
        ColorField(value = color, onChange = { color = it })
        SaveAndDelete(
            saveLabel = if (existing != null) "Save" else "Add type",
            canSave = name.isNotBlank(),
            onSave = {
                val next = InteractionType(existing?.id ?: randomUuid(), name.trim(), icon, color)
                if (next != existing && SpheresStore.customize { c ->
                        c.copy(interactionTypes = if (existing == null) c.interactionTypes + next else c.interactionTypes.map { if (it.id == next.id) next else it })
                    }) SpheresStore.showToast(if (existing != null) "Saved" else "You can log ${next.label} now")
            },
            deleteLabel = "Delete type",
            deleteTitle = "Delete ${existing?.label}?",
            deleteText = remember {
                when (val count = SpheresStore.state.value.entries.count { it.type?.id == sheet.typeId }) {
                    0 -> "You haven't logged anything with it yet."
                    1 -> "The interaction you logged with it stays."
                    else -> "The $count interactions you logged with it stay."
                }
            },
            onDelete = existing?.let { type ->
                {
                    // What was logged with it stays, as a plain interaction
                    val index = before.interactionTypes.indexOf(type)
                    SpheresStore.customize { c -> c.copy(interactionTypes = c.interactionTypes.filter { it.id != type.id }) }
                    SpheresStore.showToast("${type.label} deleted") {
                        SpheresStore.customize { c -> c.copy(interactionTypes = c.interactionTypes.filter { it.id != type.id }.let { it.take(index) + type + it.drop(index) }) }
                    }
                }
            }
        )
    }
}

/** What the server takes at most. */
private const val MOST_DAYS = 3650

@Composable
fun RhythmSheet(sheet: SheetState.RhythmEdit) {
    val existing = remember { allRhythms.firstOrNull { it.days == sheet.days }?.let { CustomRhythm(it.days, it.label, it.color) } }
    val start = remember { rhythmUnits(existing?.days ?: 21) }
    var count by remember { mutableStateOf(start.first) }
    var unit by remember { mutableStateOf(start.second) }
    var name by remember { mutableStateOf(existing?.label?.takeIf { it != rhythmText(existing.days) }.orEmpty()) }
    var color by remember { mutableStateOf(existing?.color ?: "#8bc34a") }
    HoldBackWhile(name.isNotBlank() && name != existing?.label)

    val days = count * unit.days
    fun change(newCount: Int, newUnit: RhythmUnit = unit) {
        unit = newUnit
        count = newCount.coerceIn(1, minOf(99, MOST_DAYS / newUnit.days))
    }
    val taken = remember(days) { allRhythms.firstOrNull { it.days == days && it.days != existing?.days } }

    SheetForm {
        LookPreview(IconName.CLOCK, parseHexColor(color), name.ifBlank { rhythmText(days) }, if (name.isBlank()) "A ring of its own on your radar" else rhythmText(days))
        Question("How often?") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    PixelIconButton(icon = IconName.MINUS, onClick = {
                        haptic()
                        change(count - 1)
                    })
                    Text(
                        text = "$count",
                        style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 48.sp, color = Ink, textAlign = TextAlign.Center),
                        modifier = Modifier.widthIn(min = 72.dp)
                    )
                    PixelIconButton(icon = IconName.PLUS, onClick = {
                        haptic()
                        change(count + 1)
                    })
                }
                Segmented(
                    options = RhythmUnit.entries.map { SegmentedOption(it, if (count == 1) it.one.replaceFirstChar(Char::uppercase) else it.one.replaceFirstChar(Char::uppercase) + "s") },
                    value = unit,
                    onChange = { change(count, it) }
                )
                if (taken != null) Text(
                    text = "You already have that one, it's called ${taken.label}.",
                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted)
                )
            }
        }
        Field(label = "Name (optional)") {
            PixelTextInput(value = name, onValueChange = { name = it }, placeholder = rhythmText(days))
        }
        ColorField(value = color, onChange = { color = it })
        SaveAndDelete(
            saveLabel = if (existing != null) "Save" else "Add rhythm",
            canSave = taken == null,
            onSave = {
                val next = CustomRhythm(days, name.trim().ifEmpty { rhythmText(days) }, color)
                if (next != existing) SpheresStore.saveRhythm(existing, next)
            },
            deleteLabel = "Delete rhythm",
            deleteTitle = "Delete ${existing?.label}?",
            deleteText = remember {
                when (val count = SpheresStore.state.value.people.count { it.intervalDays == sheet.days }) {
                    0 -> "Nobody has this rhythm."
                    1 -> "One person has this rhythm. They'll keep it, but move to the closest ring on your radar."
                    else -> "$count people have this rhythm. They'll keep it, but move to the closest ring on your radar."
                }
            },
            // The radar needs at least one
            onDelete = existing?.takeIf { allRhythms.size > 1 }?.let { { SpheresStore.deleteRhythm(it) } }
        )
    }
}
