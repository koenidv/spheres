package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.ui.components.StatusBarFade
import androidx.compose.ui.text.font.FontWeight
import de.koenidv.spheres.ui.theme.SansFontFamily
import androidx.compose.foundation.layout.heightIn
import de.koenidv.spheres.ui.components.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.domain.dueInfo
import de.koenidv.spheres.domain.entriesByPerson
import de.koenidv.spheres.domain.funFacts
import de.koenidv.spheres.domain.inSphere
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.ui.components.DueStatus
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.LocalWindowClass
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PersonMenu
import de.koenidv.spheres.ui.components.PersonMenuTarget
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.Radar
import de.koenidv.spheres.ui.components.RadarPerson
import de.koenidv.spheres.ui.components.rememberLiveNow
import de.koenidv.spheres.ui.components.ScreenHeader
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.parseHexColor

@Composable
fun RadarScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by SpheresStore.state.collectAsState()
    val spheres = state.spheres
    val people = state.people
    val entries = state.entries
    val events = state.events

    var filterSphereId by remember { mutableStateOf<String?>(null) }
    var menuTarget by remember { mutableStateOf<PersonMenuTarget?>(null) }

    val tracked = remember(people) { people.filter { it.intervalDays != null } }
    val facts = remember(people, entries, events) { funFacts(people, entries, events) }
    // Tapping shows the next one
    var factIndex by remember { mutableStateOf(0) }
    val fact = if (facts.isEmpty()) null else facts[factIndex % facts.size]
    val filterSphere = remember(spheres, filterSphereId) { spheres.firstOrNull { it.id == filterSphereId } }
    val shownPeople = remember(tracked, filterSphere, events) {
        if (filterSphere != null) {
            tracked.filter { inSphere(it, filterSphere.id, events) }
        } else {
            tracked
        }
    }

    val byPerson = remember(entries) { entriesByPerson(entries) }
    val now = rememberLiveNow()

    val radarPeople = remember(shownPeople, byPerson, now) {
        shownPeople.map { p ->
            val pEntries = byPerson[p.id]
            val cs = contactScore(p, pEntries, now)?.score ?: 100
            val di = dueInfo(p, pEntries, now)
            val st = when (di?.status) {
                de.koenidv.spheres.domain.DueStatus.OVERDUE -> DueStatus.OVERDUE
                de.koenidv.spheres.domain.DueStatus.SOON -> DueStatus.SOON
                else -> DueStatus.OK
            }
            RadarPerson(
                id = p.id,
                name = p.name,
                intervalDays = p.intervalDays ?: 30,
                score = cs,
                status = st,
                avatar = p.avatar,
                photoUrl = p.photoUrl
            )
        }
    }

    val subtitle = if (tracked.isEmpty()) {
        "It's quiet here! Tap a + to add someone you want to stay close to."
    } else {
        val countText = "You're staying in touch with ${tracked.size} ${if (tracked.size == 1) "person" else "people"}!"
        if (fact != null) {
            "$countText\n$fact"
        } else {
            countText
        }
    }

    val targetPerson = remember(menuTarget, people) {
        people.firstOrNull { it.id == menuTarget?.id }
    }
    val targetPersonColor = remember(targetPerson) {
        intervalInfo(targetPerson?.intervalDays).color
    }

    val density = LocalDensity.current.density
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        val minRadarHeightDp = (maxHeight.value - 160f).coerceAtLeast(360f)
        val viewportHeightDp = maxHeight.value
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .statusBarsPadding()
        ) {
            ScreenHeader(
                title = "My People",
                subtitle = subtitle,
                onSubtitleClick = if (tracked.isNotEmpty() && facts.size > 1) ({ factIndex++ }) else null,
                right = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PixelIconButton(
                            icon = IconName.CLOCK,
                            onClick = { onNavigate("/history") },
                            tint = Ink.copy(alpha = 0.4f)
                        )
                        // The bar on the side has these on bigger screens
                        if (LocalWindowClass.current.isCompact) {
                            PixelIconButton(
                                icon = IconName.SEARCH,
                                onClick = { onNavigate("/people?search=1") },
                                tint = Ink.copy(alpha = 0.4f)
                            )
                            PixelIconButton(
                                icon = IconName.SETTINGS,
                                onClick = { onNavigate("/settings") },
                                tint = Ink.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            )

            if (spheres.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSelected = filterSphereId == null
                    Box(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .pixelClickable(PxClipShape, if (allSelected) Ink else FieldBg) { filterSphereId = null }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All",
                            style = TextStyle(
                                fontFamily = SansFontFamily(),
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (allSelected) Color.White else Ink.copy(alpha = 0.7f)
                            )
                        )
                    }

                    for (s in spheres) {
                        val on = filterSphereId == s.id
                        val color = parseHexColor(s.color)
                        Row(
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .pixelClickable(PxClipShape, if (on) Ink else FieldBg) { filterSphereId = s.id }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(color)
                            )
                            Text(
                                text = s.name,
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (on) Color.White else Ink.copy(alpha = 0.7f)
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Radar(
                people = radarPeople,
                onPersonClick = { id -> onNavigate("/people/$id") },
                onPersonLongPress = { id, x, y, w, h ->
                    menuTarget = PersonMenuTarget(id, x, y, w, h)
                },
                onAddClick = { intervalDays ->
                    SpheresStore.openSheet(
                        SheetState.AddPerson(
                            intervalDays = intervalDays,
                            sphereId = filterSphere?.id
                        )
                    )
                },
                minHeightDp = minRadarHeightDp,
                scrollOffsetDp = { scrollState.value / density },
                viewportHeightDp = viewportHeightDp,
                animated = state.sheet == null && menuTarget == null,
                modifier = Modifier.fillMaxWidth()
            )
        }
        StatusBarFade(scrolled = { scrollState.value })

        PersonMenu(
            target = menuTarget,
            personName = targetPerson?.name ?: "",
            colorHex = targetPersonColor,
            avatar = targetPerson?.avatar,
            photoUrl = targetPerson?.photoUrl,
            onClose = { menuTarget = null },
            onCheckIn = { id ->
                SpheresStore.quickCheckIn(id)
                menuTarget = null
            },
            onLogInteraction = { id ->
                menuTarget = null
                SpheresStore.openSheet(SheetState.Log(id, de.koenidv.spheres.data.LogMode.INTERACTION))
            },
            onAddNote = { id ->
                menuTarget = null
                SpheresStore.openSheet(SheetState.Log(id, de.koenidv.spheres.data.LogMode.NOTE))
            },
            onSnooze = { id, days ->
                SpheresStore.snooze(id, days)
                menuTarget = null
            },
            onOpen = { id ->
                menuTarget = null
                onNavigate("/people/$id")
            }
        )
    }
}
