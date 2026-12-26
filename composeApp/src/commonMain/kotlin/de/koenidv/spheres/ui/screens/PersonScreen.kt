package de.koenidv.spheres.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import de.koenidv.spheres.ui.components.SteppedPolygonShape
import de.koenidv.spheres.ui.sheets.SmallAction
import de.koenidv.spheres.ui.sheets.Question
import de.koenidv.spheres.domain.epochMillisToBirthday
import de.koenidv.spheres.domain.birthdayToEpochMillis
import de.koenidv.spheres.ui.components.EntryRow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.ui.components.StatusBarFade
import de.koenidv.spheres.ui.theme.mixColors
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.components.PanelClipShape
import de.koenidv.spheres.ui.components.TileLabel
import de.koenidv.spheres.ui.components.Tile
import de.koenidv.spheres.ui.components.MoodFace
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.domain.systemTimeZone
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import de.koenidv.spheres.ui.theme.FieldBg
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.Placeable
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ui.components.backIcon
import de.koenidv.spheres.ui.components.hoverHighlight
import de.koenidv.spheres.ui.components.LocalDetailPaneDepth
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import androidx.compose.foundation.layout.widthIn
import de.koenidv.spheres.domain.locationLabel
import de.koenidv.spheres.domain.Birthday
import de.koenidv.spheres.domain.DAY
import de.koenidv.spheres.domain.DueStatus
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.EntryOrigin
import de.koenidv.spheres.domain.origin
import de.koenidv.spheres.domain.Fact
import de.koenidv.spheres.domain.Gift
import de.koenidv.spheres.domain.INTERVALS
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.domain.dueInfo
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.formatBirthday
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.domain.nextBirthday
import de.koenidv.spheres.domain.recentBirthday
import de.koenidv.spheres.domain.relationshipQuality
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.domain.sphereIdsViaEvents
import de.koenidv.spheres.platform.openExternalUrl
import de.koenidv.spheres.ui.components.rememberDatePicker
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.Card
import de.koenidv.spheres.ui.components.CardLabel
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.EmptyState
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PersonAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.SpherePill
import de.koenidv.spheres.ui.components.rememberLiveNow
import kotlin.math.abs
import de.koenidv.spheres.ui.theme.Coral
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor
import kotlinx.coroutines.delay
import kotlinx.datetime.Instant
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sqrt

private const val STEP = 4f
private fun snap(n: Float): Float = round(n / STEP) * STEP

private val MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

private val REMIND = listOf(
    Triple(1, "1", "day"),
    Triple(3, "3", "days"),
    Triple(7, "1", "week")
)

