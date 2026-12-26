package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.ui.components.MenuSubject
import androidx.compose.runtime.LaunchedEffect
import de.koenidv.spheres.ui.components.EventCard
import de.koenidv.spheres.ui.components.ListGap
import de.koenidv.spheres.ui.components.ListHint
import de.koenidv.spheres.ui.components.SectionTitle
import de.koenidv.spheres.ui.components.PersonRow
import de.koenidv.spheres.ui.components.StatusBarFade
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import de.koenidv.spheres.ui.components.autoFocus
import de.koenidv.spheres.ui.components.saveOnLeave
import androidx.compose.ui.platform.LocalFocusManager
import de.koenidv.spheres.ui.components.pixelFill
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ui.components.backIcon
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.DueStatus
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.SocialEvent
import de.koenidv.spheres.domain.Sphere
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.domain.dueInfo
import de.koenidv.spheres.domain.entriesByPerson
import de.koenidv.spheres.domain.inSphere
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.theme.CardBg
import de.koenidv.spheres.ui.components.PixelToggle
import de.koenidv.spheres.ui.components.EmptyState
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.rememberLiveNow
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor

private data class MemberRowData(val person: Person, val priority: Double, val entries: List<Entry>?)

private fun statusText(p: Person, entries: List<Entry>?): Pair<String, Color> {
    val due = dueInfo(p, entries) ?: return Pair("No rhythm yet", Muted)
    return if (due.status == DueStatus.OVERDUE) {
        val n = -due.daysLeft
        Pair(if (n > 0) "$n ${if (n == 1) "day" else "days"} overdue" else "due today", DangerText)
    } else {
        Pair(if (due.daysLeft == 1) "due tomorrow" else "due in ${due.daysLeft} days", Muted)
    }
}

