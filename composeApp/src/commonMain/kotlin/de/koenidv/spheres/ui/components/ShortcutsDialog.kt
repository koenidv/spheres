package de.koenidv.spheres.ui.components

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.platform.isWebPlatform
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Line
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.SansFontFamily

private data class ShortcutRow(val keys: List<String>, val label: String)
private data class ShortcutGroup(val title: String, val rows: List<ShortcutRow>)

private fun shortcutGroups(web: Boolean): List<ShortcutGroup> {
    val mod = "⌘"
    return if (web) listOf(
        ShortcutGroup(strings.create, listOf(
            ShortcutRow(listOf("N"), strings.newPerson),
            ShortcutRow(listOf("L"), strings.logInteraction),
        )),
        ShortcutGroup(strings.goTo, listOf(
            ShortcutRow(listOf("G", "R"), strings.radar),
            ShortcutRow(listOf("G", "D"), strings.due),
            ShortcutRow(listOf("G", "S"), strings.spheres),
            ShortcutRow(listOf("G", "M"), strings.map),
            ShortcutRow(listOf("/"), strings.searchPeople),
            ShortcutRow(listOf(","), strings.settings),
        )),
        ShortcutGroup(strings.navigate, listOf(
            ShortcutRow(listOf("↑", "↓"), strings.moveThroughList),
            ShortcutRow(listOf("Esc"), strings.closeOrBack),
            ShortcutRow(listOf("?"), strings.showThisList),
        )),
    ) else listOf(
        ShortcutGroup(strings.create, listOf(
            ShortcutRow(listOf(mod, "N"), strings.newPerson),
            ShortcutRow(listOf(mod, "L"), strings.logInteraction),
        )),
        ShortcutGroup(strings.goTo, listOf(
            ShortcutRow(listOf(mod, "1"), strings.radar),
            ShortcutRow(listOf(mod, "2"), strings.due),
            ShortcutRow(listOf(mod, "3"), strings.spheres),
            ShortcutRow(listOf(mod, "4"), strings.map),
            ShortcutRow(listOf(mod, "F"), strings.searchPeople),
            ShortcutRow(listOf(mod, ","), strings.settings),
        )),
        ShortcutGroup(strings.navigate, listOf(
            ShortcutRow(listOf("↑", "↓"), strings.moveThroughList),
            ShortcutRow(listOf("Esc"), strings.closeOrBack),
        )),
    )
}

@Composable
private fun KeyCap(text: String) {
    Box(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .widthIn(min = 28.dp)
            .clip(PxClipShape)
            .background(Line)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Ink)
        )
    }
}

@Composable
fun ShortcutsDialog(onClose: () -> Unit) {
    PixelAlert(strings.keyboardShortcuts, onDismiss = onClose, maxWidth = 440.dp) {
        Text(
            text = if (isWebPlatform) {
                strings.shortcutsWebHint
            } else {
                strings.shortcutsHint
            },
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
        )
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            shortcutGroups(isWebPlatform).forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = group.title.uppercase(),
                        style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.6.sp, color = Muted)
                    )
                    group.rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.label,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, color = Ink)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.keys.forEach { KeyCap(it) }
                            }
                        }
                    }
                }
            }
        }
        PixelButton(text = strings.gotIt, size = ButtonSize.LG, fullWidth = true, onClick = onClose)
    }
}
