package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.domain.lists
import de.koenidv.spheres.domain.inUse
import de.koenidv.spheres.domain.has
import de.koenidv.spheres.domain.BIRTHDAY_BLOCK
import de.koenidv.spheres.ui.components.MenuSubject
import de.koenidv.spheres.ui.components.contextMenu
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.MiniTag
import de.koenidv.spheres.ui.components.ListGap
import de.koenidv.spheres.ui.components.SectionTitle
import androidx.compose.ui.platform.LocalDensity
import de.koenidv.spheres.ui.components.StatusBarFade
import androidx.compose.ui.text.font.FontWeight
import de.koenidv.spheres.ui.components.pixelClickable
import de.koenidv.spheres.domain.systemTimeZone
import de.koenidv.spheres.ui.components.hoverHighlight
import de.koenidv.spheres.ui.components.PublishPersonOrder
import de.koenidv.spheres.ui.components.LocalSelectedPersonId
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.DAY
import de.koenidv.spheres.domain.DueInfo
import de.koenidv.spheres.domain.DueStatus
import de.koenidv.spheres.domain.ImportantDate
import de.koenidv.spheres.domain.ListItem
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.asBirthday
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.SocialEvent
import de.koenidv.spheres.domain.Sphere
import de.koenidv.spheres.domain.Suggestion
import de.koenidv.spheres.domain.SuggestionReason
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.domain.dueInfo
import de.koenidv.spheres.domain.entriesByPerson
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.formatBirthday
import de.koenidv.spheres.domain.formatDay
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.domain.keepInTouchSuggestions
import de.koenidv.spheres.domain.nextBirthday
import de.koenidv.spheres.domain.recentBirthday
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.domain.sphereIdsViaEvents
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.HealthRing
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PersonAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelPanel
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.ScreenHeader
import de.koenidv.spheres.ui.components.SwipeAction
import de.koenidv.spheres.ui.components.SwipeRow
import de.koenidv.spheres.ui.components.rememberLiveNow
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor
import kotlinx.datetime.Instant
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.math.floor

private const val CHECK_IN_COLOR = "#3fbf9f"
private const val LATER_COLOR = "#9d7ce7"

private data class CheckRow(val person: Person, val due: DueInfo, val priority: Double)
/** A birthday, or an important date if [date] is set. */
private data class BirthdayRow(val person: Person, val inDays: Int, val turns: Int?, val date: ImportantDate? = null)
private data class ItemRow(val person: Person, val item: ListItem)

private fun startOfToday(now: Long): Long {
    val tz = systemTimeZone()
    return Instant.fromEpochMilliseconds(now).toLocalDateTime(tz).date.atStartOfDayIn(tz).toEpochMilliseconds()
}

private fun dueText(due: DueInfo, label: String): String {
    val n = due.daysLeft
    val whenText = if (due.status == DueStatus.OVERDUE) {
        if (n >= 0) "due today" else "${-n} ${if (-n == 1) "day" else "days"} overdue"
    } else {
        if (n == 1) "due tomorrow" else "due in $n days"
    }
    return "$whenText · $label"
}

private fun followUpText(ts: Long, now: Long = currentTimeMillis()): Pair<String, Color?> {
    val tz = systemTimeZone()
    val todayStart = Instant.fromEpochMilliseconds(now).toLocalDateTime(tz).date.atStartOfDayIn(tz).toEpochMilliseconds()
    val n = floor((ts - todayStart).toDouble() / DAY).toInt()
    return when {
        n < 0 -> Pair("Get back to them · ${-n} ${if (-n == 1) "day" else "days"} overdue", DangerText)
        n == 0 -> Pair("Get back to them today", DangerText)
        n == 1 -> Pair("Get back to them tomorrow", null)
        else -> Pair("Get back to them in $n days", null)
    }
}

