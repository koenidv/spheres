package de.koenidv.spheres.ui.components

import de.koenidv.spheres.domain.OTHER_TYPE
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.EntryKind
import de.koenidv.spheres.domain.EntryOrigin
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.domain.origin
import de.koenidv.spheres.domain.type
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.tintColor

private val KIND_ICON = mapOf(
    EntryKind.CHECKIN to IconName.CHECK,
    EntryKind.MEET to IconName.COFFEE,
    EntryKind.CALL to IconName.PHONE,
    EntryKind.MESSAGE to IconName.MESSAGE,
    EntryKind.OTHER to IconName.SPARKLE,
    EntryKind.NOTE to IconName.NOTE
)

private val EntryKind.label: String
    get() = when (this) {
        EntryKind.CHECKIN -> strings.checkInKind
        EntryKind.MEET -> strings.metUp
        EntryKind.CALL -> strings.call
        EntryKind.MESSAGE -> strings.chat
        EntryKind.OTHER -> strings.interaction
        EntryKind.NOTE -> strings.note
    }

private val KIND_COLOR = mapOf(
    EntryKind.CHECKIN to Amber,
    EntryKind.MEET to WeeklyPink,
    EntryKind.CALL to QuarterlyBlue,
    EntryKind.MESSAGE to HalfYearlyGreen,
    EntryKind.OTHER to MonthlyPurple,
    EntryKind.NOTE to Color(0xFF9A9A9A)
)

/** What to call this. "Other" only makes sense next to the rest, so it's an "Interaction" here. */
internal fun entryLabel(entry: Entry): String =
    entry.type?.takeIf { it != OTHER_TYPE }?.label ?: entry.kind.label

/** Says that this wasn't logged by hand. */
@Composable
private fun OriginLine(origin: EntryOrigin) {
    val (icon, text, color) = when (origin) {
        EntryOrigin.CALL_DETECTION -> Triple(IconName.PHONE, strings.detectedAutomatically, QuarterlyBlue)
        EntryOrigin.ASSISTANT -> Triple(IconName.SPARKLE, strings.addedByAssistant, MonthlyPurple)
    }
    val strong = remember(color) { labelColors(color).fill }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        PixelIcon(name = icon, size = 14.dp, tint = strong)
        Text(
            text = text,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = strong
            )
        )
    }
}

/** Something that was logged. Tapping it opens it for editing. With [person] it says who it's about. */
@Composable
fun EntryRow(entry: Entry, person: Person? = null, onPersonClick: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .contextMenu(MenuSubject.OfEntry(entry.id, withPerson = person != null))
            .hoverHighlight()
            .clickable { SpheresStore.openSheet(SheetState.EditEntry(entry.id)) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (person != null) {
            Box(modifier = Modifier.handCursor().clickable(onClickLabel = strings.openNamed(person.name), onClick = onPersonClick).padding(end = 6.dp, bottom = 4.dp)) {
                PersonAvatar(person = person, colorHex = intervalInfo(person.intervalDays).color, size = 44.dp)
                KindIcon(entry, 22.dp, Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp))
            }
        } else {
            KindIcon(entry, 36.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            if (person != null) {
                Text(
                    text = person.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = Ink
                    )
                )
            }
            Text(
                text = "${entryLabel(entry)} · ${relativeDays(entry.at)}",
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = Muted
                )
            )
            entry.origin?.let { OriginLine(it) }
            if (entry.text.isNotBlank()) {
                Text(
                    text = entry.text,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = Ink
                    )
                )
            }
        }
        entry.quality?.let { MoodFace(quality = it, size = 24.dp) }
    }
}

@Composable
private fun KindIcon(entry: Entry, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val own = entry.type
    val color = own?.let { parseHexColor(it.color) } ?: KIND_COLOR[entry.kind] ?: MonthlyPurple
    Box(
        modifier = modifier.size(size).pixelFill(PxClipShape, tintColor(color, 24)),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(name = own?.let { iconNamed(it.icon) } ?: KIND_ICON[entry.kind] ?: IconName.SPARKLE, size = if (size > 30.dp) 20.dp else 14.dp, tint = labelColors(color).fill)
    }
}
