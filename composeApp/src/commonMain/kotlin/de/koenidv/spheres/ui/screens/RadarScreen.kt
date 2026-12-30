package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.ui.components.LocalContextMenu
import de.koenidv.spheres.ui.components.MenuSubject
import de.koenidv.spheres.ui.components.contextMenu
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.StatusBarFade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import de.koenidv.spheres.ui.components.LocalRadarTargetWidth
import de.koenidv.spheres.ui.components.RingArea
import de.koenidv.spheres.ui.components.RingRadar
import de.koenidv.spheres.ui.components.showsRings
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import de.koenidv.spheres.ui.components.DraggedPerson
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ui.components.ScrollWhileDragging
import de.koenidv.spheres.ui.components.edgePull
import de.koenidv.spheres.ui.components.rememberPersonDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.domain.dueInfo
import de.koenidv.spheres.domain.entriesByPerson
import de.koenidv.spheres.domain.funFacts
import de.koenidv.spheres.domain.inSphere
import de.koenidv.spheres.ui.components.DueStatus
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.LocalWindowClass
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.Radar
import de.koenidv.spheres.ui.components.RadarInterval
import de.koenidv.spheres.ui.components.RadarPerson
import de.koenidv.spheres.ui.components.UNTRACKED_RING
import de.koenidv.spheres.ui.components.rememberLiveNow
import de.koenidv.spheres.ui.components.ScreenHeader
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

    val tracked = remember(people) { people.filter { it.intervalDays != null } }
    val facts = remember(people, entries, events) { funFacts(people, entries, events) }
    // Tapping shows the next one
    var factIndex by remember { mutableStateOf(0) }
    val fact = if (facts.isEmpty()) null else facts[factIndex % facts.size]
    val filterSphere = remember(spheres, filterSphereId) { spheres.firstOrNull { it.id == filterSphereId } }
    val showUntracked = state.customization.showUntracked
    val shownPeople = remember(people, tracked, showUntracked, filterSphere, events) {
        val base = if (showUntracked) people else tracked
        if (filterSphere != null) {
            base.filter { inSphere(it, filterSphere.id, events) }
        } else {
            base
        }
    }
    val rhythms = allRhythms
    val intervals = remember(rhythms, showUntracked) {
        rhythms.map { RadarInterval(it.days, it.label, it.color) } + listOfNotNull(UNTRACKED_RING.takeIf { showUntracked })
    }

    val byPerson = remember(entries) { entriesByPerson(entries) }
    val now = rememberLiveNow()

    val radarPeople = remember(shownPeople, byPerson, now) {
        shownPeople.map { p ->
            val pEntries = byPerson[p.id]
            val hasRhythm = p.intervalDays != null
            val cs = if (hasRhythm) contactScore(p, pEntries, now)?.score ?: 100 else 100
            val di = if (hasRhythm) dueInfo(p, pEntries, now) else null
            val st = when (di?.status) {
                de.koenidv.spheres.domain.DueStatus.OVERDUE -> DueStatus.OVERDUE
                de.koenidv.spheres.domain.DueStatus.SOON -> DueStatus.SOON
                else -> DueStatus.OK
            }
            RadarPerson(
                id = p.id,
                name = p.name,
                intervalDays = p.intervalDays,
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

    val density = LocalDensity.current.density
    val scrollState = rememberScrollState()

    val sphereChips: @Composable () -> Unit = {
        Chip(label = "All", selected = filterSphereId == null, onClick = { filterSphereId = null })
        for (s in spheres) {
            Chip(
                label = s.name,
                selected = filterSphereId == s.id,
                dot = parseHexColor(s.color),
                modifier = Modifier.contextMenu(MenuSubject.OfSphere(s.id)),
                onClick = { filterSphereId = s.id }
            )
        }
    }
    val addTo: (Int) -> Unit = { intervalDays ->
        SpheresStore.openSheet(SheetState.AddPerson(intervalDays = intervalDays.takeIf { it > 0 }, sphereId = filterSphere?.id))
    }
    val drag = rememberPersonDrag { id, days -> SpheresStore.moveToRhythm(id, days.takeIf { it > 0 }) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(drag.target) {
        if (drag.dragging && drag.target != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    val animated = state.sheet == null && LocalContextMenu.current.target == null

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        if (showsRings(maxHeight)) {
            // The title lies on top of the rings. Nobody is placed under it.
            var titleSize by remember { mutableStateOf<IntSize?>(null) }
            var chipsSize by remember { mutableStateOf(IntSize.Zero) }
            var scrollable by remember { mutableStateOf(false) }
            val fullWidth = LocalRadarTargetWidth.current?.value?.takeIf { it > 0f } ?: maxWidth.value
            titleSize?.let { title ->
                val titleBottom = title.height / density
                val headerBottom = titleBottom + chipsSize.height / density
                val header = remember(titleBottom, headerBottom, chipsSize, fullWidth) {
                    listOf(
                        RingArea(0f, 0f, title.width / density, titleBottom),
                        RingArea(0f, titleBottom, chipsSize.width / density, headerBottom),
                        RingArea(fullWidth - 64f, 0f, fullWidth, 64f)
                    )
                }
                RingRadar(
                    people = radarPeople,
                    intervals = intervals,
                    myName = state.user?.name ?: "You",
                    myAvatar = state.profile.avatar,
                    header = header,
                    headerHeight = headerBottom + 8f,
                    onPersonClick = { id -> onNavigate("/people/$id") },
                    onAddClick = addTo,
                    onMeClick = { SpheresStore.openSheet(SheetState.MyFace) },
                    onScrollable = { scrollable = it },
                    drag = drag,
                    animated = animated
                )
            }
            val behindHeader by animateColorAsState(if (scrollable) Color.White else Color.White.copy(alpha = 0f))
            Column(modifier = Modifier.fillMaxWidth().drawBehind { drawRect(behindHeader) }) {
                ScreenHeader(
                    title = "My People",
                    subtitle = subtitle,
                    onSubtitleClick = if (tracked.isNotEmpty() && facts.size > 1) ({ factIndex++ }) else null,
                    modifier = Modifier.padding(end = 56.dp).widthIn(max = 480.dp).onSizeChanged { titleSize = it }.statusBarsPadding()
                )
                if (spheres.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .onSizeChanged { chipsSize = it }
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) { sphereChips() }
                }
            }
            PixelIconButton(
                icon = IconName.CLOCK,
                onClick = { onNavigate("/history") },
                tint = Ink.copy(alpha = 0.4f),
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
            )
            DraggedPerson(drag, radarPeople, intervals)
            return@BoxWithConstraints
        }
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
                ) { sphereChips() }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Radar(
                people = radarPeople,
                onPersonClick = { id -> onNavigate("/people/$id") },
                intervals = intervals,
                onAddClick = addTo,
                drag = drag,
                minHeightDp = minRadarHeightDp,
                scrollOffsetDp = { scrollState.value / density },
                viewportHeightDp = viewportHeightDp,
                animated = animated,
                modifier = Modifier.fillMaxWidth()
            )
        }
        StatusBarFade(scrolled = { scrollState.value })

        val bottomBar = LocalBottomChromeInset.current
        var viewport by remember { mutableStateOf(Rect.Zero) }
        Spacer(Modifier.fillMaxSize().onGloballyPositioned { viewport = it.boundsInWindow() })
        ScrollWhileDragging(drag) { pointer, seconds ->
            val pull = edgePull(pointer.y, viewport.top, viewport.bottom - bottomBar.toPx(), 88.dp.toPx())
            if (pull != 0f) scrollState.scrollBy(pull * 700.dp.toPx() * seconds)
        }
        DraggedPerson(drag, radarPeople, intervals)
    }
}