@Composable
fun SphereScreen(
    id: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by SpheresStore.state.collectAsState()
    val current = state.spheres.firstOrNull { it.id == id }
    // Stays on screen while it leaves after the sphere was deleted
    var lastKnown by remember(id) { mutableStateOf(current) }
    if (current != null) lastKnown = current
    val sphere = lastKnown
    val dataReady = state.dataReady
    val people = state.people
    val entries = state.entries
    val events = state.events

    if (sphere == null) {
        if (!dataReady) return
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.White)
                .statusBarsPadding()
                .padding(top = 48.dp)
        ) {
            EmptyState(
                icon = IconName.USERS,
                title = "Sphere not found",
                text = "It may have been deleted.",
                action = {
                    PixelButton(
                        text = "Back to spheres",
                        variant = ButtonVariant.PRIMARY,
                        onClick = { onNavigate("/spheres") }
                    )
                }
            )
        }
        return
    }

    LaunchedEffect(current == null) {
        if (current == null) onNavigate("..")
    }

    var isAddingMembers by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    var isRenaming by remember { mutableStateOf(false) }
    var renameDraft by remember(sphere.name) { mutableStateOf(TextFieldValue(sphere.name, TextRange(sphere.name.length))) }

    val byPerson = remember(entries) { entriesByPerson(entries) }
    val now = rememberLiveNow()

    val memberRows = remember(people, entries, sphere.id, events, now) {
        people
            .filter { inSphere(it, sphere.id, events) }
            .map { p ->
                val pEntries = byPerson[p.id]
                val priority = contactScore(p, pEntries, now)?.priority ?: -1.0
                MemberRowData(p, priority, pEntries)
            }
            .sortedWith(compareByDescending<MemberRowData> { it.priority }.thenBy { it.person.name })
    }

    val sphereEvents = remember(events, sphere.id) {
        events.filter { it.sphereIds.contains(sphere.id) }
    }

    val candidates = remember(people, searchQuery) {
        val q = searchQuery.trim().lowercase()
        people
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
            .sortedBy { it.name.lowercase() }
    }

    val sphereColor = parseHexColor(sphere.color)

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelIconButton(
                    icon = backIcon(),
                    onClick = { onNavigate("..") }
                )
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(sphereColor)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (isRenaming) {
                        BasicTextField(
                            value = renameDraft,
                            onValueChange = { renameDraft = it },
                            textStyle = TextStyle(
                                fontFamily = PixelFontFamily(),
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                color = Ink
                            ),
                            cursorBrush = SolidColor(Ink),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Transparent)
                                .saveOnLeave {
                                    val v = renameDraft.text.trim()
                                    if (v.isNotBlank() && v != sphere.name) {
                                        SpheresStore.updateSphere(sphere.id, name = v)
                                    }
                                    isRenaming = false
                                }
                                .autoFocus()
                        )
                    } else {
                        Text(
                            text = sphere.name,
                            style = TextStyle(
                                fontFamily = PixelFontFamily(),
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                color = Ink
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                renameDraft = TextFieldValue(sphere.name, TextRange(sphere.name.length))
                                isRenaming = true
                            }
                        )
                    }
                }
                PixelIconButton(
                    icon = IconName.EDIT,
                    onClick = {
                        SpheresStore.openSheet(SheetState.SphereEdit(sphere.id))
                    }
                )
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "${memberRows.size} ${if (memberRows.size == 1) "person" else "people"} in this sphere.",
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        color = Ink
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "Add members",
                        icon = IconName.USERS,
                        variant = if (isAddingMembers) ButtonVariant.PRIMARY else ButtonVariant.SECONDARY,
                        size = ButtonSize.SM,
                        onClick = { isAddingMembers = !isAddingMembers }
                    )
                    PixelButton(
                        text = "New person",
                        icon = IconName.PLUS,
                        variant = ButtonVariant.SECONDARY,
                        size = ButtonSize.SM,
                        onClick = {
                            SpheresStore.openSheet(SheetState.AddPerson(sphereId = sphere.id))
                        }
                    )
                }

                AnimatedVisibility(
                    visible = isAddingMembers,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .pixelFill(PxClipShape, CardBg)
                            .padding(12.dp)
                    ) {
                        PixelTextInput(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search your people"
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OptInFlowRow(
                            candidates = candidates,
                            sphere = sphere,
                            events = events
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (memberRows.isEmpty()) {
                    EmptyState(
                        icon = IconName.USERS,
                        title = "No members yet",
                        text = "Add people you know, or someone new."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in memberRows) {
                            val p = row.person
                            val info = intervalInfo(p.intervalDays)
                            val st = statusText(p, row.entries)
                            val score = contactScore(p, row.entries)?.score

                            PersonRow(
                                person = p,
                                subtitle = if (p.intervalDays != null) "${st.first} · ${info.label}" else st.first,
                                subtitleColor = st.second,
                                score = score,
                                menu = MenuSubject.OfPerson(p.id, inSphere = sphere.id),
                                onClick = { onNavigate("/people/${p.id}") }
                            )
                        }
                    }
                }

                SectionTitle("Events") {
                    PixelButton(
                        text = "New event",
                        icon = IconName.PLUS,
                        variant = ButtonVariant.SECONDARY,
                        size = ButtonSize.SM,
                        onClick = {
                            val newEventId = SpheresStore.addEvent(sphereIds = listOf(sphere.id))
                            onNavigate("/events/$newEventId")
                        }
                    )
                }

                if (sphereEvents.isEmpty()) {
                    ListHint("No events in this sphere yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(ListGap)) {
                        for (e in sphereEvents) {
                            EventCard(
                                event = e,
                                metCount = people.count { it.eventIds.contains(e.id) },
                                // This sphere goes without saying
                                tags = state.spheres.filter { it.id != sphere.id && it.id in e.sphereIds },
                                onClick = { onNavigate("/events/${e.id}") }
                            )
                        }
                    }
                }
            }
        }
        StatusBarFade(scrolled = { pageScroll.value })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptInFlowRow(
    candidates: List<Person>,
    sphere: Sphere,
    events: List<SocialEvent>
) {
    if (candidates.isEmpty()) {
        Text(
            text = "Nobody found.",
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontSize = 14.sp,
                color = Muted
            )
        )
        return
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val sphereColor = parseHexColor(sphere.color)
        for (p in candidates) {
            val isDirectMember = p.sphereIds.contains(sphere.id)
            val isViaEvent = !isDirectMember && inSphere(p, sphere.id, events)

            PixelToggle(
                label = p.name,
                color = sphereColor,
                on = isDirectMember || isViaEvent,
                viaEvent = isViaEvent,
                onToggle = { SpheresStore.setMembership(p.id, sphere.id, it) }
            )
        }
    }
}