private fun followUpIn(ts: Long, now: Long = currentTimeMillis()): String {
    val tz = systemTimeZone()
    val todayStart = Instant.fromEpochMilliseconds(now).toLocalDateTime(tz).date.atStartOfDayIn(tz).toEpochMilliseconds()
    val n = floor((ts - todayStart).toDouble() / DAY).toInt()
    return when {
        n <= 0 -> "today"
        n == 1 -> "tomorrow"
        else -> "in $n days"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonScreen(
    id: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by SpheresStore.state.collectAsState()
    val inDetailPane = LocalDetailPaneDepth.current > 0
    val current = state.people.firstOrNull { it.id == id }
    // Stays on screen while it leaves after the person was deleted
    var lastKnown by remember(id) { mutableStateOf(current) }
    if (current != null) lastKnown = current
    val person = lastKnown
    val dataReady = state.dataReady
    val spheres = state.spheres
    val events = state.events
    val allEntries = state.entries

    if (person == null) {
        if (!dataReady) return
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.White)
                .statusBarsPadding()
                .padding(top = 48.dp)
        ) {
            EmptyState(
                icon = IconName.USER,
                title = "Person not found",
                text = "They may have been deleted.",
                action = {
                    PixelButton(
                        text = "Back to radar",
                        variant = ButtonVariant.PRIMARY,
                        onClick = { onNavigate("/") }
                    )
                }
            )
        }
        return
    }

    LaunchedEffect(current == null) {
        if (current == null) onNavigate(if (inDetailPane) ".." else "/")
    }

    val entries = remember(allEntries, person.id) {
        allEntries.filter { it.personId == person.id }.sortedByDescending { it.at }
    }

    val info = intervalInfo(person.intervalDays)
    val accentColor = parseHexColor(info.color)

    val now = rememberLiveNow()
    val due = remember(person, entries, now) { dueInfo(person, entries, now) }
    val score = remember(person, entries, now) { contactScore(person, entries, now) }
    val rq = remember(entries) { relationshipQuality(entries) }
    val viaEvents = remember(person, events) { sphereIdsViaEvents(person, events) }
    val mineSpheres = remember(spheres, person.sphereIds, viaEvents) {
        spheres.filter { person.sphereIds.contains(it.id) || viaEvents.contains(it.id) }
    }
    val metAtEvents = remember(events, person.eventIds) {
        events.filter { person.eventIds.contains(it.id) }
    }

    val tracked = person.intervalDays != null
    val overdue = due?.status == DueStatus.OVERDUE
    val barColor = if (overdue) Coral else accentColor

    val dueText = if (due != null) {
        val n = due.daysLeft
        if (overdue) {
            if (n >= 0) "due today" else "${-n} ${if (-n == 1) "day" else "days"} overdue"
        } else {
            if (n == 1) "due tomorrow" else "due in $n days"
        }
    } else ""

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
                .navigationBarsPadding()
                .padding(bottom = LocalBottomChromeInset.current)
        ) {
            ArcHeader(accent = accentColor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PixelIconButton(
                        icon = backIcon(),
                        onClick = { onNavigate("..") }
                    )
                    PixelIconButton(
                        icon = IconName.EDIT,
                        onClick = { SpheresStore.openSheet(SheetState.EditPerson(person.id)) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        // Reaches up between the buttons, and the rest moves up with it
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val up = 40.dp.roundToPx()
                            layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
                        }
                        .offset(y = (-48).dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color.White)
                            .border(2.dp, accentColor)
                            .padding(4.dp)
                    ) {
                        PersonAvatar(
                            person = person,
                            colorHex = info.color,
                            size = 168.dp
                        )
                    }
                }

                Text(
                    text = person.name,
                    style = TextStyle(
                        fontFamily = PixelFontFamily(),
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                        color = Ink
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset(y = (-36).dp)
                )

                val place = person.city?.trim()?.ifEmpty { null } ?: person.locationLabel()
                PillRows(
                    resetKey = person.id,
                    modifier = Modifier.offset(y = (-26).dp),
                    pills = buildList {
                        add { SpherePill(label = info.label, color = accentColor) }
                        if (place != null) add { PlacePill(place) }
                        for (s in mineSpheres) add {
                            SpherePill(
                                label = s.name,
                                color = parseHexColor(s.color),
                                onClick = { onNavigate("/spheres/${s.id}") }
                            )
                        }
                    }
                )

                FlowRow(
                    modifier = Modifier.offset(y = (-14).dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (e in metAtEvents) {
                        FactLine(icon = IconName.PARTY, text = e.name) { onNavigate("/events/${e.id}") }
                    }
                }
            }

            val body: @Composable ColumnScope.() -> Unit = {
                val lastInteractionTs = due?.last ?: entries.firstOrNull { !it.kind.isNote }?.at
                val lastText = if (lastInteractionTs != null) {
                    "Last interaction ${relativeDays(lastInteractionTs)}"
                } else {
                    "No interaction yet"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFill(PanelClipShape, tintColor(if (overdue) Coral else accentColor, 14))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (rq != null) MoodFace(quality = rq.quality, size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (due != null) dueText.replaceFirstChar { it.uppercase() } else lastText,
                            style = TextStyle(
                                fontFamily = SansFontFamily(),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                lineHeight = 24.sp,
                                color = if (overdue) DangerText else Ink
                            )
                        )
                        if (due != null) {
                            Text(
                                text = lastText,
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = Ink.copy(alpha = 0.65f)
                                )
                            )
                        }
                        if (score != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            ScoreBar(score = score.score, color = barColor)
                        }
                    }
                }

                var pickReminder by remember(person.id) { mutableStateOf(false) }
                val canWait = due != null && due.status != DueStatus.OK
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "Log interaction",
                        icon = IconName.CHAT,
                        variant = ButtonVariant.PRIMARY,
                        size = ButtonSize.LG,
                        fullWidth = true,
                        onClick = {
                            SpheresStore.openSheet(SheetState.Log(person.id, LogMode.INTERACTION))
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActionTile(IconName.NOTE, "Note", MonthlyPurple, Modifier.weight(1f)) {
                            SpheresStore.openSheet(SheetState.Log(person.id, LogMode.NOTE))
                        }
                        ActionTile(
                            icon = IconName.BELL,
                            label = person.followUpAt?.let { followUpIn(it).replaceFirstChar { c -> c.uppercase() } } ?: "Remind me",
                            color = QuarterlyBlue,
                            modifier = Modifier.weight(1f),
                            on = person.followUpAt != null
                        ) { pickReminder = !pickReminder }
                        if (canWait) {
                            ActionTile(IconName.SNOOZE, "Wait 3 days", Amber, Modifier.weight(1f)) {
                                SpheresStore.snooze(person.id, 3)
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = pickReminder,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        ReminderBubble(
                            followUpAt = person.followUpAt,
                            // Points at the "Remind me" tile above
                            pointer = if (canWait) 0.5f else 0.75f,
                            onPick = { days ->
                                SpheresStore.setFollowUp(person.id, days)
                                pickReminder = false
                            }
                        )
                    }
                }

                if (!tracked) {
                    val event = metAtEvents.firstOrNull()
                    val cardColor = parseHexColor(event?.color ?: "#9d7ce7")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pixelFill(PxClipShape, tintColor(cardColor, 22))
                            .border(1.dp, cardColor, PxClipShape)
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PixelIcon(name = IconName.RADAR, size = 22.dp, tint = Ink)
                                Text(
                                    text = "Keep in touch",
                                    style = TextStyle(
                                        fontFamily = PixelFontFamily(),
                                        fontSize = 20.sp,
                                        color = Ink
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${if (event != null) "You met ${firstName(person.name)} at ${event.name}. " else ""}How often do you want to hear from each other? ${firstName(person.name)} will show up on your radar.",
                                style = TextStyle(
                                    fontFamily = SansFontFamily(),
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = Ink.copy(alpha = 0.7f)
                                )
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OptInIntervalChips(
                                selectedDays = null,
                                onChange = { d ->
                                    if (d != null) SpheresStore.keepInTouch(person.id, d)
                                }
                            )
                        }
                    }
                }

                person.birthday?.let { BirthdayCard(birthday = it, onClick = rememberBirthdayPicker(person)) }
                GiftsCard(person = person)
                if (person.note.isNotBlank()) AboutCard(person = person)
                if (person.facts.isNotEmpty()) DetailsCard(person = person)
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 760.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            body()
                            AddMore(person = person)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            TimelineCard(entries = entries)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        body()
                        TimelineCard(entries = entries)
                        AddMore(person = person)
                    }
                }
            }
        }
        StatusBarFade(scrolled = { pageScroll.value }, after = 90.dp)
    }
}

