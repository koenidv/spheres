package de.koenidv.spheres.ui.screens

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
import de.koenidv.spheres.ui.components.saveOnLeave
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import de.koenidv.spheres.ui.components.pixelClickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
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
import de.koenidv.spheres.domain.Fact
import de.koenidv.spheres.domain.Gift
import de.koenidv.spheres.domain.INTERVALS
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.contactScore
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.domain.birthdayToEpochMillis
import de.koenidv.spheres.domain.dueInfo
import de.koenidv.spheres.domain.epochMillisToBirthday
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.formatBirthday
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.domain.nextBirthday
import de.koenidv.spheres.domain.recentBirthday
import de.koenidv.spheres.domain.relationshipQuality
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.domain.sphereIdsViaEvents
import de.koenidv.spheres.platform.openExternalUrl
import de.koenidv.spheres.platform.randomUuid
import de.koenidv.spheres.platform.rememberContactPickerLauncher
import de.koenidv.spheres.ui.components.rememberDatePicker
import de.koenidv.spheres.ui.components.AnchoredPopupMenu
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.Card
import de.koenidv.spheres.ui.components.CardLabel
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.EmptyState
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PersonAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PixelTextArea
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.PopupAnchor
import de.koenidv.spheres.ui.components.PopupMenuOption
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.SpherePill
import de.koenidv.spheres.ui.components.autoFocus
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

private val SUGGESTED_FACTS = listOf("Partner", "Kids", "Work", "How we met")

private val KIND_ICON = mapOf(
    de.koenidv.spheres.domain.EntryKind.CHECKIN to IconName.CHECK,
    de.koenidv.spheres.domain.EntryKind.MEET to IconName.COFFEE,
    de.koenidv.spheres.domain.EntryKind.CALL to IconName.PHONE,
    de.koenidv.spheres.domain.EntryKind.MESSAGE to IconName.MESSAGE,
    de.koenidv.spheres.domain.EntryKind.OTHER to IconName.SPARKLE,
    de.koenidv.spheres.domain.EntryKind.NOTE to IconName.NOTE
)

private val KIND_LABEL = mapOf(
    de.koenidv.spheres.domain.EntryKind.CHECKIN to "Check-in",
    de.koenidv.spheres.domain.EntryKind.MEET to "Met up",
    de.koenidv.spheres.domain.EntryKind.CALL to "Call",
    de.koenidv.spheres.domain.EntryKind.MESSAGE to "Chat",
    de.koenidv.spheres.domain.EntryKind.OTHER to "Interaction",
    de.koenidv.spheres.domain.EntryKind.NOTE to "Note"
)

