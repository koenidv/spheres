package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.domain.detailsToAsk
import de.koenidv.spheres.domain.contentId
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.DeleteButton
import de.koenidv.spheres.ui.components.SheetForm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.domain.DAY
import de.koenidv.spheres.domain.Fact
import de.koenidv.spheres.domain.ImportantDate
import de.koenidv.spheres.domain.ListItem
import de.koenidv.spheres.domain.asBirthday
import de.koenidv.spheres.domain.birthdayToEpochMillis
import de.koenidv.spheres.domain.epochMillisToBirthday
import de.koenidv.spheres.domain.exampleFor
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.ui.components.DatePickerField
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.rememberDatePicker
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.domain.Gift
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.platform.randomUuid
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.HoldBackWhile
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelTextArea
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.autoFocus

/** As they were when the sheet opened, so nothing changes while it closes. */
@Composable
private fun rememberPerson(id: String): Person? =
    remember(id) { SpheresStore.state.value.people.firstOrNull { it.id == id } }

@Composable
fun AboutSheet(sheet: SheetState.AboutEdit) {
    val person = rememberPerson(sheet.personId) ?: return
    var text by remember { mutableStateOf(person.note) }
    QuickForm(
        changed = text != person.note,
        canSave = true,
        onSave = { SpheresStore.updatePerson(person.id) { it.copy(note = text.trim()) } }
    ) {
        PixelTextArea(
            value = text,
            onValueChange = { text = it },
            placeholder = strings.exampleAbout,
            minLines = 4,
            maxLines = 10,
            modifier = Modifier.autoFocus()
        )
    }
}