@Composable
fun DueScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by SpheresStore.state.collectAsState()
    val people = state.people
    val entries = state.entries
    val spheres = state.spheres
    val events = state.events

    var showAllSuggestions by remember { mutableStateOf(false) }

    val byPerson = remember(entries) { entriesByPerson(entries) }
    val now = rememberLiveNow()

    val overdue = remember(people, byPerson, now) {
        val list = mutableListOf<CheckRow>()
        for (p in people) {
            val due = dueInfo(p, byPerson[p.id], now)
            val cs = contactScore(p, byPerson[p.id], now)
            if (due != null && cs != null && due.status == DueStatus.OVERDUE) {
                list.add(CheckRow(p, due, cs.priority))
            }
        }
        list.sortedWith(compareByDescending<CheckRow> { it.priority }.thenBy { it.due.dueAt })
    }

    val soon = remember(people, byPerson, now) {
        val list = mutableListOf<CheckRow>()
        for (p in people) {
            val due = dueInfo(p, byPerson[p.id], now)
            val cs = contactScore(p, byPerson[p.id], now)
            if (due != null && cs != null && (due.status == DueStatus.SOON || due.daysLeft <= 7) && due.status != DueStatus.OVERDUE) {
                list.add(CheckRow(p, due, cs.priority))
            }
        }
        list.sortedWith(compareByDescending<CheckRow> { it.priority }.thenBy { it.due.dueAt })
    }

    val followUps = remember(people, now) {
        people.filter { it.followUpAt != null && it.followUpAt!! <= now + 7 * DAY }
            .sortedBy { it.followUpAt ?: 0L }
    }

    val birthdays = remember(people, byPerson, state.dates, state.customization, now) {
        val list = mutableListOf<BirthdayRow>()
        for (p in people) {
            val b = p.birthday?.takeIf { state.customization.has(BIRTHDAY_BLOCK) } ?: continue
            val nb = nextBirthday(b, now)
            if (nb.inDays <= 30) {
                list.add(BirthdayRow(p, nb.inDays, nb.turns))
            }
            val rb = recentBirthday(b, now)
            if (rb != null) {
                val hasLoggedSince = (byPerson[p.id] ?: emptyList()).any { !it.kind.isNote && it.at >= rb.date }
                if (!hasLoggedSince) {
                    list.add(BirthdayRow(p, -rb.daysAgo, rb.turned))
                }
            }
        }
        val names = people.associateBy { it.id }
        for (d in state.customization.inUse(state.dates)) {
            val p = names[d.personId] ?: continue
            val nb = nextBirthday(d.asBirthday(), now)
            if (nb.inDays <= 30) list.add(BirthdayRow(p, nb.inDays, nb.turns, d))
        }
        list.sortedBy { it.inDays }
    }

    val listItems = remember(people, state.items, state.customization.lists, now) {
        val byId = people.associateBy { it.id }
        val listIds = state.customization.lists.map { it.id }.toSet()
        val limit = startOfToday(now) + 8 * DAY
        state.items
            .filter { it.dueAt != null && !it.done && it.listId in listIds && it.personId in byId && it.dueAt < limit }
            .sortedBy { it.dueAt }
            .map { ItemRow(byId.getValue(it.personId), it) }
    }

    val suggestions = remember(people, byPerson, now) {
        keepInTouchSuggestions(people, byPerson, now)
    }

    val scores = remember(people, byPerson, now) {
        people.associate { it.id to contactScore(it, byPerson[it.id], now)?.score }
    }

    val waiting = overdue.size + soon.filter { it.due.status == DueStatus.SOON }.size
    val subtitle = if (waiting == 0) {
        "Nobody's waiting. Enjoy your day!"
    } else {
        "$waiting ${if (waiting == 1) "person would" else "people would"} love to hear from you."
    }

    val caughtUp = overdue.isEmpty() && soon.isEmpty() && suggestions.isEmpty() && birthdays.isEmpty() && followUps.isEmpty() && listItems.isEmpty()
    val shownSuggestions = if (showAllSuggestions) suggestions else suggestions.take(4)

    PublishPersonOrder(
        remember(followUps, listItems, overdue, soon, birthdays, shownSuggestions) {
            (followUps.map { it.id } + listItems.map { it.person.id } + overdue.map { it.person.id } + soon.map { it.person.id } +
                birthdays.map { it.person.id } + shownSuggestions.map { it.person.id }).distinct()
        }
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        val pageScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(pageScroll)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = LocalBottomChromeInset.current)
        ) {
            ScreenHeader(
                title = "Check-ins",
                subtitle = subtitle
            )

            if (state.unlinkedCallPrompts.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    for (prompt in state.unlinkedCallPrompts) {
                        PixelPanel(color = Color(0xFF9D7CE7)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelIcon(name = IconName.PHONE, size = 16.dp, tint = Ink)
                                    Text(
                                        text = "Long call with ${prompt.contactName}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(
                                            fontFamily = SansFontFamily(),
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = Ink
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    PixelIconButton(icon = IconName.CLOSE, tint = Ink.copy(alpha = 0.45f), onClick = { SpheresStore.dismissUnlinkedCallPrompt(prompt.contactId) })
                                }
                                Text(
                                    text = "You talked for ${prompt.durationMinutes} minutes! Who is ${prompt.contactName}? Pick them once and future calls count by themselves.",
                                    style = TextStyle(
                                        fontFamily = SansFontFamily(),
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        color = Ink.copy(alpha = 0.8f)
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelButton(
                                        text = "Pick person",
                                        variant = ButtonVariant.PRIMARY,
                                        size = ButtonSize.SM,
                                        onClick = {
                                            SpheresStore.openSheet(
                                                SheetState.LinkContact(
                                                    contactId = prompt.contactId,
                                                    contactName = prompt.contactName,
                                                    callStartedAt = prompt.callStartedAt,
                                                    durationMinutes = prompt.durationMinutes,
                                                )
                                            )
                                        }
                                    )
                                    PixelButton(
                                        text = "Don't ask again",
                                        variant = ButtonVariant.SECONDARY,
                                        size = ButtonSize.SM,
                                        onClick = { SpheresStore.ignoreUnlinkedContact(prompt.contactId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (caughtUp) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)) {
                    PixelPanel(
                        color = Color(0xFFF0A83C)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val transition = rememberInfiniteTransition()
                            val bounceY by transition.animateFloat(
                                initialValue = 0f,
                                targetValue = -8f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(600, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                )
                            )

                            Box(contentAlignment = Alignment.Center) {
                                PixelIcon(
                                    name = IconName.SPARKLE,
                                    size = 72.dp,
                                    tint = Color(0xFFF0A83C),
                                    modifier = Modifier.offset(y = bounceY.dp)
                                )
                                PixelIcon(
                                    name = IconName.SPARKLE,
                                    size = 24.dp,
                                    tint = Color(0xFFEB78B0),
                                    modifier = Modifier.offset(x = 36.dp, y = (-20).dp)
                                )
                                PixelIcon(
                                    name = IconName.SPARKLE,
                                    size = 20.dp,
                                    tint = Color(0xFF5B9CF0),
                                    modifier = Modifier.offset(x = (-32).dp, y = 20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "All caught up",
                                style = TextStyle(
                                    fontFamily = PixelFontFamily(),
                                    fontSize = 24.sp,
                                    color = Ink
                                )
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (people.any { it.intervalDays != null }) {
                                    "Your people are happy. Go enjoy your day!"
                                } else {
                                    "Choose how often you want to see someone and we'll nudge you here."
                                },
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontSize = 15.sp,
                                    lineHeight = 24.sp,
                                    color = Muted
                                ),
                                modifier = Modifier.width(280.dp)
                            )
                        }
                    }
                }
            }

            if (followUps.isNotEmpty()) {
                SectionTitle("Follow-ups", Modifier.padding(horizontal = 16.dp), count = followUps.size)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (person in followUps) {
                        val f = followUpText(person.followUpAt ?: 0L, now)
                        DueRow(
                            person = person,
                            score = scores[person.id],
                            sub = f.first,
                            subColor = f.second ?: Muted,
                            onOpen = { onNavigate("/people/${person.id}") },
                            actions = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    RowAction(IconName.SNOOZE, "Remind me tomorrow") { SpheresStore.setFollowUp(person.id, 1) }
                                    RowAction(IconName.CHECK, "Check in", strong = true) { SpheresStore.quickCheckIn(person.id) }
                                }
                            },
                            swipeRight = SwipeAction("Check in", IconName.CHECK, CHECK_IN_COLOR) {
                                SpheresStore.quickCheckIn(person.id)
                            },
                            swipeLeft = SwipeAction("Tomorrow", IconName.SNOOZE, LATER_COLOR) {
                                SpheresStore.setFollowUp(person.id, 1)
                            }
                        )
                    }
                }
            }

            if (listItems.isNotEmpty()) {
                SectionTitle("From your lists", Modifier.padding(horizontal = 16.dp), count = listItems.size)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val todayStart = startOfToday(now)
                    for ((person, item) in listItems) {
                        val dueAt = item.dueAt ?: continue
                        val markDone = {
                            SpheresStore.saveItem(item.copy(done = true))
                            SpheresStore.showToast("Done!", undo = { SpheresStore.saveItem(item) })
                        }
                        key(item.id) {
                            DueRow(
                                person = person,
                                score = scores[person.id],
                                sub = "${item.text} · ${relativeDays(dueAt, now)}",
                                subColor = if (dueAt < todayStart) DangerText else Muted,
                                onOpen = { onNavigate("/people/${person.id}") },
                                actions = { RowAction(IconName.CHECK, "Done", strong = true, onClick = markDone) },
                                swipeRight = SwipeAction("Done", IconName.CHECK, CHECK_IN_COLOR, markDone)
                            )
                        }
                    }
                }
            }

            if (overdue.isNotEmpty()) {
                SectionTitle("Overdue", Modifier.padding(horizontal = 16.dp), count = overdue.size)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((person, due) in overdue) {
                        val info = intervalInfo(person.intervalDays)
                        DueRow(
                            person = person,
                            score = scores[person.id],
                            sub = dueText(due, info.label),
                            subColor = DangerText,
                            onOpen = { onNavigate("/people/${person.id}") },
                            actions = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    RowAction(IconName.SNOOZE, "Wait 3 days") { SpheresStore.snooze(person.id, 3) }
                                    RowAction(IconName.CHECK, "Check in", strong = true) { SpheresStore.quickCheckIn(person.id) }
                                }
                            },
                            swipeRight = SwipeAction("Check in", IconName.CHECK, CHECK_IN_COLOR) {
                                SpheresStore.quickCheckIn(person.id)
                            },
                            swipeLeft = SwipeAction("3 days", IconName.SNOOZE, LATER_COLOR) {
                                SpheresStore.snooze(person.id, 3)
                            }
                        )
                    }
                }
            }

            if (soon.isNotEmpty()) {
                SectionTitle("Coming up", Modifier.padding(horizontal = 16.dp), count = soon.size)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((person, due) in soon) {
                        val info = intervalInfo(person.intervalDays)
                        DueRow(
                            person = person,
                            score = scores[person.id],
                            sub = dueText(due, info.label),
                            subColor = Muted,
                            onOpen = { onNavigate("/people/${person.id}") },
                            actions = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    RowAction(IconName.SNOOZE, "Wait 3 days") { SpheresStore.snooze(person.id, 3) }
                                    RowAction(IconName.CHECK, "Check in", strong = true) { SpheresStore.quickCheckIn(person.id) }
                                }
                            },
                            swipeRight = SwipeAction("Check in", IconName.CHECK, CHECK_IN_COLOR) {
                                SpheresStore.quickCheckIn(person.id)
                            },
                            swipeLeft = SwipeAction("3 days", IconName.SNOOZE, LATER_COLOR) {
                                SpheresStore.snooze(person.id, 3)
                            }
                        )
                    }
                }
            }

            if (birthdays.isNotEmpty()) {
                val hasDates = birthdays.any { it.date != null }
                SectionTitle(if (hasDates) "Dates" else "Birthdays", Modifier.padding(horizontal = 16.dp), count = birthdays.size)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (row in birthdays) {
                        val person = row.person
                        val inDays = row.inDays
                        val turns = row.turns
                        val date = row.date
                        val past = inDays < 0
                        val whenText = if (past) {
                            if (-inDays == 1) "yesterday" else "${-inDays} days ago"
                        } else {
                            when (inDays) {
                                0 -> "today"
                                1 -> "tomorrow"
                                else -> "in $inDays days"
                            }
                        }
                        val giftsCount = if (date == null) person.gifts.count { !it.done } else 0
                        val sub = if (date != null) {
                            val years = if (turns != null && turns > 0) " · $turns ${if (turns == 1) "year" else "years"}" else ""
                            "${date.label} · $whenText$years"
                        } else {
                            val base = person.birthday?.let { formatBirthday(it.copy(year = null)) } ?: ""
                            val age = if (turns != null) {
                                if (past) "turned $turns " else "turns $turns "
                            } else {
                                if (past) "was " else ""
                            }
                            val giftPart = if (giftsCount > 0 && !past) {
                                " · $giftsCount gift ${if (giftsCount == 1) "idea" else "ideas"}"
                            } else ""
                            "$base · $age$whenText$giftPart"
                        }

                        key(person.id, date?.id) {
                            DueRow(
                                person = person,
                                score = scores[person.id],
                                sub = sub,
                                subColor = Muted,
                                onOpen = { onNavigate("/people/${person.id}") },
                                actions = {
                                    if (past || inDays == 0) {
                                        RowAction(IconName.CHECK, "Check in", strong = true) { SpheresStore.quickCheckIn(person.id) }
                                    } else {
                                        PixelIcon(
                                            name = if (date != null) IconName.CALENDAR else if (giftsCount > 0) IconName.GIFT else IconName.CAKE,
                                            size = 24.dp,
                                            tint = if (date != null) Color(0xFFF0A83C) else Color(0xFFEB78B0),
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                    }
                                },
                                swipeRight = if (past || inDays == 0) {
                                    SwipeAction("Check in", IconName.CHECK, CHECK_IN_COLOR) {
                                        SpheresStore.quickCheckIn(person.id)
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            if (suggestions.isNotEmpty()) {
                SectionTitle("Keep in touch?", Modifier.padding(horizontal = 16.dp), count = suggestions.size)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (sg in shownSuggestions) {
                        SuggestionRow(
                            sg = sg,
                            spheres = spheres,
                            events = events,
                            onOpen = { onNavigate("/people/${sg.person.id}") }
                        )
                    }
                }

                if (suggestions.size > 4) {
                    PixelButton(
                        text = if (showAllSuggestions) "Show fewer" else "Show ${suggestions.size - 4} more",
                        variant = ButtonVariant.SECONDARY,
                        fullWidth = true,
                        onClick = { showAllSuggestions = !showAllSuggestions },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
        StatusBarFade(scrolled = { pageScroll.value })
    }
}

/** Something to do with the person in a row, without opening them. */
@Composable
private fun RowAction(icon: IconName, label: String, strong: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = label }
            .pixelClickable(PxClipShape, if (strong) Ink else Color.Transparent, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(name = icon, size = 20.dp, tint = if (strong) Color.White else Ink.copy(alpha = 0.45f))
    }
}

@Composable
private fun DueRow(
    person: Person,
    score: Int?,
    sub: String,
    subColor: Color,
    onOpen: () -> Unit,
    actions: @Composable () -> Unit,
    swipeRight: SwipeAction? = null,
    swipeLeft: SwipeAction? = null
) {
    val info = intervalInfo(person.intervalDays)

    SwipeRow(
        left = swipeLeft,
        right = swipeRight
    ) {
        PixelPanel {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (LocalSelectedPersonId.current == person.id) Modifier.background(Ink.copy(alpha = 0.06f)) else Modifier
                        )
                        .contextMenu(MenuSubject.OfPerson(person.id))
                        .hoverHighlight()
                        .clickable(onClick = onOpen),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PersonAvatar(
                        person = person,
                        colorHex = info.color,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = person.name,
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
                                    color = Ink
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (score != null) {
                                HealthRing(score = score)
                            }
                        }
                        Text(
                            text = sub,
                            style = TextStyle(
                                fontFamily = SansFontFamily(),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = subColor
                            ),
                            maxLines = if (LocalDensity.current.fontScale > 1.2f) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                actions()
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    sg: Suggestion,
    spheres: List<Sphere>,
    events: List<SocialEvent>,
    onOpen: () -> Unit
) {
    val person = sg.person
    val mine = spheres.filter { person.sphereIds.contains(it.id) || sphereIdsViaEvents(person, events).contains(it.id) }
    val met = events.filter { person.eventIds.contains(it.id) }

    val reasonText = if (sg.reason == SuggestionReason.NEW) {
        "Added ${relativeDays(person.createdAt)} · no interaction yet"
    } else {
        "Last interaction ${if (sg.last != null) relativeDays(sg.last) else "a while ago"}"
    }

    SwipeRow(
        left = SwipeAction("Dismiss", IconName.CLOSE, "#e36f73") {
            SpheresStore.dismissSuggestion(person.id)
        }
    ) {
        PixelPanel(color = Color(0xFF9D7CE7)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .contextMenu(MenuSubject.OfPerson(person.id))
                            .hoverHighlight()
                            .clickable(onClick = onOpen),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PersonAvatar(
                            person = person,
                            colorHex = intervalInfo(null).color,
                            size = 44.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = person.name,
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
                                    color = Ink
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = reasonText,
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = Muted
                                ),
                                maxLines = if (LocalDensity.current.fontScale > 1.2f) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (person.note.isNotBlank()) {
                                Text(
                                    text = person.note,
                                    style = TextStyle(
                                        fontFamily = SansFontFamily(),
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        color = Ink.copy(alpha = 0.7f)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    PixelIconButton(icon = IconName.CLOSE, tint = Ink.copy(alpha = 0.45f), onClick = { SpheresStore.dismissSuggestion(person.id) })
                }

                if (met.isNotEmpty() || mine.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (x in met) MiniTag("${x.name} · ${formatDay(x.date)}", parseHexColor(x.color))
                        for (x in mine) MiniTag(x.name, parseHexColor(x.color))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in allRhythms) {
                        Chip(
                            label = i.label,
                            color = parseHexColor(i.color),
                            onClick = {
                                SpheresStore.keepInTouch(person.id, i.days)
                                SpheresStore.showToast("${firstName(person.name)} is now on your radar")
                            }
                        )
                    }
                }
            }
        }
    }
}
