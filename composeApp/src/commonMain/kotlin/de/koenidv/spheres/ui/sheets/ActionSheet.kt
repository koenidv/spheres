package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.mixColors
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.components.FitText
import de.koenidv.spheres.ui.components.TileLabel
import de.koenidv.spheres.ui.components.Tile
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.text.font.FontWeight
import de.koenidv.spheres.ui.components.pixelFill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.FREE_CONNECTIONS_LIMIT
import de.koenidv.spheres.domain.FREE_SPHERES_LIMIT
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.domain.entriesByPerson
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PersonAvatar
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.tintColor

@Composable
fun ActionSheet(
    onNavigate: (String) -> Unit
) {
    val state by SpheresStore.state.collectAsState()
    val people = state.people
    val entries = state.entries

    val quick = remember(people, entries) {
        val by = entriesByPerson(entries)
        people
            .mapNotNull { p ->
                val cs = contactScore(p, by[p.id]) ?: return@mapNotNull null
                p to cs
            }
            .sortedByDescending { it.second.priority }
            .take(5)
            .map { it.first }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BigTile(strings.logInteraction, strings.youSawSomeone, IconName.CHAT, WeeklyPink, Modifier.weight(1f)) {
                SpheresStore.openSheet(SheetState.PickPerson(LogMode.INTERACTION))
            }
            BigTile(strings.note, strings.jotSomethingDown, IconName.NOTE, MonthlyPurple, Modifier.weight(1f)) {
                SpheresStore.openSheet(SheetState.PickPerson(LogMode.NOTE))
            }
        }

        if (quick.isNotEmpty()) {
            Question(strings.justTalkedTo) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quick.forEach { person ->
                        val accent = parseHexColor(intervalInfo(person.intervalDays).color)
                        Tile(
                            on = false,
                            fill = tintColor(accent, 16),
                            shadow = tintColor(accent, 40),
                            isOption = false,
                            modifier = Modifier.weight(1f),
                            onClick = { SpheresStore.openSheet(SheetState.Log(personId = person.id, mode = LogMode.INTERACTION)) }
                        ) {
                            PersonAvatar(person = person, colorHex = intervalInfo(person.intervalDays).color, size = 52.dp)
                            TileLabel(firstName(person.name), Ink)
                        }
                    }
                }
            }
        }

        Question(strings.somethingNew) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NewTile(
                    strings.person, IconName.USER, QuarterlyBlue, Modifier.weight(1f),
                    used = people.size, limit = FREE_CONNECTIONS_LIMIT.takeIf { !state.isUnlimited }
                ) { SpheresStore.openSheet(SheetState.AddPerson()) }
                NewTile(
                    strings.sphere, IconName.USERS, HalfYearlyGreen, Modifier.weight(1f),
                    used = state.spheres.size, limit = FREE_SPHERES_LIMIT.takeIf { !state.isUnlimited }
                ) { SpheresStore.openSheet(SheetState.SphereEdit(null)) }
                NewTile(strings.event, IconName.PARTY, Amber, Modifier.weight(1f)) {
                    val id = SpheresStore.addEvent()
                    SpheresStore.closeSheet()
                    onNavigate("/events/$id")
                }
            }
        }
    }
}

@Composable
private fun BigTile(label: String, hint: String, icon: IconName, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Tile(
        on = false,
        fill = tintColor(color, 30),
        shadow = tintColor(color, 65),
        isOption = false,
        modifier = modifier.fillMaxHeight(),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier.padding(top = 8.dp).size(64.dp).pixelFill(PxClipShape, Color.White),
            contentAlignment = Alignment.Center
        ) {
            PixelIcon(name = icon, size = 36.dp, tint = labelColors(color).fill)
        }
        Column(
            modifier = Modifier.padding(horizontal = 6.dp).padding(top = 4.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FitText(
                text = label,
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Ink)
            )
            Text(
                text = hint,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 13.sp, lineHeight = 18.sp, color = Ink.copy(alpha = 0.6f), textAlign = TextAlign.Center)
            )
        }
    }
}

/** [limit] is only set while there is one. */
@Composable
private fun NewTile(
    label: String,
    icon: IconName,
    color: Color,
    modifier: Modifier,
    used: Int = 0,
    limit: Int? = null,
    onClick: () -> Unit
) {
    Tile(
        on = false,
        fill = tintColor(color, 18),
        shadow = tintColor(color, 45),
        isOption = false,
        modifier = modifier.fillMaxHeight(),
        onClick = onClick
    ) {
        PixelIcon(name = icon, size = 28.dp, tint = mixColors(labelColors(color).fill, Ink, 0.85f))
        TileLabel(label, Ink)
        if (limit != null) {
            Text(
                text = strings.xOfY(used, limit),
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = if (used >= limit) DangerText else Ink.copy(alpha = 0.55f)
                )
            )
        }
    }
}
