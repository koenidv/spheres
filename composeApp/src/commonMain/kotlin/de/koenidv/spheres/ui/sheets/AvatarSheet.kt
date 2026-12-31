package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.handCursor
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import de.koenidv.spheres.domain.AvatarConfig
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.components.AVATAR_HAIRS
import de.koenidv.spheres.ui.components.AVATAR_SKINS
import de.koenidv.spheres.ui.components.GlassesStyle
import de.koenidv.spheres.ui.components.HairStyle
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelAvatar
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.TileLabel
import de.koenidv.spheres.ui.components.pixelClickable
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink

/** Shapes the pixel face. Every option shows the face it makes, and is applied right away. */
@Composable
internal fun FaceOptions(name: String, accentHex: String, face: AvatarConfig, onChange: (AvatarConfig) -> Unit) {
    val bald = face.hairStyle == HairStyle.BALD.id
    // Picking a hair colour gives a bald face its hair back
    var lastHair by remember { mutableStateOf(HairStyle.SHORT.id) }
    if (!bald) face.hairStyle?.let { lastHair = it }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Question(strings.skin) {
            OptionRow {
                AVATAR_SKINS.forEachIndexed { i, color ->
                    Swatch(color, strings.skinNumber(i + 1), face.skin == i) { onChange(face.copy(skin = i)) }
                }
            }
        }
        Question(strings.hair) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionRow {
                    HairStyle.entries.forEach { style ->
                        FaceOption(name, accentHex, face.copy(hairStyle = style.id), style.label, face.hairStyle == style.id, onChange)
                    }
                }
                OptionRow(Modifier.alpha(if (bald) 0.4f else 1f)) {
                    AVATAR_HAIRS.forEachIndexed { i, color ->
                        Swatch(color, strings.hairColor(i + 1), !bald && face.hairColor == i) {
                            onChange(face.copy(hairColor = i, hairStyle = if (bald) lastHair else face.hairStyle))
                        }
                    }
                }
            }
        }
        Question(strings.glasses) {
            OptionRow {
                val current = face.glasses ?: GlassesStyle.NONE.id
                GlassesStyle.entries.forEach { style ->
                    FaceOption(name, accentHex, face.copy(glasses = style.id), style.label, current == style.id, onChange)
                }
                // As big as the hair options above
                Spacer(Modifier.weight((HairStyle.entries.size - GlassesStyle.entries.size).toFloat()))
            }
        }
    }
}

@Composable
private fun OptionRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun RowScope.FaceOption(
    name: String,
    accentHex: String,
    config: AvatarConfig,
    label: String,
    selected: Boolean,
    onChange: (AvatarConfig) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .option(label, selected) { onChange(config) }
            .aspectRatio(1f)
            .pixelFill(PxClipShape, FieldBg)
            .then(if (selected) Modifier.border(2.dp, Ink, PxClipShape) else Modifier),
        contentAlignment = Alignment.BottomCenter
    ) {
        PixelAvatar(name = name, colorHex = accentHex, size = maxWidth - 8.dp, config = config, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
private fun RowScope.Swatch(color: Color, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .option(label, selected, onClick)
            .heightIn(min = 36.dp)
            .then(if (selected) Modifier.border(2.dp, Ink, PxClipShape).padding(4.dp) else Modifier)
            .heightIn(min = 28.dp)
            .pixelFill(PxClipShape, color)
    )
}

@Composable
private fun Modifier.option(label: String, selected: Boolean, onClick: () -> Unit): Modifier =
    semantics { contentDescription = label }.handCursor().selectable(
        selected = selected,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        role = Role.RadioButton,
        onClick = {
            haptic()
            onClick()
        }
    )

/** A quiet button with an icon, for something to do next to the main button. */
@Composable
internal fun SmallAction(icon: IconName, label: String, modifier: Modifier = Modifier, tint: Color = Ink, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .widthIn(min = 44.dp)
            .pixelClickable(PxClipShape, FieldBg, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        // The usual plus is made for big buttons
        PixelIcon(name = if (icon == IconName.PLUS) IconName.PLUS_THIN else icon, size = 16.dp, tint = tint)
        TileLabel(label, Ink)
    }
}