private val KIND_COLOR = mapOf(
    de.koenidv.spheres.domain.EntryKind.CHECKIN to Amber,
    de.koenidv.spheres.domain.EntryKind.MEET to WeeklyPink,
    de.koenidv.spheres.domain.EntryKind.CALL to QuarterlyBlue,
    de.koenidv.spheres.domain.EntryKind.MESSAGE to HalfYearlyGreen,
    de.koenidv.spheres.domain.EntryKind.OTHER to MonthlyPurple,
    de.koenidv.spheres.domain.EntryKind.NOTE to Color(0xFF9A9A9A)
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
    val person = state.people.firstOrNull { it.id == id }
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
                title = "Connection not found",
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

    val focusManager = LocalFocusManager.current
    var isRenaming by remember { mutableStateOf(false) }
    var renameDraft by remember(person.name) {
        mutableStateOf(TextFieldValue(person.name, TextRange(person.name.length)))
    }
    var intervalMenuAnchor by remember { mutableStateOf<PopupAnchor?>(null) }
    var pickSpheres by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(deleteConfirm) {
        if (deleteConfirm) {
            delay(3000)
            deleteConfirm = false
        }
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
                        onClick = {
                            if (!isRenaming) {
                                renameDraft = TextFieldValue(person.name, TextRange(person.name.length))
                                isRenaming = true
                            }
                        }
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
                            .hoverHighlight()
                            .clickable {
                                SpheresStore.openSheet(SheetState.AvatarEdit(person.id))
                            }
                            .padding(4.dp)
                    ) {
                        PersonAvatar(
                            person = person,
                            colorHex = info.color,
                            size = 168.dp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 6.dp)
                            .size(32.dp)
                            .background(Color.White)
                            .border(1.5.dp, accentColor)
                            .clickable {
                                SpheresStore.openSheet(SheetState.AvatarEdit(person.id))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIcon(
                            name = IconName.EDIT,
                            size = 18.dp,
                            tint = accentColor
                        )
                    }
                }

                if (isRenaming) {
                    BasicTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        textStyle = TextStyle(
                            fontFamily = PixelFontFamily(),
                            fontSize = 28.sp,
                            lineHeight = 36.sp,
                            color = Ink,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        ),
                        cursorBrush = SolidColor(Ink),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .offset(y = (-36).dp)
                            .fillMaxWidth(0.8f)
                            .background(Color.Transparent)
                            .saveOnLeave {
                                val v = renameDraft.text.trim()
                                if (v.isNotBlank() && v != person.name) {
                                    SpheresStore.updatePerson(person.id) { it.copy(name = v) }
                                }
                                isRenaming = false
                            }
                            .autoFocus(delayMs = 0L)
                    )
                } else {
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
                        modifier = Modifier
                            .offset(y = (-36).dp)
                            .hoverHighlight()
                            .clickable {
                                renameDraft = TextFieldValue(person.name, TextRange(person.name.length))
                                isRenaming = true
                            }
                    )
                }

                FlowRow(
                    modifier = Modifier.offset(y = (-26).dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    var intervalPillCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier.onGloballyPositioned { intervalPillCoords = it }
                    ) {
                        SpherePill(
                            label = info.label,
                            color = accentColor,
                            onClick = {
                                val b = intervalPillCoords?.boundsInWindow()
                                if (b != null) {
                                    intervalMenuAnchor = PopupAnchor(
                                        anchorX = b.left,
                                        anchorY = b.top,
                                        anchorWidth = b.width,
                                        anchorHeight = b.height,
                                        centerHorizontally = true
                                    )
                                }
                            }
                        )
                    }
                    for (s in mineSpheres) {
                        SpherePill(
                            label = s.name,
                            color = parseHexColor(s.color),
                            onClick = { onNavigate("/spheres/${s.id}") }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 24.dp)
                            .pixelClickable(PxClipShape, if (pickSpheres) Ink else FieldBg) { pickSpheres = !pickSpheres },
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIcon(
                            name = if (pickSpheres) IconName.CLOSE else IconName.PLUS,
                            size = 14.dp,
                            tint = if (pickSpheres) Color.White else Ink.copy(alpha = 0.6f)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = pickSpheres,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                    modifier = Modifier.offset(y = (-16).dp)
                ) {
                    OptInSpheresRow(
                        spheres = spheres,
                        person = person,
                        viaEvents = viaEvents
                    )
                }

                FlowRow(
                    modifier = Modifier.offset(y = (-14).dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CityLine(person = person)
                    for (e in metAtEvents) {
                        FactLine(icon = IconName.PARTY, text = e.name, set = true) { onNavigate("/events/${e.id}") }
                    }
                }
            }

            val bodyTop: @Composable ColumnScope.() -> Unit = {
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

                // Empty cards stay away until they're asked for
                var showGifts by remember(person.id) { mutableStateOf(false) }
                var showNotes by remember(person.id) { mutableStateOf(person.note.isNotBlank()) }
                var showDetails by remember(person.id) { mutableStateOf(false) }
                val hasGifts = person.gifts.isNotEmpty() || showGifts
                val hasNotes = person.note.isNotBlank() || showNotes
                val hasDetails = person.facts.isNotEmpty() || showDetails
                if (person.birthday != null) BirthdayCard(person = person)
                if (hasGifts) GiftsCard(person = person, startAdding = showGifts)
                if (hasNotes) NotesCard(person = person)
                if (hasDetails) DetailsCard(person = person, startAdding = showDetails)
                if (person.birthday == null || !hasGifts || !hasNotes || !hasDetails) {
                    val pickBirthday = rememberDatePicker(initialDateMillis = birthdayToEpochMillis(null)) { picked ->
                        SpheresStore.updatePerson(person.id) { it.copy(birthday = epochMillisToBirthday(picked)) }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (person.birthday == null) Chip(label = "Add birthday", icon = IconName.CAKE, onClick = pickBirthday)
                        if (!hasGifts) Chip(label = "Add gift idea", icon = IconName.GIFT, onClick = { showGifts = true })
                        if (!hasNotes) Chip(label = "Add notes", icon = IconName.NOTE, onClick = { showNotes = true })
                        if (!hasDetails) Chip(label = "Add details", icon = IconName.USER, onClick = { showDetails = true })
                    }
                }
            }
            val bodyBottom: @Composable ColumnScope.() -> Unit = {
                val pickLinkContact = rememberContactPickerLauncher(allowMultiple = false) { picked ->
                    val contact = picked.firstOrNull() ?: return@rememberContactPickerLauncher
                    val cid = contact.contactId
                    if (!cid.isNullOrBlank()) {
                        SpheresStore.linkContact(
                            personId = person.id,
                            contactId = cid,
                            contactName = contact.name,
                            phoneNumbers = contact.phoneNumbers,
                            birthday = contact.birthday,
                            city = contact.city,
                            address = contact.address,
                            country = contact.country,
                        )
                        SpheresStore.showToast("Linked ${contact.name}")
                    }
                }

                val isLinked = person.contactPhoneHashes.isNotEmpty() ||
                    person.contactName != null ||
                    SpheresStore.getLocalContactId(person.id) != null

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    if (isLinked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelButton(
                                text = "Contact: ${person.contactName ?: "Contact"}",
                                icon = IconName.PHONE,
                                variant = ButtonVariant.SECONDARY,
                                size = ButtonSize.LG,
                                modifier = Modifier.weight(1f),
                                onClick = pickLinkContact
                            )
                            PixelIconButton(
                                icon = IconName.CLOSE,
                                onClick = { SpheresStore.unlinkContact(person.id) }
                            )
                        }
                    } else {
                        PixelButton(
                            text = "Connect phone contact",
                            icon = IconName.PHONE,
                            variant = ButtonVariant.SECONDARY,
                            size = ButtonSize.LG,
                            fullWidth = true,
                            onClick = pickLinkContact
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    PixelButton(
                        text = if (deleteConfirm) "Tap again to delete" else "Delete connection",
                        icon = IconName.TRASH,
                        variant = ButtonVariant.DANGER,
                        size = ButtonSize.LG,
                        fullWidth = true,
                        onClick = {
                            if (!deleteConfirm) {
                                deleteConfirm = true
                            } else {
                                SpheresStore.deletePerson(person.id)
                                onNavigate(if (inDetailPane) ".." else "/")
                            }
                        }
                    )
                }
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
                            bodyTop()
                            bodyBottom()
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
                        bodyTop()
                        TimelineCard(entries = entries)
                        bodyBottom()
                    }
                }
            }
        }
        StatusBarFade(scrolled = { pageScroll.value }, after = 90.dp)

        val intervalOptions = INTERVALS.map { spec ->
            PopupMenuOption(
                key = spec.days.toString(),
                label = spec.label,
                color = parseHexColor(spec.color),
                selected = person.intervalDays == spec.days
            )
        } + PopupMenuOption(
            key = null,
            label = "No rhythm",
            color = parseHexColor("#8a8a8a"),
            icon = IconName.MINUS,
            selected = person.intervalDays == null
        )

        AnchoredPopupMenu(
            anchor = intervalMenuAnchor,
            title = "Interval",
            options = intervalOptions,
            onSelect = { key ->
                val days = key?.toIntOrNull()
                if (days == null) {
                    SpheresStore.updatePerson(person.id) { it.copy(intervalDays = null) }
                } else {
                    SpheresStore.keepInTouch(person.id, days)
                }
                intervalMenuAnchor = null
            },
            onClose = { intervalMenuAnchor = null }
        )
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