@Composable
private fun ArcHeader(accent: Color, content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value
        val arcH = remember(widthDp) {
            if (widthDp <= 0f) 32f
            else {
                val cx = floor(widthDp / 2f)
                val radius = 1.7f * widthDp
                val b = floor(-cx / STEP)
                val dx = abs(b * STEP + STEP / 2f)
                val dy = radius - sqrt(max(0f, radius * radius - dx * dx))
                snap(dy) + STEP
            }
        }

        val arcPaths = remember(widthDp, arcH, density) {
            if (widthDp <= 0f) null
            else {
                val cx = floor(widthDp / 2f)
                val radius = 1.7f * widthDp
                fun off(x: Float): Float {
                    val b = floor((x - cx) / STEP)
                    val dx = abs(b * STEP + STEP / 2f)
                    val dy = radius - sqrt(max(0f, radius * radius - dx * dx))
                    return snap(dy)
                }
                val strokePath = Path()
                val fillPath = Path()
                var lastY = -1f
                var b = floor(-cx / STEP).toInt()
                val maxB = kotlin.math.ceil((widthDp - cx) / STEP).toInt()
                while (b < maxB) {
                    val x0 = maxOf(0f, cx + b * STEP) * density
                    val x1 = minOf(widthDp, cx + (b + 1) * STEP) * density
                    val y = (off(cx + b * STEP + 1f) + 1f) * density
                    if (lastY < 0f) {
                        strokePath.moveTo(x0, y)
                        fillPath.moveTo(x0, y)
                    } else if (y != lastY) {
                        strokePath.lineTo(x0, y)
                        fillPath.lineTo(x0, y)
                    }
                    strokePath.lineTo(x1, y)
                    fillPath.lineTo(x1, y)
                    lastY = y
                    b++
                }
                fillPath.lineTo(widthDp * density, arcH * density)
                fillPath.lineTo(0f, arcH * density)
                fillPath.close()
                Pair(strokePath, fillPath)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(tintColor(accent, 28))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                content()
            }
            Spacer(modifier = Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(arcH.dp)
            ) {
                if (arcPaths != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawPath(arcPaths.second, Color.White)
                        drawPath(arcPaths.first, accent, style = Stroke(1.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** Pills over two lines at most, then "+3" shows the rest. */
@Composable
private fun PillRows(resetKey: Any, pills: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    var expanded by remember(resetKey) { mutableStateOf(false) }
    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val gap = 6.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        fun lines(all: List<Placeable>): List<List<Placeable>> {
            val result = mutableListOf<MutableList<Placeable>>()
            var used = 0
            for (p in all) {
                if (result.isEmpty() || used + gap + p.width > constraints.maxWidth) {
                    result += mutableListOf(p)
                    used = p.width
                } else {
                    result.last() += p
                    used += gap + p.width
                }
            }
            return result
        }

        val all = pills.mapIndexed { i, pill -> subcompose(i, pill).first().measure(loose) }
        var shown = lines(all)
        var count = all.size
        while (!expanded && shown.size > 2 && count > 1) {
            count--
            val hidden = all.size - count
            val more = subcompose("+$hidden") {
                SpherePill(label = "+$hidden", color = Ink, onClick = { expanded = true })
            }.first().measure(loose)
            shown = lines(all.take(count) + more)
        }
        val heights = shown.map { line -> line.maxOf { it.height } }
        layout(constraints.maxWidth, heights.sum() + gap * (shown.size - 1).coerceAtLeast(0)) {
            var y = 0
            shown.forEachIndexed { i, line ->
                var x = (constraints.maxWidth - line.sumOf { it.width } - gap * (line.size - 1)) / 2
                for (p in line) {
                    p.placeRelative(x, y + (heights[i] - p.height) / 2)
                    x += p.width + gap
                }
                y += heights[i] + gap
            }
        }
    }
}

@Composable
private fun PlacePill(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .widthIn(max = 220.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
            .heightIn(min = 24.dp)
            .pixelFill(PxClipShape, FieldBg)
            .padding(horizontal = 8.dp)
    ) {
        PixelIcon(name = IconName.PIN, size = 14.dp, tint = Muted)
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 24.sp,
                color = Ink
            )
        )
    }
}

/** A small thing to know about someone, with an icon in front. */
@Composable
private fun FactLine(icon: IconName, text: String, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .widthIn(max = 220.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
            .then(if (onClick != null) Modifier.hoverHighlight().clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp)
    ) {
        PixelIcon(name = icon, size = 16.dp, tint = Muted)
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = Ink.copy(alpha = 0.75f)
            )
        )
    }
}

/** When to be reminded, in a bubble that belongs to the tile above it. */
@Composable
private fun ReminderBubble(followUpAt: Long?, pointer: Float, onPick: (days: Int?) -> Unit) {
    val strong = remember { labelColors(QuarterlyBlue) }
    val fill = tintColor(QuarterlyBlue, 18)
    val pickDay = rememberDatePicker(initialDateMillis = followUpAt ?: (currentTimeMillis() + 14 * DAY)) { picked ->
        val tz = systemTimeZone()
        val today = Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(tz).date
        val days = Instant.fromEpochMilliseconds(picked).toLocalDateTime(tz).date.toEpochDays() - today.toEpochDays()
        if (days >= 1) onPick(days.toInt()) else SpheresStore.showToast("Pick a day that's still to come")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val u = 4.dp.toPx()
                val x = size.width * pointer
                drawRect(fill, Offset(x - u / 2, 0f), Size(u, u))
                drawRect(fill, Offset(x - u * 1.5f, u), Size(u * 3, u))
            }
            .padding(top = 8.dp)
            .pixelFill(PxClipShape, fill)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "When should we nudge you?",
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, color = Ink)
        )
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            val shadow = tintColor(QuarterlyBlue, 50)
            for ((days, number, unit) in REMIND) {
                Tile(on = false, fill = Color.White, shadow = shadow, onClick = { onPick(days) }, modifier = tile, isOption = false) {
                    Box(Modifier.heightIn(min = 34.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = number,
                            style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 26.sp, lineHeight = 28.sp, color = strong.fill)
                        )
                    }
                    TileLabel(unit, Ink)
                }
            }
            Tile(on = false, fill = Color.White, shadow = shadow, onClick = pickDay, modifier = tile, isOption = false) {
                Box(Modifier.heightIn(min = 34.dp), contentAlignment = Alignment.Center) {
                    PixelIcon(name = IconName.CALENDAR, size = 24.dp, tint = strong.fill)
                }
                TileLabel("Pick", Ink)
            }
        }
        if (followUpAt != null) {
            Text(
                text = "Never mind, no reminder",
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, color = strong.fill),
                modifier = Modifier.clickable { onPick(null) }.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun ActionTile(
    icon: IconName,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    onClick: () -> Unit
) {
    val strong = remember(color) { labelColors(color) }
    Tile(
        on = on,
        fill = if (on) strong.fill else tintColor(color, 18),
        shadow = if (on) mixColors(strong.fill, Ink, 0.7f) else tintColor(color, 42),
        onClick = onClick,
        modifier = modifier,
        isOption = false
    ) {
        PixelIcon(name = icon, size = 24.dp, tint = if (on) strong.text else strong.fill)
        TileLabel(label, if (on) strong.text else Ink)
    }
}

@Composable
private fun ScoreBar(score: Int, color: Color) {
    val filled = round(score / 10f).toInt().coerceIn(0, 10)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (i in 0 until 10) {
            val isFilled = i < filled
            val barAlpha = remember { Animatable(0.4f) }
            LaunchedEffect(Unit) {
                delay((i * 30).toLong())
                barAlpha.animateTo(1f, tween(150))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(12.dp)
                    .background(if (isFilled) color.copy(alpha = barAlpha.value) else Color(0xFFE8E8E8))
            )
        }
    }
}

