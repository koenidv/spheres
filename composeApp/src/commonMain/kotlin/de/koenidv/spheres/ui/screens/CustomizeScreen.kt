package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.domain.INTERACTION_TYPES
import de.koenidv.spheres.domain.type
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.CustomRhythm
import de.koenidv.spheres.domain.GIFTS_LIST
import de.koenidv.spheres.domain.INTERVALS
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.PaywallReason
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.LIST_TEMPLATES
import de.koenidv.spheres.domain.rhythmText
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.components.BackHeader
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.Card
import de.koenidv.spheres.ui.components.CardLabel
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelPanel
import de.koenidv.spheres.ui.components.PixelSwitch
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.RowChevron
import de.koenidv.spheres.ui.components.StatusBarFade
import de.koenidv.spheres.ui.components.iconNamed
import de.koenidv.spheres.ui.components.pixelClickable
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.ui.components.withPrice
import de.koenidv.spheres.ui.sheets.SmallAction
import de.koenidv.spheres.ui.sheets.personCards
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.strongOnTint
import de.koenidv.spheres.ui.theme.parseHexColor

/** Where people make the app theirs. Everyone may look around, changing something comes with Unlimited. */
@Composable
fun CustomizeScreen(onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by SpheresStore.state.collectAsState()
    val custom = state.customization
    val pageScroll = rememberScrollState()

    Box(modifier = modifier.fillMaxSize().background(Color.White)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(pageScroll)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = LocalBottomChromeInset.current + 16.dp)
        ) {
            BackHeader("Customize", onBack = { onNavigate("..") })
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!state.isUnlimited) LockedPanel(state.unlimitedPrice)

                Group("Lists", IconName.CHECKLIST, WeeklyPink, "Things to keep about everyone.") {
                    for (list in custom.lists) {
                        val open = if (list.id == GIFTS_LIST) state.people.sumOf { p -> p.gifts.count { !it.done } }
                        else state.items.count { it.listId == list.id && !it.done }
                        LookRow(
                            icon = iconNamed(list.icon),
                            color = parseHexColor(list.color),
                            title = list.name,
                            subtitle = when (open) {
                                0 -> "Nothing on it yet"
                                1 -> "1 open thing"
                                else -> "$open open things"
                            }
                        ) { SpheresStore.openSheet(SheetState.ListEdit(list.id)) }
                    }
                    Actions {
                        for (t in LIST_TEMPLATES) {
                            if (custom.lists.any { it.id == t.list.id }) continue
                            SmallAction(iconNamed(t.list.icon), t.list.name) {
                                if (SpheresStore.customize { c -> c.copy(lists = c.lists + t.list) }) {
                                    haptic(Haptic.SUCCESS)
                                    SpheresStore.showToast("${t.list.name} is now on everyone's page")
                                }
                            }
                        }
                        SmallAction(IconName.PLUS, "Your own") { SpheresStore.openSheet(SheetState.ListEdit()) }
                    }
                }

                Group("Person page", IconName.USER, MonthlyPurple, "What you see when you open someone.") {
                    val cards = personCards(custom)
                    val hidden = cards.count { it.key in custom.hiddenCards }
                    LookRow(
                        icon = IconName.HANDLE,
                        color = MonthlyPurple,
                        title = "Cards and their order",
                        subtitle = cards.filter { it.key !in custom.hiddenCards }.joinToString(", ") { it.label } +
                            if (hidden > 0) " · $hidden hidden" else ""
                    ) { SpheresStore.openSheet(SheetState.PersonPage) }
                    LookRow(
                        icon = IconName.EDIT,
                        color = MonthlyPurple,
                        title = "Details to ask for",
                        subtitle = custom.detailSuggestions.joinToString(", ").ifEmpty { "Job, kids, allergies… whatever matters to you" }
                    ) { SpheresStore.openSheet(SheetState.DetailSuggestions) }
                }

                Group("Radar and rhythms", IconName.RADAR, QuarterlyBlue, "How often you want to be in touch.") {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LookIcon(IconName.USERS, QuarterlyBlue)
                        TwoLines("People without a rhythm", "In a quiet outer ring", Modifier.weight(1f))
                        PixelSwitch(on = custom.showUntracked, label = "Show people without a rhythm", onChange = { on ->
                            if (SpheresStore.customize { it.copy(showUntracked = on) }) haptic(if (on) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                        })
                    }
                    for (r in allRhythms) {
                        val count = state.people.count { it.intervalDays == r.days }
                        val people = when (count) {
                            0 -> "Nobody yet"
                            1 -> "1 person"
                            else -> "$count people"
                        }
                        // The built-in names say how often it is, others may not
                        val clear = r.label == rhythmText(r.days) || INTERVALS.any { it.days == r.days && it.label == r.label }
                        LookRow(IconName.CLOCK, parseHexColor(r.color), r.label, if (clear) people else "${rhythmText(r.days)} · $people") {
                            SpheresStore.openSheet(SheetState.RhythmEdit(r.days))
                        }
                    }
                    Actions {
                        for (i in INTERVALS) {
                            if (allRhythms.any { it.days == i.days }) continue
                            SmallAction(IconName.CLOCK, i.label) { SpheresStore.saveRhythm(null, CustomRhythm(i.days, i.label, i.color)) }
                        }
                        SmallAction(IconName.PLUS, "Your own rhythm") { SpheresStore.openSheet(SheetState.RhythmEdit()) }
                    }
                }

                Group("Interactions", IconName.CHAT, HalfYearlyGreen, "The ways you're in touch.") {
                    for (t in custom.interactionTypes) {
                        val count = state.entries.count { it.type?.id == t.id }
                        LookRow(
                            icon = iconNamed(t.icon),
                            color = parseHexColor(t.color),
                            title = t.label,
                            subtitle = when (count) {
                                0 -> "Not logged yet"
                                1 -> "Logged once"
                                else -> "Logged $count times"
                            }
                        ) { SpheresStore.openSheet(SheetState.InteractionTypeEdit(t.id)) }
                    }
                    Actions {
                        for (t in INTERACTION_TYPES) {
                            if (custom.interactionTypes.any { it.id == t.id }) continue
                            SmallAction(iconNamed(t.icon), t.label) {
                                if (SpheresStore.customize { c -> c.copy(interactionTypes = c.interactionTypes + t) }) {
                                    haptic(Haptic.SUCCESS)
                                    SpheresStore.showToast("You can log ${t.label} now")
                                }
                            }
                        }
                        SmallAction(IconName.PLUS, "Your own type") { SpheresStore.openSheet(SheetState.InteractionTypeEdit()) }
                    }
                }
            }
        }
        StatusBarFade(scrolled = { pageScroll.value })
    }
}

