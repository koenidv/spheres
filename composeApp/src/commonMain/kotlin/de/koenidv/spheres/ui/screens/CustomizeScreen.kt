package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.ui.theme.ripples
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.ScrollState
import androidx.compose.animation.core.animateFloatAsState
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import de.koenidv.spheres.ui.theme.tintColor
import de.koenidv.spheres.ui.sheets.addedText
import de.koenidv.spheres.domain.has
import de.koenidv.spheres.domain.BLOCK_TEMPLATES
import de.koenidv.spheres.domain.Block
import de.koenidv.spheres.domain.OTHER_TYPE
import de.koenidv.spheres.domain.INTERACTION_TYPES
import de.koenidv.spheres.domain.type
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.CustomRhythm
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

                Group("Person page", IconName.USER, MonthlyPurple, "What you see when you open someone. Drag to rearrange.") {
                    BlockRows(custom.blocks.filter { it.kind != null }, pageScroll)
                    Actions {
                        for (t in BLOCK_TEMPLATES) {
                            if (custom.has(t.block.id)) continue
                            SmallAction(iconNamed(t.block.icon), t.block.name, tint = strongOnTint(parseHexColor(t.block.color))) {
                                if (SpheresStore.customize { c -> c.copy(blocks = c.blocks + t.block) }) {
                                    haptic(Haptic.SUCCESS)
                                    SpheresStore.showToast(addedText(t.block))
                                }
                            }
                        }
                        SmallAction(IconName.PLUS, "Your own") { SpheresStore.openSheet(SheetState.BlockEdit()) }
                    }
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
                        LookRow(IconName.CLOCK, parseHexColor(r.color), r.label, if (r.label == rhythmText(r.days)) people else "${rhythmText(r.days)} · $people") {
                            SpheresStore.openSheet(SheetState.RhythmEdit(r.days))
                        }
                    }
                    Actions {
                        for (i in INTERVALS) {
                            if (allRhythms.any { it.days == i.days }) continue
                            SmallAction(IconName.CLOCK, i.label, tint = strongOnTint(parseHexColor(i.color))) { SpheresStore.saveRhythm(null, CustomRhythm(i.days, i.label, i.color)) }
                        }
                        SmallAction(IconName.PLUS, "Your own rhythm") { SpheresStore.openSheet(SheetState.RhythmEdit()) }
                    }
                }

                Group("Interactions", IconName.CHAT, HalfYearlyGreen, "The ways you're in touch.") {
                    for (t in custom.interactionTypes.filter { it.id != OTHER_TYPE.id }) {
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
                            SmallAction(iconNamed(t.icon), t.label, tint = strongOnTint(parseHexColor(t.color))) {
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

/**
 * The blocks on a person's page, to open for changes or to drag into place: anywhere with a mouse, and by the handle or
 * after a long press with a finger, as that scrolls otherwise. [scroll] moves along when a block is held at the edge.
 */
@Composable
private fun BlockRows(blocks: List<Block>, scroll: ScrollState) {
    val ids = blocks.map { it.id }
    var order by remember(ids) { mutableStateOf(ids) }
    var held by remember { mutableStateOf<String?>(null) }
    // Where the held block is, from the top of the list
    var heldTop by remember { mutableFloatStateOf(0f) }
    var bounds by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    val step = 60.dp * density.fontScale.coerceAtLeast(1f)
    val stepPx = with(density) { step.toPx() }
    val windowHeight = LocalWindowInfo.current.containerSize.height

    fun save() {
        if (order == ids) return
        val saved = SpheresStore.customize { c ->
            val sorted = order.mapNotNull { id -> c.blocks.firstOrNull { it.id == id } }
            c.copy(blocks = sorted + (c.blocks - sorted.toSet()))
        }
        if (!saved) order = ids
    }
    fun moveTo(id: String, index: Int): Boolean {
        if (index !in order.indices || order.indexOf(id) == index) return false
        order = (order - id).toMutableList().apply { add(index, id) }
        return true
    }
    /** Puts the held block at [top], and into the place that's closest. */
    fun hold(top: Float) {
        val id = held ?: return
        heldTop = top.coerceIn(0f, stepPx * (order.size - 1))
        if (moveTo(id, (heldTop / stepPx).roundToInt())) haptic()
    }
    // The gesture outlives a recomposition, so it has to find the latest of these
    val currentOrder by rememberUpdatedState(order)
    // These have to be lambdas: references to a local function are equal even if what they captured has changed
    val currentSave by rememberUpdatedState { save() }
    val currentHold by rememberUpdatedState { top: Float -> hold(top) }

    LaunchedEffect(held) {
        if (held == null) return@LaunchedEffect
        val edge = with(density) { 110.dp.toPx() }
        val speed = with(density) { 9.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val list = bounds?.takeIf { it.isAttached } ?: continue
            val top = list.positionInRoot().y + heldTop
            val by = when {
                top < edge -> -speed
                top + stepPx > windowHeight - edge -> speed
                else -> continue
            }
            // At the end of the list there's nothing more to scroll to
            if (by < 0 && heldTop <= 0f || by > 0 && heldTop >= stepPx * (order.size - 1)) continue
            val scrolled = scroll.scrollBy(by)
            if (scrolled != 0f) currentHold(heldTop + scrolled)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(step * order.size)
            .onGloballyPositioned { bounds = it }
            .pointerInput(stepPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                    val id = currentOrder.getOrNull((down.position.y / stepPx).toInt()) ?: return@awaitEachGesture
                    if (down.type == PointerType.Mouse || down.position.x < 44.dp.toPx()) {
                        val slop = 4.dp.toPx()
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed || change.isConsumed) return@awaitEachGesture
                            if (abs(change.position.y - down.position.y) > slop) {
                                change.consume()
                                break
                            }
                        }
                    } else if (awaitLongPressOrCancellation(down.id) == null) return@awaitEachGesture

                    // Measured against the window, as the list moves when it scrolls
                    fun inRoot(y: Float) = (bounds?.positionInRoot()?.y ?: 0f) + y
                    var last = inRoot(currentEvent.changes.first().position.y)
                    heldTop = currentOrder.indexOf(id) * stepPx
                    held = id
                    haptic()
                    var top = heldTop + last - inRoot(down.position.y)
                    currentHold(top)
                    try {
                        while (true) {
                            // Before the row gets to see it, which would take letting go for a click
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val y = inRoot(change.position.y)
                            // At the end of the list the block waits until the pointer is back
                            val scrolledTo = heldTop - top.coerceIn(0f, stepPx * (currentOrder.size - 1))
                            top += scrolledTo + y - last
                            last = y
                            currentHold(top)
                        }
                    } finally {
                        held = null
                        currentSave()
                    }
                }
            }
    ) {
        for (block in blocks) key(block.id) {
            val index = order.indexOf(block.id)
            val isHeld = held == block.id
            val settled by animateFloatAsState(
                targetValue = if (isHeld) heldTop else stepPx * index,
                animationSpec = if (isHeld) snap() else spring(stiffness = 700f, dampingRatio = 0.85f)
            )
            Row(
                modifier = Modifier
                    .zIndex(if (isHeld) 1f else 0f)
                    .offset { IntOffset(0, (if (isHeld) heldTop else settled).roundToInt()) }
                    .bleed(RowBleed)
                    .fillMaxWidth()
                    .height(step)
                    .then(if (isHeld) Modifier.pixelFill(PxClipShape, tintColor(MonthlyPurple, 40)) else Modifier)
                    .pixelClickable(PxClipShape) { SpheresStore.openSheet(SheetState.BlockEdit(block.id)) }
                    .padding(horizontal = RowBleed),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = step)
                        .semantics {
                            contentDescription = "Move ${block.name}"
                            customActions = listOf(
                                CustomAccessibilityAction("Move up") { moveTo(block.id, order.indexOf(block.id) - 1).also { if (it) save() } },
                                CustomAccessibilityAction("Move down") { moveTo(block.id, order.indexOf(block.id) + 1).also { if (it) save() } }
                            )
                        },
                    contentAlignment = Alignment.CenterStart
                ) { PixelIcon(name = IconName.HANDLE, size = 18.dp, tint = Ink.copy(alpha = 0.35f)) }
                LookIcon(iconNamed(block.icon), parseHexColor(block.color))
                TwoLines(
                    block.name,
                    listOfNotNull(
                        block.kind?.label?.takeIf { it != block.name },
                        if (block.always) "Always there" else "Once it's filled in"
                    ).joinToString(" · "),
                    Modifier.weight(1f).padding(start = 12.dp)
                )
                RowChevron()
            }
        }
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

@OptIn(ExperimentalMaterial3Api::class)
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
            CompositionLocalProvider(LocalRippleConfiguration provides ripples(color)) { content() }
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
internal fun LookIcon(icon: IconName, color: Color, size: Dp = 40.dp, fill: Color = Color.White) {
    Box(modifier = Modifier.size(size).pixelFill(PxClipShape, fill), contentAlignment = Alignment.Center) {
        PixelIcon(name = icon, size = size * 0.55f, tint = strongOnTint(color))
    }
}

@Composable
private fun TwoLines(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Ink),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) Text(
            text = subtitle,
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** How far a row reaches into the padding of its card, so that its background has some room around what's in it. */
private val RowBleed = 8.dp

private fun Modifier.bleed(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra * 2))
    val width = (placeable.width - extra * 2).coerceAtLeast(0)
    layout(width, placeable.height) { placeable.place(-extra, 0) }
}

@Composable
internal fun LookRow(
    icon: IconName,
    color: Color,
    title: String,
    subtitle: String?,
    fill: Color = Color.White,
    trailing: @Composable () -> Unit = { RowChevron() },
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .bleed(RowBleed)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pixelClickable(PxClipShape, onClick = onClick)
            .padding(horizontal = RowBleed, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LookIcon(icon, color, fill = fill)
        TwoLines(title, subtitle, Modifier.weight(1f))
        trailing()
    }
}
