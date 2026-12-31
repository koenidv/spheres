package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.SheetForm
import de.koenidv.spheres.ui.components.HoldBackWhile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.defaultAvatarConfig
import de.koenidv.spheres.ui.components.randomAvatarConfig
import de.koenidv.spheres.ui.theme.MonthlyPurple

/** The accent of the user themselves, wherever they show up. */
internal const val MY_COLOR = "#9d7ce7"

/** Shapes the user's own face, with the same options as for everyone else. */
@Composable
fun MyFaceSheet() {
    val name = remember { SpheresStore.state.value.user?.name ?: strings.you }
    // What they look like without any changes
    val own = remember { defaultAvatarConfig(name) }
    val before = remember { SpheresStore.state.value.profile.avatar ?: own }
    var face by remember { mutableStateOf(before) }
    HoldBackWhile(face != before)

    SheetForm {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Scene(MonthlyPurple) {
                PixelAvatar(name = name, colorHex = MY_COLOR, size = 148.dp, config = face)
                SceneButton(IconName.SPARKLE, strings.shuffle, Modifier.align(Alignment.TopEnd)) {
                    haptic()
                    face = randomAvatarConfig()
                }
            }
            FaceOptions(name, MY_COLOR, face) { face = it }
            PixelButton(text = strings.save, size = ButtonSize.LG, fullWidth = true, onClick = {
                haptic(Haptic.SUCCESS)
                if (face != before) SpheresStore.saveMyFace(face.takeIf { it != own })
                SpheresStore.closeSheet()
            })
        }
    }
}