@Composable
private fun LockedPanel(price: String) {
    PixelPanel(color = MonthlyPurple, raised = true) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Make it yours",
                    style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 24.sp, lineHeight = 30.sp, color = Ink)
                )
                Text(
                    text = "Have a look around! Changing things here comes with Unlimited.",
                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Ink.copy(alpha = 0.72f))
                )
            }
            PixelButton(
                text = withPrice("Get Unlimited", price),
                icon = IconName.SPARKLE,
                size = ButtonSize.MD,
                fullWidth = true,
                onClick = { SpheresStore.openSheet(SheetState.Paywall(PaywallReason.Customize)) }
            )
        }
    }
}

@Composable
private fun Group(title: String, icon: IconName, color: Color, text: String, content: @Composable ColumnScope.() -> Unit) {
    Card(color = color) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = title, icon = icon, color = color)
            Text(
                text = text,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Ink.copy(alpha = 0.7f)),
                modifier = Modifier.padding(bottom = 8.dp)
            )
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

/** An icon on a tile in its colour. */
@Composable
internal fun LookIcon(icon: IconName, color: Color, size: Dp = 40.dp) {
    Box(modifier = Modifier.size(size).pixelFill(PxClipShape, Color.White), contentAlignment = Alignment.Center) {
        PixelIcon(name = icon, size = size * 0.55f, tint = strongOnTint(color))
    }
}

@Composable
private fun TwoLines(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Ink),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LookRow(icon: IconName, color: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pixelClickable(PxClipShape, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LookIcon(icon, color)
        TwoLines(title, subtitle, Modifier.weight(1f))
        RowChevron()
    }
}