@Composable
private fun OptInIntervalChips(selectedDays: Int?, onChange: (Int?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (i in INTERVALS) {
            val c = parseHexColor(i.color)
            Chip(
                label = i.label,
                selected = selectedDays == i.days,
                color = c,
                onClick = { onChange(i.days) }
            )
        }
        Chip(
            label = "No rhythm",
            selected = selectedDays == null,
            onClick = { onChange(null) }
        )
    }
}

@Composable
private fun BirthdayCard(birthday: Birthday, onClick: () -> Unit) {
    val next = nextBirthday(birthday)
    val recent = recentBirthday(birthday)
    val whenText = when (next.inDays) {
        0 -> "today"
        1 -> "tomorrow"
        else -> "in ${next.inDays} days"
    }
    val sub = when {
        recent != null -> " · ${if (recent.turned != null) "turned ${recent.turned} " else "was "}${if (recent.daysAgo == 1) "yesterday" else "${recent.daysAgo} days ago"}"
        next.inDays <= 31 -> " · ${if (next.turns != null) "turns ${next.turns} " else ""}$whenText"
        next.turns != null -> " · ${next.turns - 1} years old"
        else -> ""
    }
    Card(color = Amber, onClick = onClick) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = "Birthday", icon = IconName.CAKE, color = Amber)
            CardText("${formatBirthday(birthday.copy(year = null))}$sub")
        }
    }
}

