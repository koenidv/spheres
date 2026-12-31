package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.handCursor
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import de.koenidv.spheres.ui.components.DeleteButton
import de.koenidv.spheres.ui.components.ColorField
import de.koenidv.spheres.ui.components.SheetForm
import de.koenidv.spheres.ui.components.HoldBackWhile
import de.koenidv.spheres.ui.components.pixelFill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.PixelToggle
import de.koenidv.spheres.ui.components.Field
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.DatePickerField
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelTextArea
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor

@Composable
fun EventSheet(
    sheet: SheetState.EventEdit
) {
    val state by SpheresStore.state.collectAsState()
    val existing = state.events.firstOrNull { it.id == sheet.eventId } ?: return
    val spheres = state.spheres
    val people = state.people

    var name by remember { mutableStateOf(existing.name) }
    var dateMillis by remember { mutableStateOf(existing.date) }
    var sphereIds by remember { mutableStateOf(existing.sphereIds) }
    var color by remember { mutableStateOf(existing.color) }
    var note by remember { mutableStateOf(existing.note) }
    var alsoPeople by remember { mutableStateOf(false) }
    HoldBackWhile(name != existing.name || note != existing.note)

    val onlyHere = remember(people, existing.id) { SpheresStore.peopleOnlyAt(existing.id).size }

    val toggle = { id: String ->
        sphereIds = if (sphereIds.contains(id)) sphereIds - id else sphereIds + id
    }

    val save = {
        val n = name.trim()
        if (n.isNotEmpty()) {
            haptic(Haptic.SUCCESS)
            SpheresStore.updateEvent(
                id = existing.id,
                name = n,
                date = dateMillis,
                sphereIds = sphereIds,
                color = color,
                note = note.trim()
            )
            SpheresStore.showToast(strings.saved)
            SpheresStore.closeSheet()
        }
    }

    SheetForm {
        PixelTextInput(
            value = name,
            onValueChange = { name = it },
            placeholder = strings.eventName
        )

        Field(label = strings.dateLabel) {
            DatePickerField(
                dateMillis = dateMillis,
                onDateSelected = { dateMillis = it }
            )
        }

        if (spheres.isNotEmpty()) {
            Field(label = strings.spheres) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    spheres.forEach { s ->
                        PixelToggle(
                            label = s.name,
                            color = parseHexColor(s.color),
                            on = sphereIds.contains(s.id),
                            onToggle = { toggle(s.id) }
                        )
                    }
                }
            }
        }

        ColorField(value = color, onChange = { color = it })

        Field(label = strings.noteOptional) {
            PixelTextArea(
                value = note,
                onValueChange = { note = it }
            )
        }

        PixelButton(
            text = strings.save,
            size = ButtonSize.LG,
            fullWidth = true,
            enabled = name.isNotBlank(),
            onClick = save
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onlyHere > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .handCursor().toggleable(value = alsoPeople, role = Role.Checkbox) {
                            haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                            alsoPeople = it
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .pixelFill(PxClipShape, if (alsoPeople) Ink else FieldBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (alsoPeople) {
                            PixelIcon(
                                name = IconName.CHECK,
                                size = 14.dp,
                                tint = Color.White
                            )
                        }
                    }
                    Text(
                        text = strings.alsoDeletePeople(onlyHere),
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontSize = 15.sp,
                            color = Ink
                        )
                    )
                }
            }

            // The page of the event leaves by itself
            DeleteButton(strings.deleteEvent, onClick = {
                SpheresStore.closeSheet()
                SpheresStore.deleteEvent(existing.id, withPeopleOnlyHere = alsoPeople)
            })
        }
    }
}
