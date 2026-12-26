package de.koenidv.spheres.ui.components

import de.koenidv.spheres.ui.theme.readable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.SPHERE_COLORS
import de.koenidv.spheres.domain.SocialEvent
import de.koenidv.spheres.domain.Sphere
import de.koenidv.spheres.domain.formatDay
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.theme.CardBg
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor

// Things that show up in more than one place, so they look and behave the same everywhere.

/** Space between the parts of a form in a sheet. */
val FormGap = 20.dp

/** Space between rows and cards in a list. */
val ListGap = 8.dp

/** The parts of a form in a sheet, from top to bottom. */
@Composable
fun SheetForm(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(FormGap),
        content = content
    )
}

/** For what's less important than a [PixelButton], such as "Not now". */
@Composable
fun PixelTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Ink.copy(alpha = 0.65f),
    icon: IconName? = null,
    enabled: Boolean = true
) {
    val shown = if (enabled) color else color.copy(alpha = 0.35f)
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .pixelClickable(PxClipShape, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (icon != null) PixelIcon(name = icon, size = 16.dp, tint = shown)
        FitText(
            text = text,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp, color = shown)
        )
    }
}

/**
 * Deletes right away. Whatever it deletes has to offer an undo. What can't be undone, or changes things for
 * everyone at once, asks first with a [DeleteDialog].
 */
@Composable
fun DeleteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    PixelTextButton(
        text = text,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = DangerText,
        icon = IconName.TRASH,
        enabled = enabled
    )
}

@Composable
fun PixelSwitch(on: Boolean, label: String, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val knob by animateDpAsState(targetValue = if (on) 28.dp else 4.dp, animationSpec = tween(150))
    Box(
        modifier = modifier
            .size(width = 56.dp, height = 32.dp)
            .toggleable(
                value = on,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onChange
            )
            .semantics { contentDescription = label }
            .pixelFill(PxClipShape, if (on) Ink else Color(0xFFD9D9D9))
    ) {
        Box(modifier = Modifier.offset(x = knob, y = 4.dp).size(24.dp).pixelFill(PxClipShape, Color.White))
    }
}

/** Reaches over the margins of what it's in, by [margin] on both sides. */
fun Modifier.bleed(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** The top of a screen that was opened from another one. */
@Composable
fun BackHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    right: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PixelIconButton(icon = IconName.BACK, onClick = onBack)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FitText(
                text = title,
                style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 28.sp, lineHeight = 34.sp, color = Ink),
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }
            )
            badge?.invoke()
        }
        right?.invoke()
    }
}

/** Above a part of a screen. */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    right: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp).heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title.uppercase(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 18.sp, letterSpacing = 0.5.sp, color = Muted),
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }
            )
            if (count != null) {
                Box(modifier = Modifier.pixelFill(PxClipShape, FieldBg).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = count.toString(),
                        style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Ink.copy(alpha = 0.6f))
                    )
                }
            }
        }
        right?.invoke()
    }
}

/** Says what belongs in a list while there's nothing in it. */
@Composable
fun ListHint(text: String) {
    PixelPanel {
        Text(text = text, style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted))
    }
}

/** With the price behind it, if it can be bought on this device. */
fun withPrice(text: String, price: String): String = if (price.isBlank()) text else "$text · $price"

/** At the end of a row that opens something. */
@Composable
fun RowChevron() {
    PixelIcon(name = IconName.CHEVRON_RIGHT, size = 20.dp, tint = Ink.copy(alpha = 0.4f))
}

/** Someone in a list, opening their page. */
@Composable
fun PersonRow(
    person: Person,
    subtitle: String,
    score: Int?,
    onClick: () -> Unit,
    subtitleColor: Color = Muted,
    menu: MenuSubject = MenuSubject.OfPerson(person.id)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pixelFill(PxClipShape, CardBg)
            .hoverHighlight()
            .then(if (LocalSelectedPersonId.current == person.id) Modifier.border(2.dp, Ink, PxClipShape) else Modifier)
            .contextMenu(menu)
            .pixelClickable(PxClipShape, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PersonAvatar(person = person, colorHex = intervalInfo(person.intervalDays).color, size = 44.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = person.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp, color = Ink),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (score != null) HealthRing(score = score)
            }
            Text(
                text = subtitle,
                maxLines = if (LocalDensity.current.fontScale > 1.2f) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = subtitleColor)
            )
        }
        RowChevron()
    }
}

/** A tiny label in the colour of its sphere or event. */
@Composable
fun MiniTag(label: String, color: Color) {
    Box(
        modifier = Modifier.heightIn(min = 20.dp).pixelFill(PxClipShape, tintColor(color, 60)).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Ink)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventCard(event: SocialEvent, metCount: Int, tags: List<Sphere>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val eventColor = parseHexColor(event.color)
    PixelPanel(modifier = modifier.contextMenu(MenuSubject.OfEvent(event.id)), color = eventColor, raised = true, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(44.dp).pixelFill(PxClipShape, Color.White), contentAlignment = Alignment.Center) {
                PixelIcon(name = IconName.PARTY, size = 26.dp, tint = eventColor)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.name,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Ink)
                )
                Text(
                    text = "${formatDay(event.date)} · $metCount met",
                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Ink.copy(alpha = 0.6f))
                )
                if (tags.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (t in tags) MiniTag(label = t.name, color = parseHexColor(t.color))
                    }
                }
            }
            RowChevron()
        }
    }
}

/** The colour of a sphere or event. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorField(value: String, onChange: (String) -> Unit) {
    Field(label = "Color") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SPHERE_COLORS.forEachIndexed { i, hex ->
                val selected = value == hex
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = "Color ${i + 1}" }
                        .selectable(
                            selected = selected,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton,
                            onClick = {
                                if (!selected) haptic()
                                onChange(hex)
                            }
                        )
                        .then(if (selected) Modifier.border(2.dp, Ink, PxClipShape).padding(4.dp) else Modifier)
                        .pixelFill(PxClipShape, parseHexColor(hex))
                )
            }
        }
    }
}

/** A small window for a question or a bit of information. */
@Composable
fun PixelAlert(title: String, onDismiss: () -> Unit, maxWidth: Dp = 400.dp, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .pixelFill(PanelClipShape, Color.White)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 20.sp, lineHeight = 26.sp, color = Ink).readable(title),
                modifier = Modifier.semantics { heading() }
            )
            content()
        }
    }
}

/** Asks before something is deleted. [text] says what happens to everything that depends on it. */
@Composable
fun DeleteDialog(title: String, text: String, confirmLabel: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    PixelAlert(title, onDismiss = onCancel) {
        Text(
            text = text,
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
        )
        Spacer(modifier = Modifier.height(4.dp))
        PixelButton(
            text = confirmLabel,
            icon = IconName.TRASH,
            variant = ButtonVariant.DANGER,
            size = ButtonSize.LG,
            fullWidth = true,
            onClick = onConfirm
        )
        PixelTextButton("Cancel", modifier = Modifier.fillMaxWidth(), onClick = onCancel)
    }
}

/** A short list of choices below the button that opens it. */
@Composable
fun PixelDropdown(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        shape = PanelClipShape,
        containerColor = Color.White,
        content = content
    )
}

@Composable
fun PixelDropdownItem(text: String, selected: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Ink)
            )
        },
        trailingIcon = if (selected) {
            { PixelIcon(name = IconName.CHECK, size = 18.dp, tint = Ink) }
        } else null,
        onClick = onClick
    )
}