/** A box in the card's colour, filled once the gift was given. */
@Composable
private fun GiftCheck(done: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val strong = remember { labelColors(WeeklyPink).fill }
    Box(
        modifier = Modifier
            .toggleable(value = done, role = Role.Checkbox) {
                haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                onChange(it)
            }
            .semantics { contentDescription = label }
            .padding(end = 12.dp, top = 8.dp, bottom = 8.dp)
            .size(28.dp)
            .pixelFill(PxClipShape, strong)
            .then(if (done) Modifier else Modifier.padding(2.dp).pixelFill(SteppedPolygonShape(steps = 1, stepDp = 3.dp), Color.White)),
        contentAlignment = Alignment.Center
    ) {
        if (done) PixelIcon(name = IconName.CHECK, size = 18.dp, tint = Color.White)
    }
}

@Composable
private fun rememberBirthdayPicker(person: Person): () -> Unit =
    rememberDatePicker(initialDateMillis = birthdayToEpochMillis(person.birthday)) { picked ->
        SpheresStore.updatePerson(person.id) { it.copy(birthday = epochMillisToBirthday(picked)) }
    }

/** Tapping the box ticks an idea off, tapping the text changes it. */
@Composable
private fun GiftsCard(person: Person) {
    Card(color = WeeklyPink) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = "Gift ideas", icon = IconName.GIFT, color = WeeklyPink)
            if (person.gifts.isEmpty()) {
                CardText("Heard ${firstName(person.name)} wish for something? Keep it here for the next birthday.", color = Ink.copy(alpha = 0.7f))
            }
            for (g in person.gifts) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GiftCheck(done = g.done, label = g.text) { done ->
                        SpheresStore.updatePerson(person.id) { p ->
                            p.copy(gifts = p.gifts.map { if (it.id == g.id) it.copy(done = done) else it })
                        }
                    }
                    CardText(
                        text = g.text,
                        color = if (g.done) Ink.copy(alpha = 0.4f) else Ink,
                        decoration = if (g.done) TextDecoration.LineThrough else null,
                        modifier = Modifier
                            .weight(1f)
                            .hoverHighlight()
                            .clickable { SpheresStore.openSheet(SheetState.GiftEdit(person.id, g.id)) }
                            .padding(vertical = 10.dp)
                    )
                }
            }
            val strong = remember { labelColors(WeeklyPink).fill }
            Row(
                modifier = Modifier
                    .hoverHighlight()
                    .clickable { SpheresStore.openSheet(SheetState.GiftEdit(person.id)) }
                    .heightIn(min = 40.dp)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    PixelIcon(name = IconName.PLUS, size = 16.dp, tint = strong)
                }
                Text(
                    text = "Add an idea",
                    style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp, color = strong)
                )
            }
        }
    }
}