@Composable
private fun CityLine(person: Person) {
    val label = person.locationLabel()
    FactLine(icon = IconName.PIN, text = label ?: "Add location", set = label != null) {
        SpheresStore.openSheet(SheetState.LocationEdit(person.id))
    }
}

/** A small thing to know about someone, with an icon in front. */
@Composable
private fun FactLine(icon: IconName, text: String, set: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .widthIn(max = 220.dp)
            .hoverHighlight()
            .clickable(onClick = onClick)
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
                color = Ink.copy(alpha = if (set) 0.75f else 0.4f)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptInSpheresRow(
    spheres: List<de.koenidv.spheres.domain.Sphere>,
    person: Person,
    viaEvents: List<String>
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (s in spheres) {
            val isDirect = person.sphereIds.contains(s.id)
            val isVia = viaEvents.contains(s.id)
            val c = parseHexColor(s.color)
            Chip(
                label = s.name,
                selected = isDirect || isVia,
                color = c,
                onClick = {
                    if (!isVia) {
                        SpheresStore.setMembership(person.id, s.id, !isDirect)
                    }
                }
            )
        }
    }
}

@Composable
private fun BirthdayCard(person: Person) {
    val b = person.birthday
    val openPicker = rememberDatePicker(
        initialDateMillis = birthdayToEpochMillis(b),
        onDateSelected = { pickedMillis ->
            SpheresStore.updatePerson(person.id) {
                it.copy(birthday = epochMillisToBirthday(pickedMillis))
            }
        }
    )

    val nb = b?.let { nextBirthday(it) }
    val rb = b?.let { recentBirthday(it) }

    val amberColor = Color(0xFFF0A83C)

    Card(color = amberColor) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(
                title = "Birthday",
                icon = IconName.CAKE,
                color = amberColor,
                right = if (b != null) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.clickable { openPicker() }) {
                                PixelIcon(name = IconName.EDIT, size = 18.dp, tint = Ink.copy(alpha = 0.5f))
                            }
                            Box(
                                modifier = Modifier.clickable {
                                    SpheresStore.updatePerson(person.id) { it.copy(birthday = null) }
                                }
                            ) {
                                PixelIcon(name = IconName.CLOSE, size = 16.dp, tint = Ink.copy(alpha = 0.45f))
                            }
                        }
                    }
                } else null
            )

            if (b != null && nb != null) {
                val whenText = if (nb.inDays == 0) "today" else if (nb.inDays == 1) "tomorrow" else "in ${nb.inDays} days"
                val bdayText = formatBirthday(b.copy(year = null))
                val sub = when {
                    rb != null -> " · ${if (rb.turned != null) "turned ${rb.turned} " else "was "}${if (rb.daysAgo == 1) "yesterday" else "${rb.daysAgo} days ago"}"
                    nb.inDays <= 31 -> " · ${if (nb.turns != null) "turns ${nb.turns} " else ""}$whenText"
                    nb.turns != null -> " · ${nb.turns - 1} years old"
                    else -> ""
                }
                Text(
                    text = "$bdayText$sub",
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        color = Ink
                    ),
                    modifier = Modifier
                        .pixelClickable(PxClipShape) { openPicker() }
                )
            } else {
                PixelButton(
                    text = "Add birthday",
                    icon = IconName.PLUS,
                    variant = ButtonVariant.SECONDARY,
                    size = ButtonSize.SM,
                    onClick = { openPicker() }
                )
            }
        }
    }
}

