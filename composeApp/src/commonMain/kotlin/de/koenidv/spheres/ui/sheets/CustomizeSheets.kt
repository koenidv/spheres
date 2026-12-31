package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.handCursor
import de.koenidv.spheres.domain.DETAILS_BLOCK
import de.koenidv.spheres.ui.components.TileLabel
import de.koenidv.spheres.ui.components.Tile
import de.koenidv.spheres.domain.isDefaultBlock
import de.koenidv.spheres.domain.BIRTHDAY_BLOCK
import de.koenidv.spheres.domain.DetailField
import de.koenidv.spheres.domain.BlockType
import de.koenidv.spheres.domain.Block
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
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, color = Ink)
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
    Field(label = strings.icon) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (icon in PICKABLE_ICONS) {
                val selected = iconNamed(value) == icon
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = icon.name.lowercase() }
                        .handCursor().selectable(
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

private val NEW_BLOCKS get() = listOf(
    Triple(BlockType.LIST, IconName.CHECKLIST, strings.listHint),
    Triple(BlockType.DATE, IconName.CALENDAR, strings.dateHint),
    Triple(BlockType.TEXT, IconName.NOTE, strings.textHint),
)

/** A block on everyone's page: how it looks, when it's there, and for the details what to ask for. */
@Composable
fun BlockSheet(sheet: SheetState.BlockEdit) {
    val before = remember { SpheresStore.state.value.customization }
    val existing = remember { before.blocks.firstOrNull { it.id == sheet.blockId } }
    var type by remember { mutableStateOf(existing?.kind ?: BlockType.LIST) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var icon by remember { mutableStateOf(existing?.icon ?: "star") }
    var color by remember { mutableStateOf(existing?.color ?: nextColor(before.blocks.map { it.color })) }
    var always by remember { mutableStateOf(existing?.always ?: true) }
    var details by remember { mutableStateOf(before.details) }
    HoldBackWhile(
        if (existing == null) name.isNotBlank()
        else name != existing.name || icon != existing.icon || color != existing.color || always != existing.always || details != before.details
    )

    SheetForm {
        LookPreview(iconNamed(icon), parseHexColor(color), name.ifBlank { strings.yourBlock(type) }, if (always) strings.alwaysOnPage else strings.onPageOnceFilled)
        if (existing == null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((option, optionIcon, _) in NEW_BLOCKS) {
                    val on = option == type
                    Tile(
                        on = on,
                        fill = if (on) Ink else FieldBg,
                        shadow = if (on) Ink.copy(alpha = 0.5f) else Ink.copy(alpha = 0.12f),
                        onClick = { type = option },
                        modifier = Modifier.weight(1f)
                    ) {
                        PixelIcon(name = optionIcon, size = 28.dp, tint = if (on) Color.White else Ink)
                        TileLabel(option.label, if (on) Color.White else Ink)
                    }
                }
            }
            Text(
                text = NEW_BLOCKS.first { it.first == type }.third,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted)
            )
        }
        PixelTextInput(
            value = name,
            onValueChange = { name = it },
            placeholder = when (type) {
                BlockType.LIST -> strings.exampleListName
                BlockType.DATE -> strings.nameDay
                else -> strings.exampleTextName
            },
            modifier = Modifier.autoFocus(enabled = existing == null)
        )
        if (type == BlockType.DETAILS) {
            // What has a block of its own doesn't have to be asked for here as well
            fun taken(label: String) = before.blocks.any { it.name.equals(label, ignoreCase = true) }
            Text(
                text = strings.detailsOffered,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted)
            )
            DetailFields(strings.thingsToKnow, MORE_DETAILS.filter { !taken(it) }, date = false, details, strings.somethingElseHint) { details = it }
            DetailFields(strings.daysToRemember, MORE_DAYS.filter { !taken(it) }, date = true, details, strings.anotherDayHint) { details = it }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.alwaysShow,
                    style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Ink)
                )
                Text(
                    text = strings.alwaysShowText,
                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted)
                )
            }
            PixelSwitch(on = always, label = strings.alwaysShow, onChange = {
                haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                always = it
            })
        }
        IconField(icon, parseHexColor(color)) { icon = it }
        ColorField(value = color, onChange = { color = it })
        val kept = existing != null && isDefaultBlock(existing.id)
        SaveAndDelete(
            saveLabel = if (existing != null) strings.save else strings.addBlock(type),
            canSave = name.isNotBlank(),
            onSave = {
                val next = Block(existing?.id ?: randomUuid(), existing?.type ?: type.value, name.trim(), icon, color, always)
                if ((next != existing || details != before.details) && SpheresStore.customize { c ->
                        c.copy(blocks = if (existing == null) c.blocks + next else c.blocks.map { if (it.id == next.id) next else it }, details = details)
                    }) SpheresStore.showToast(if (existing != null) strings.saved else addedText(next))
            },
            deleteLabel = if (kept) strings.removeFromPage else strings.deleteBlock,
            deleteTitle = if (kept) strings.removeBlockTitle else strings.deleteBlockTitle,
            deleteText = remember {
                val state = SpheresStore.state.value
                val count = state.items.count { it.listId == sheet.blockId } + state.dates.count { it.blockId == sheet.blockId }
                when {
                    sheet.blockId == BIRTHDAY_BLOCK -> strings.removeBirthdays
                    sheet.blockId == DETAILS_BLOCK -> strings.removeDetails
                    kept -> strings.removeKept
                    else -> strings.deleteBlockText(count)
                }
            },
            onDelete = existing?.let { { SpheresStore.removeBlock(it) } }
        )
    }
}

internal fun addedText(block: Block) = if (block.always) strings.blockOnPages(block.name) else strings.blockAddable(block.name)

