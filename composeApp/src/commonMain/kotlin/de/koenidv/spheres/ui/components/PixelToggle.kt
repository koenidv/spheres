package de.koenidv.spheres.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.mixColors

/**
 * In or out, for things that already have a colour of their own. Colour alone can't tell the two apart, so
 * only what's in gets filled, and a box with a tick says it again.
 */
@Composable
fun PixelToggle(
    label: String,
    color: Color,
    on: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** It's in because of an event, so it can't be taken out here. */
    viaEvent: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val strong = remember(color) { labelColors(color) }
    PixelShell(
        modifier = modifier
            .heightIn(min = 44.dp)
            .handCursor().toggleable(
                value = on,
                interactionSource = source,
                indication = null,
                enabled = !viaEvent,
                role = Role.Checkbox,
                onValueChange = {
                    haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                    onToggle(it)
                }
            ),
        fill = if (on) strong.fill else FieldBg,
        shadow = if (on) mixColors(strong.fill, Ink, 0.7f) else Color(0xFFD9D9D9),
        lift = 4.dp,
        isPressed = pressed,
        enabled = !viaEvent
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(Color.White)
                    .border(2.dp, if (on) Color.White else color),
                contentAlignment = Alignment.Center
            ) {
                if (on) {
                    PixelIcon(
                        name = if (viaEvent) IconName.PARTY else IconName.CHECK,
                        size = 14.dp,
                        // Pale colours would hardly show on white
                        tint = if (strong.text == Ink) Ink else strong.fill
                    )
                }
            }
            FitText(
                text = label,
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (on) strong.text else Ink.copy(alpha = 0.7f)
                )
            )
        }
    }
}