/** What isn't known about someone yet, one tap away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMore(person: Person) {
    val pickBirthday = rememberBirthdayPicker(person)
    Question("What else do you know?") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (person.birthday == null) SmallAction(IconName.PLUS, "Birthday", onClick = pickBirthday)
            if (person.locationLabel() == null) {
                SmallAction(IconName.PLUS, "City") { SpheresStore.openSheet(SheetState.LocationEdit(person.id)) }
            }
            if (person.note.isBlank()) {
                SmallAction(IconName.PLUS, "About ${firstName(person.name)}") { SpheresStore.openSheet(SheetState.AboutEdit(person.id)) }
            }
            SmallAction(IconName.PLUS, "Detail") { SpheresStore.openSheet(SheetState.FactEdit(person.id)) }
        }
    }
}

@Composable
private fun AboutCard(person: Person) {
    Card(color = MonthlyPurple, onClick = { SpheresStore.openSheet(SheetState.AboutEdit(person.id)) }) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = "About ${firstName(person.name)}", icon = IconName.HEART, color = MonthlyPurple)
            CardText(person.note)
        }
    }
}

@Composable
private fun DetailsCard(person: Person) {
    Card(color = QuarterlyBlue) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = "Details", icon = IconName.USER, color = QuarterlyBlue)
            for (f in person.facts) {
                val value = f.value.trim()
                val link = when (f.label.trim().lowercase()) {
                    "phone" -> "tel:${value.filter { it.isDigit() || it == '+' }}"
                    "email" -> "mailto:$value"
                    else -> null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hoverHighlight()
                        .clickable { SpheresStore.openSheet(SheetState.FactEdit(person.id, f.id)) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = f.label,
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            lineHeight = 24.sp,
                            color = Muted
                        ),
                        modifier = Modifier.weight(0.36f)
                    )
                    CardText(
                        text = value,
                        decoration = if (link != null) TextDecoration.Underline else null,
                        modifier = Modifier.weight(0.64f).then(if (link != null) Modifier.clickable { openExternalUrl(link) } else Modifier)
                    )
                }
            }
        }
    }
}

@Composable
private fun CardText(text: String, modifier: Modifier = Modifier, color: Color = Ink, decoration: TextDecoration? = null) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = SansFontFamily(),
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = color,
            textDecoration = decoration
        ),
        modifier = modifier
    )
}

@Composable
private fun TimelineCard(entries: List<Entry>) {
    Card {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(
                title = "Timeline",
                icon = IconName.CLOCK
            )

            if (entries.isEmpty()) {
                Text(
                    text = "Your story starts here. Interactions and notes will show up below.",
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = Muted
                    )
                )
            } else {
                var showAll by remember { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (e in if (showAll) entries else entries.take(TIMELINE_PREVIEW)) {
                        EntryRow(e)
                    }
                }
                if (!showAll && entries.size > TIMELINE_PREVIEW) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PixelButton(
                        text = "Show all ${entries.size}",
                        variant = ButtonVariant.SECONDARY,
                        size = ButtonSize.MD,
                        fullWidth = true,
                        onClick = { showAll = true }
                    )
                }
            }
        }
    }
}

private const val TIMELINE_PREVIEW = 6
