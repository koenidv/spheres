package de.koenidv.spheres.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.Fact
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
            placeholder = "What are they like? What do they love?",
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
        deleteLabel = "Delete idea",
        onDelete = if (gift == null) null else {
            {
                SpheresStore.updatePerson(person.id) { p -> p.copy(gifts = p.gifts.filter { it.id != gift.id }) }
                SpheresStore.showToast("Deleted") {
                    SpheresStore.updatePerson(person.id) { p -> p.copy(gifts = p.gifts + gift) }
                }
            }
        }
    ) {
        PixelTextArea(
            value = text,
            onValueChange = { text = it },
            placeholder = "What would make ${firstName(person.name)} smile?",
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
    var label by remember { mutableStateOf(fact?.label.orEmpty()) }
    var value by remember { mutableStateOf(fact?.value.orEmpty()) }
    // Changes when a suggestion was picked, to go on with what it's about
    var labelPicked by remember { mutableStateOf(false) }
    QuickForm(
        changed = label != fact?.label.orEmpty() || value != fact?.value.orEmpty(),
        canSave = value.isNotBlank(),
        onSave = {
            val next = Fact(id = fact?.id ?: randomUuid(), label = label.trim().ifEmpty { "Detail" }, value = value.trim())
            SpheresStore.updatePerson(person.id) { p ->
                p.copy(facts = if (fact == null) p.facts + next else p.facts.map { if (it.id == next.id) next else it })
            }
        },
        deleteLabel = "Delete detail",
        onDelete = if (fact == null) null else {
            {
                SpheresStore.updatePerson(person.id) { p -> p.copy(facts = p.facts.filter { it.id != fact.id }) }
                SpheresStore.showToast("Deleted") {
                    SpheresStore.updatePerson(person.id) { p -> p.copy(facts = p.facts + fact) }
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelTextInput(
                value = label,
                onValueChange = { label = it },
                placeholder = "What is it about?",
                modifier = Modifier.autoFocus(enabled = fact == null)
            )
            val suggestions = remember {
                SUGGESTED_FACTS.filter { s -> person.facts.none { it.label.trim().equals(s, ignoreCase = true) } }
            }
            if (fact == null && label.isBlank() && suggestions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { s ->
                        Chip(label = s, onClick = {
                            label = s
                            labelPicked = true
                        })
                    }
                }
            }
            PixelTextArea(
                value = value,
                onValueChange = { value = it },
                placeholder = "What should you remember?",
                minLines = 2,
                modifier = Modifier.autoFocus(enabled = fact != null || labelPicked)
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        content()
        PixelButton(
            text = "Save",
            size = ButtonSize.LG,
            fullWidth = true,
            enabled = canSave,
            onClick = {
                haptic(Haptic.SUCCESS)
                if (changed) onSave()
                SpheresStore.closeSheet()
            }
        )
        if (onDelete != null) {
            DeleteLink(text = deleteLabel, enabled = true) {
                SpheresStore.closeSheet()
                onDelete()
            }
        }
    }
}