@Composable
fun GiftSheet(sheet: SheetState.GiftEdit) {
    val person = rememberPerson(sheet.personId) ?: return
    val gift = remember { person.gifts.firstOrNull { it.id == sheet.giftId } }
    var text by remember { mutableStateOf(gift?.text.orEmpty()) }
    QuickForm(
        changed = text != gift?.text.orEmpty(),
        canSave = text.isNotBlank(),
        onSave = {
            val clean = text.trim()
            SpheresStore.updatePerson(person.id) { p ->
                p.copy(
                    gifts = if (gift == null) p.gifts + Gift(id = randomUuid(), text = clean)
                    else p.gifts.map { if (it.id == gift.id) it.copy(text = clean) else it }
                )
            }
        },
        deleteLabel = strings.deleteGiftIdea,
        onDelete = if (gift == null) null else {
            { SpheresStore.deleteGift(person.id, gift) }
        }
    ) {
        PixelTextArea(
            value = text,
            onValueChange = { text = it },
            placeholder = strings.makeSmile(firstName(person.name)),
            minLines = 2,
            modifier = Modifier.autoFocus()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FactSheet(sheet: SheetState.FactEdit) {
    val person = rememberPerson(sheet.personId) ?: return
    val fact = remember { person.facts.firstOrNull { it.id == sheet.factId } }
    var label by remember { mutableStateOf(fact?.label ?: sheet.label.orEmpty()) }
    var value by remember { mutableStateOf(fact?.value.orEmpty()) }
    // Changes when a suggestion was picked, to go on with what it's about
    var labelPicked by remember { mutableStateOf(false) }
    QuickForm(
        changed = label != (fact?.label ?: sheet.label.orEmpty()) || value != fact?.value.orEmpty(),
        canSave = value.isNotBlank(),
        onSave = {
            val next = Fact(id = fact?.id ?: randomUuid(), label = label.trim().ifEmpty { strings.detail }, value = value.trim())
            SpheresStore.updatePerson(person.id) { p ->
                p.copy(facts = if (fact == null) p.facts + next else p.facts.map { if (it.id == next.id) next else it })
            }
        },
        deleteLabel = strings.deleteDetail,
        onDelete = if (fact == null) null else {
            { SpheresStore.deleteFact(person.id, fact) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelTextInput(
                value = label,
                onValueChange = { label = it },
                placeholder = strings.whatIsItAbout,
                modifier = Modifier.autoFocus(enabled = fact == null && sheet.label == null)
            )
            val suggestions = remember {
                val state = SpheresStore.state.value
                val known = person.facts.map { it.label } + state.dates.filter { it.personId == person.id }.map { it.label }
                state.customization.detailsToAsk.filter { d -> known.none { it.trim().equals(d.label, ignoreCase = true) } && (!d.date || state.isUnlimited) }
            }
            if (fact == null && label.isBlank() && suggestions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { field ->
                        Chip(label = field.label, onClick = {
                            if (field.date) SpheresStore.openSheet(SheetState.DateEdit(person.id, label = field.label))
                            else {
                                label = field.label
                                labelPicked = true
                            }
                        })
                    }
                }
            }
            PixelTextArea(
                value = value,
                onValueChange = { value = it },
                placeholder = strings.whatToRemember,
                minLines = 2,
                modifier = Modifier.autoFocus(enabled = fact != null || sheet.label != null || labelPicked)
            )
        }
    }
}

/** Something on one of the user's lists, and the day it's for. */
@Composable
fun ItemSheet(sheet: SheetState.ItemEdit) {
    val item = remember { SpheresStore.state.value.items.firstOrNull { it.id == sheet.itemId } }
    var text by remember { mutableStateOf(item?.text.orEmpty()) }
    var dueAt by remember { mutableStateOf(item?.dueAt) }
    QuickForm(
        changed = text != item?.text.orEmpty() || dueAt != item?.dueAt,
        canSave = text.isNotBlank(),
        onSave = {
            SpheresStore.saveItem(
                item?.copy(text = text.trim(), dueAt = dueAt)
                    ?: ListItem(randomUuid(), sheet.personId, sheet.listId, text.trim(), dueAt = dueAt, createdAt = currentTimeMillis())
            )
        },
        deleteLabel = strings.delete,
        onDelete = item?.let { { SpheresStore.deleteItem(it) } }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelTextArea(
                value = text,
                onValueChange = { text = it },
                placeholder = exampleFor(sheet.listId),
                minLines = 2,
                modifier = Modifier.autoFocus()
            )
            val due = dueAt
            if (due == null) {
                val pickDay = rememberDatePicker(initialDateMillis = currentTimeMillis() + 7 * DAY) { dueAt = it }
                SmallAction(IconName.CALENDAR, strings.remindOnADay, onClick = pickDay)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DatePickerField(dateMillis = due, onDateSelected = { dueAt = it }, modifier = Modifier.weight(1f))
                    PixelIconButton(icon = IconName.CLOSE, onClick = { dueAt = null }, tint = Ink.copy(alpha = 0.45f))
                }
            }
        }
    }
}

private val SUGGESTED_DATES get() = with(strings) { listOf(weddingAnniversary, nameDay, childsBirthday, dayWeMet) }

/** What someone has in a text block. Without a text there's nothing to keep. */
@Composable
fun TextSheet(sheet: SheetState.TextEdit) {
    val id = contentId(sheet.blockId, sheet.personId)
    val item = remember { SpheresStore.state.value.items.firstOrNull { it.id == id } }
    var text by remember { mutableStateOf(item?.text.orEmpty()) }
    QuickForm(
        changed = text != item?.text.orEmpty(),
        canSave = text.isNotBlank(),
        onSave = {
            SpheresStore.saveItem(
                item?.copy(text = text.trim()) ?: ListItem(id, sheet.personId, sheet.blockId, text.trim(), createdAt = currentTimeMillis())
            )
        },
        deleteLabel = strings.delete,
        onDelete = item?.let { { SpheresStore.deleteItem(it) } }
    ) {
        PixelTextArea(
            value = text,
            onValueChange = { text = it },
            placeholder = exampleFor(sheet.blockId),
            minLines = 4,
            maxLines = 10,
            modifier = Modifier.autoFocus()
        )
    }
}

/** A day that comes around every year. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DateSheet(sheet: SheetState.DateEdit) {
    val date = remember { SpheresStore.state.value.dates.firstOrNull { it.id == sheet.dateId } }
    val dayBefore = remember { date?.let { birthdayToEpochMillis(it.asBirthday()) } }
    // The block says what it is
    val block = remember { SpheresStore.state.value.customization.blocks.firstOrNull { it.id == (date?.blockId ?: sheet.blockId) } }
    val labelBefore = block?.name ?: date?.label ?: sheet.label.orEmpty()
    var label by remember { mutableStateOf(labelBefore) }
    var day by remember { mutableStateOf(dayBefore) }
    QuickForm(
        changed = label != labelBefore || day != dayBefore,
        canSave = label.isNotBlank() && day != null,
        onSave = {
            // Without a year, only a newly picked day brings one
            val picked = if (day == dayBefore && date != null) date.asBirthday() else epochMillisToBirthday(day!!)
            SpheresStore.saveDate(
                ImportantDate(
                    id = date?.id ?: block?.let { contentId(it.id, sheet.personId) } ?: randomUuid(),
                    personId = sheet.personId,
                    label = label.trim(),
                    month = picked.month,
                    day = picked.day,
                    year = picked.year,
                    blockId = block?.id,
                    createdAt = date?.createdAt ?: currentTimeMillis()
                )
            )
        },
        deleteLabel = strings.deleteDate,
        onDelete = date?.let { { SpheresStore.deleteDate(it) } }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (block == null && sheet.label == null) PixelTextInput(
                value = label,
                onValueChange = { label = it },
                placeholder = strings.whatHappens,
                modifier = Modifier.autoFocus(enabled = date == null)
            )
            if (label.isBlank()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SUGGESTED_DATES.forEach { s -> Chip(label = s, onClick = { label = s }) }
                }
            }
            val shown = day
            if (shown == null) {
                val pickDay = rememberDatePicker(initialDateMillis = currentTimeMillis()) { day = it }
                SmallAction(IconName.CALENDAR, strings.pickTheDay, onClick = pickDay)
            } else {
                DatePickerField(dateMillis = shown, onDateSelected = { day = it })
            }
            Text(
                text = strings.yearlyReminder,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted)
            )
        }
    }
}

/** One small thing to change, without the whole edit sheet around it. */
@Composable
private fun QuickForm(
    changed: Boolean,
    canSave: Boolean,
    onSave: () -> Unit,
    deleteLabel: String = "",
    onDelete: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    HoldBackWhile(changed)
    SheetForm {
        content()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton(
                text = strings.save,
                size = ButtonSize.LG,
                fullWidth = true,
                enabled = canSave,
                onClick = {
                    haptic(Haptic.SUCCESS)
                    if (changed) {
                        onSave()
                        SpheresStore.showToast(strings.saved)
                    }
                    SpheresStore.closeSheet()
                }
            )
            if (onDelete != null) {
                DeleteButton(deleteLabel, onClick = {
                    SpheresStore.closeSheet()
                    onDelete()
                })
            }
        }
    }
}