@Composable
private fun GiftsCard(person: Person, startAdding: Boolean) {
    var adding by remember(person.id) { mutableStateOf(startAdding) }
    var giftText by remember { mutableStateOf("") }
    val pinkColor = Color(0xFFEB78B0)

    Card(color = pinkColor) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(
                title = "Gift ideas",
                icon = IconName.GIFT,
                color = pinkColor
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (g in person.gifts) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(if (g.done) Ink else Color.White)
                                .border(2.dp, Ink)
                                .clickable {
                                    haptic(if (g.done) Haptic.TOGGLE_OFF else Haptic.TOGGLE_ON)
                                    val updated = person.gifts.map { if (it.id == g.id) it.copy(done = !it.done) else it }
                                    SpheresStore.updatePerson(person.id) { it.copy(gifts = updated) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (g.done) {
                                PixelIcon(name = IconName.CHECK, size = 16.dp, tint = Color.White)
                            }
                        }
                        Text(
                            text = g.text,
                            style = TextStyle(
                                fontFamily = SansFontFamily(),
                                fontSize = 16.sp,
                                lineHeight = 24.sp,
                                color = if (g.done) Ink.copy(alpha = 0.4f) else Ink,
                                textDecoration = if (g.done) TextDecoration.LineThrough else null
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier.clickable {
                                val updated = person.gifts.filter { it.id != g.id }
                                SpheresStore.updatePerson(person.id) { it.copy(gifts = updated) }
                            }
                        ) {
                            PixelIcon(name = IconName.CLOSE, size = 16.dp, tint = Ink.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            if (person.gifts.isNotEmpty()) Spacer(modifier = Modifier.height(8.dp))

            if (!adding) {
                Chip(label = "Add idea", icon = IconName.PLUS, onClick = { adding = true })
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelTextInput(
                        value = giftText,
                        onValueChange = { giftText = it },
                        placeholder = "Add an idea",
                        modifier = Modifier.weight(1f).autoFocus(delayMs = 0L)
                    )
                    PixelButton(
                        icon = IconName.PLUS,
                        variant = ButtonVariant.PRIMARY,
                        size = ButtonSize.MD,
                        enabled = giftText.isNotBlank(),
                        onClick = {
                            val t = giftText.trim()
                            if (t.isNotBlank()) {
                                val newGift = Gift(id = randomUuid(), text = t, done = false)
                                SpheresStore.updatePerson(person.id) { it.copy(gifts = it.gifts + newGift) }
                                giftText = ""
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesCard(person: Person) {
    var noteValue by remember(person.note) { mutableStateOf(person.note) }
    val purpleColor = Color(0xFF9D7CE7)

    Card(color = purpleColor) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(
                title = "Notes",
                icon = IconName.NOTE,
                color = purpleColor
            )
            PixelTextArea(
                value = noteValue,
                onValueChange = {
                    noteValue = it
                    SpheresStore.updatePerson(person.id) { p -> p.copy(note = it) }
                },
                placeholder = "Anything worth remembering"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsCard(person: Person, startAdding: Boolean) {
    var suggesting by remember(person.id) { mutableStateOf(startAdding) }
    val blueColor = Color(0xFF5B9CF0)
    var isAddingFact by remember { mutableStateOf(false) }
    var factLabel by remember { mutableStateOf("") }
    var factValue by remember { mutableStateOf("") }

    val usedLabels = remember(person.facts) {
        person.facts.map { it.label.lowercase() }.toSet()
    }

    Card(color = blueColor) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(
                title = "Details",
                icon = IconName.USER,
                color = blueColor
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (f in person.facts) {
                    val key = f.label.trim().lowercase()
                    val v = f.value.trim()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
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
                            modifier = Modifier.width(96.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (key == "phone") {
                                Text(
                                    text = v,
                                    style = TextStyle(
                                        fontFamily = SansFontFamily(),
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        color = Ink,
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    modifier = Modifier.clickable {
                                        openExternalUrl("tel:${v.filter { ch -> ch.isDigit() || ch == '+' }}")
                                    }
                                )
                            } else if (key == "email") {
                                Text(
                                    text = v,
                                    style = TextStyle(
                                        fontFamily = SansFontFamily(),
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        color = Ink,
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    modifier = Modifier.clickable {
                                        openExternalUrl("mailto:$v")
                                    }
                                )
                            } else {
                                Text(
                                    text = v,
                                    style = TextStyle(
                                        fontFamily = SansFontFamily(),
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        color = Ink
                                    )
                                )
                            }
                        }
                        Box(
                            modifier = Modifier.clickable {
                                val updated = person.facts.filter { it.id != f.id }
                                SpheresStore.updatePerson(person.id) { it.copy(facts = updated) }
                            }
                        ) {
                            PixelIcon(name = IconName.CLOSE, size = 16.dp, tint = Ink.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isAddingFact) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelTextInput(
                        value = factLabel,
                        onValueChange = { factLabel = it },
                        placeholder = "Label"
                    )
                    PixelTextInput(
                        value = factValue,
                        onValueChange = { factValue = it },
                        placeholder = "Value",
                        modifier = Modifier.autoFocus(delayMs = 0L)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton(
                            text = "Save",
                            variant = ButtonVariant.PRIMARY,
                            size = ButtonSize.SM,
                            onClick = {
                                val l = factLabel.trim()
                                val valText = factValue.trim()
                                if (l.isNotBlank() && valText.isNotBlank()) {
                                    val newFact = Fact(id = randomUuid(), label = l, value = valText)
                                    SpheresStore.updatePerson(person.id) { it.copy(facts = it.facts + newFact) }
                                }
                                isAddingFact = false
                                factLabel = ""
                                factValue = ""
                            }
                        )
                        PixelButton(
                            text = "Cancel",
                            variant = ButtonVariant.SECONDARY,
                            size = ButtonSize.SM,
                            onClick = { isAddingFact = false }
                        )
                    }
                }
            } else if (!suggesting) {
                Chip(label = "Add detail", icon = IconName.PLUS, onClick = { suggesting = true })
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (s in SUGGESTED_FACTS.filter { !usedLabels.contains(it.lowercase()) }) {
                        Chip(
                            label = s,
                            icon = IconName.PLUS,
                            onClick = {
                                factLabel = s
                                factValue = ""
                                isAddingFact = true
                            }
                        )
                    }
                    Chip(
                        label = "Other",
                        icon = IconName.PLUS,
                        onClick = {
                            factLabel = ""
                            factValue = ""
                            isAddingFact = true
                        }
                    )
                }
            }
        }
    }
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
                var opened by remember { mutableStateOf<String?>(null) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (e in if (showAll) entries else entries.take(TIMELINE_PREVIEW)) {
                        TimelineRow(entry = e, open = opened == e.id) { opened = if (opened == e.id) null else e.id }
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

/** Tapping it shows the button to delete it. */
@Composable
private fun TimelineRow(entry: Entry, open: Boolean, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().hoverHighlight().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val color = KIND_COLOR[entry.kind] ?: MonthlyPurple
            Box(
                modifier = Modifier.size(36.dp).pixelFill(PxClipShape, tintColor(color, 24)),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(name = KIND_ICON[entry.kind] ?: IconName.SPARKLE, size = 20.dp, tint = labelColors(color).fill)
            }
            Column(modifier = Modifier.weight(1f)) {
                val label = KIND_LABEL[entry.kind] ?: "Interaction"
                Text(
                    text = "$label · ${relativeDays(entry.at)}",
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Muted
                    )
                )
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
        AnimatedVisibility(
            visible = open,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Box(modifier = Modifier.padding(start = 48.dp, bottom = 6.dp)) {
                Chip(
                    label = "Delete",
                    icon = IconName.TRASH,
                    onClick = {
                        SpheresStore.deleteEntry(entry.id)
                        SpheresStore.showToast("Deleted") {
                            SpheresStore.logEntry(
                                personId = entry.personId,
                                kind = entry.kind,
                                text = entry.text,
                                at = entry.at,
                                quality = entry.quality
                            )
                        }
                    }
                )
            }
        }
    }
}
