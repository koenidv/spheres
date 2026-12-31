package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.components.DeleteButton
import de.koenidv.spheres.ui.components.ColorField
import de.koenidv.spheres.ui.components.SheetForm
import de.koenidv.spheres.ui.components.HoldBackWhile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.SPHERE_COLORS
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.Field
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelTextArea
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.autoFocus

@Composable
fun SphereSheet(
    sheet: SheetState.SphereEdit
) {
    val state by SpheresStore.state.collectAsState()
    val existing = state.spheres.firstOrNull { it.id == sheet.sphereId }

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var color by remember { mutableStateOf(existing?.color ?: SPHERE_COLORS[3]) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    HoldBackWhile(name != existing?.name.orEmpty() || note != existing?.note.orEmpty())

    val save = {
        val n = name.trim()
        if (n.isNotEmpty()) {
            haptic(Haptic.SUCCESS)
            if (existing != null) {
                SpheresStore.updateSphere(id = existing.id, name = n, color = color, note = note.trim())
                SpheresStore.showToast(strings.saved)
                SpheresStore.closeSheet()
            } else {
                SpheresStore.addSphere(name = n, color = color, note = note.trim())
                SpheresStore.closeSheet()
                SpheresStore.showToast(strings.addedName(n))
            }
        }
    }

    SheetForm {
        PixelTextInput(
            value = name,
            onValueChange = { name = it },
            placeholder = strings.sphereName,
            modifier = Modifier.autoFocus(enabled = existing == null)
        )

        ColorField(value = color, onChange = { color = it })

        Field(label = strings.noteOptional) {
            PixelTextArea(
                value = note,
                onValueChange = { note = it }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton(
                text = if (existing != null) strings.save else strings.addSphere,
                size = ButtonSize.LG,
                fullWidth = true,
                enabled = name.isNotBlank(),
                onClick = save
            )
            if (existing != null) {
                // The page of the sphere leaves by itself
                DeleteButton(strings.deleteSphere, onClick = {
                    SpheresStore.closeSheet()
                    SpheresStore.deleteSphere(existing.id)
                })
            }
        }
    }
}