private val MORE_DETAILS get() = with(strings) { listOf(howWeMet, partner, kids, pets, work, hometown, hobbies, favouriteFood, allergies, dreamTrip) }
private val MORE_DAYS get() = with(strings) { listOf(weddingAnniversary, nameDay, workAnniversary) }

/** Picks what to ask for in the details, either texts or days. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailFields(title: String, suggestions: List<String>, date: Boolean, fields: List<DetailField>, placeholder: String, onChange: (List<DetailField>) -> Unit) {
    val picked = fields.filter { it.date == date }.map { it.label }
    var own by remember { mutableStateOf("") }
    // Those that were typed stay in view after they're switched off, until the sheet closes
    var shown by remember { mutableStateOf((suggestions + picked).distinctBy { it.lowercase() }) }

    fun add() {
        val label = own.trim()
        if (label.isEmpty()) return
        val known = shown.firstOrNull { it.equals(label, ignoreCase = true) } ?: label.also { shown = shown + it }
        haptic(Haptic.TOGGLE_ON)
        if (known !in picked) onChange(fields + DetailField(known, date))
        own = ""
    }

    Question(title) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (label in shown) {
                    PixelToggle(label = label, on = label in picked, color = if (date) Amber else QuarterlyBlue, onToggle = { on ->
                        onChange(if (on) fields + DetailField(label, date) else fields.filter { it.date != date || it.label != label })
                    })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelTextInput(value = own, onValueChange = { own = it }, placeholder = placeholder, modifier = Modifier.weight(1f), keyboardActions = KeyboardActions(onDone = { add() }))
                if (own.isNotBlank()) SmallAction(IconName.PLUS, strings.add, onClick = ::add)
            }
        }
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
        LookPreview(iconNamed(icon), parseHexColor(color), name.ifBlank { strings.yourInteraction }, strings.whenYouLog)
        PixelTextInput(value = name, onValueChange = { name = it }, placeholder = strings.gameNight, modifier = Modifier.autoFocus(enabled = existing == null))
        IconField(icon, parseHexColor(color)) { icon = it }
        ColorField(value = color, onChange = { color = it })
        SaveAndDelete(
            saveLabel = if (existing != null) strings.save else strings.addType,
            canSave = name.isNotBlank(),
            onSave = {
                val next = InteractionType(existing?.id ?: randomUuid(), name.trim(), icon, color)
                if (next != existing && SpheresStore.customize { c ->
                        c.copy(interactionTypes = if (existing == null) c.interactionTypes + next else c.interactionTypes.map { if (it.id == next.id) next else it })
                    }) SpheresStore.showToast(if (existing != null) strings.saved else strings.canLogNow(next.label))
            },
            deleteLabel = strings.deleteType,
            deleteTitle = strings.deleteTypeTitle,
            deleteText = remember {
                strings.deleteTypeText(SpheresStore.state.value.entries.count { it.type?.id == sheet.typeId })
            },
            onDelete = existing?.let { type ->
                {
                    // What was logged with it stays, as a plain interaction
                    val index = before.interactionTypes.indexOf(type)
                    SpheresStore.customize { c -> c.copy(interactionTypes = c.interactionTypes.filter { it.id != type.id }) }
                    SpheresStore.showToast(strings.deletedNamed(type.label)) {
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
    var name by remember { mutableStateOf(existing?.label ?: rhythmText(21)) }
    var color by remember { mutableStateOf(existing?.color ?: "#8bc34a") }
    HoldBackWhile(existing != null && (name != existing.label || count * unit.days != existing.days || color != existing.color))

    val days = count * unit.days
    fun change(newCount: Int, newUnit: RhythmUnit = unit) {
        // The name goes along, unless it's their own
        val named = name.isNotBlank() && name.trim() != rhythmText(count * unit.days)
        unit = newUnit
        count = newCount.coerceIn(1, minOf(99, MOST_DAYS / newUnit.days))
        if (!named) name = rhythmText(count * unit.days)
    }
    val taken = remember(days) { allRhythms.firstOrNull { it.days == days && it.days != existing?.days } }

    SheetForm {
        LookPreview(IconName.CLOCK, parseHexColor(color), name.ifBlank { rhythmText(days) }, if (name.isBlank() || name.trim() == rhythmText(days)) strings.ownRing else rhythmText(days))
        Field(label = strings.nameLabel) {
            PixelTextInput(value = name, onValueChange = { name = it }, placeholder = rhythmText(days))
        }
        Question(strings.howOften) {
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
                    options = RhythmUnit.entries.map { SegmentedOption(it, strings.unitName(it, count).replaceFirstChar(Char::uppercase)) },
                    value = unit,
                    onChange = { change(count, it) }
                )
                if (taken != null) Text(
                    text = strings.rhythmTaken(taken.label),
                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted)
                )
            }
        }
        ColorField(value = color, onChange = { color = it })
        SaveAndDelete(
            saveLabel = if (existing != null) strings.save else strings.addRhythm,
            canSave = taken == null,
            onSave = {
                val next = CustomRhythm(days, name.trim().ifEmpty { rhythmText(days) }, color)
                if (next != existing) SpheresStore.saveRhythm(existing, next)
            },
            deleteLabel = strings.deleteRhythm,
            deleteTitle = strings.deleteRhythmTitle,
            deleteText = remember {
                strings.deleteRhythmText(SpheresStore.state.value.people.count { it.intervalDays == sheet.days })
            },
            // The radar needs at least one
            onDelete = existing?.takeIf { allRhythms.size > 1 }?.let { { SpheresStore.deleteRhythm(it) } }
        )
    }
}
