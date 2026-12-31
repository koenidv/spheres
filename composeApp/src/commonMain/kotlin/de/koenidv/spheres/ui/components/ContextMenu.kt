package de.koenidv.spheres.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.AppState
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.Scrim

/** What a menu is about. The actions follow from it, so they're the same wherever it shows up. */
sealed interface MenuSubject {
    /** With [inSphere] or [atEvent] they can also be taken out of there. */
    data class OfPerson(val id: String, val inSphere: String? = null, val atEvent: String? = null) : MenuSubject
    data class OfSphere(val id: String) : MenuSubject
    data class OfEvent(val id: String) : MenuSubject
    /** Something that was logged. [withPerson] if it isn't already on their page. */
    data class OfEntry(val id: String, val withPerson: Boolean = false) : MenuSubject
    data class OfGift(val personId: String, val id: String) : MenuSubject
    /** Something on one of the user's lists. */
    data class OfItem(val id: String) : MenuSubject
    data class OfDate(val id: String) : MenuSubject
    data class OfFact(val personId: String, val id: String) : MenuSubject
}

/** [anchor] is in the window. With [avatarSize] the person's picture at the top of it is lifted above the scrim. */
data class ContextMenuTarget(
    val subject: MenuSubject,
    val anchor: Rect,
    val centered: Boolean,
    val avatarSize: Dp? = null
)

@Stable
class ContextMenuState {
    var target by mutableStateOf<ContextMenuTarget?>(null)

    /** The last drag that began where a menu could have opened. */
    internal var drag: PersonDrag? = null

    /** Puts whoever is dragged back. False if nobody is. */
    fun cancelDrag(): Boolean {
        val current = drag?.takeIf { it.dragging } ?: return false
        current.end(drop = false)
        return true
    }
}

val LocalContextMenu = compositionLocalOf { ContextMenuState() }

private class MenuAction(val icon: IconName, val label: String, val danger: Boolean = false, val run: () -> Unit)
private class MenuContent(val title: String, val actions: List<MenuAction>, val person: Person? = null)

/**
 * Opens the menu of [subject] with a right click or by holding. Goes before what makes it clickable.
 *
 * With [source] it can be dragged as well: right away with a mouse, or by moving on after holding, which closes the menu again.
 */
@Composable
fun Modifier.contextMenu(subject: MenuSubject, avatarSize: Dp? = null, source: DragSource? = null): Modifier {
    val menu = LocalContextMenu.current
    val haptics = LocalHapticFeedback.current
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val current by rememberUpdatedState(subject)
    val currentAvatar by rememberUpdatedState(avatarSize)
    val currentSource by rememberUpdatedState(source)
    val density = LocalDensity.current

    fun open(pointer: Offset?) {
        val c = coords[0]?.takeIf { it.isAttached } ?: return
        val anchor = if (pointer == null || currentAvatar != null) c.boundsInWindow() else Rect(c.localToWindow(pointer), 0f)
        menu.target = ContextMenuTarget(current, anchor, centered = pointer == null || currentAvatar != null, avatarSize = currentAvatar)
    }

    return this
        .onGloballyPositioned {
            coords[0] = it
            source?.drag?.placed(source.personId, it, with(density) { (2.dp + (avatarSize ?: 0.dp) / 2).toPx() })
        }
        .semantics {
            onLongClick(label = strings.showOptions) {
                open(null)
                true
            }
        }
        .pointerInput(menu) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press) continue
                    val down = event.changes.first()
                    if (event.buttons.isSecondaryPressed) {
                        down.consume()
                        open(down.position)
                    } else if (event.changes.size == 1) {
                        val from = currentSource
                        val byMouse = from != null && down.type == PointerType.Mouse
                        if (byMouse) from.drag.mouseOnPerson = true
                        val press = try {
                            awaitPress(down)
                        } finally {
                            from?.drag?.mouseOnPerson = false
                        }
                        if (press == PressResult.HELD) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            open(null)
                        } else if (press != PressResult.MOVED || !byMouse) {
                            continue
                        }
                        // From here on, letting go isn't a click any more
                        fun start(at: Offset) {
                            val cell = coords[0]?.takeIf { it.isAttached } ?: return
                            menu.target = null
                            menu.drag = from?.drag
                            from?.drag?.start(from.personId, from.days, currentAvatar ?: RADAR_AVATAR_SIZE, cell.localToWindow(at))
                        }
                        var dragging = false
                        if (press == PressResult.MOVED) {
                            start(down.position)
                            dragging = true
                        }
                        try {
                            do {
                                val rest = awaitPointerEvent(PointerEventPass.Initial)
                                val change = rest.changes.firstOrNull { it.id == down.id }
                                // It arrives already consumed if the system took it away
                                val cancelled = change == null || change.isConsumed
                                rest.changes.forEach { it.consume() }
                                if (from == null || cancelled) continue
                                if (!dragging && change.pressed && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    start(down.position)
                                    dragging = true
                                }
                                if (dragging) {
                                    coords[0]?.takeIf { it.isAttached }?.let { from.drag.move(it.localToWindow(change.position)) }
                                    if (!change.pressed) from.drag.end(drop = true)
                                }
                            } while (rest.changes.any { it.pressed })
                        } finally {
                            // Does nothing if they were dropped
                            if (dragging) from?.drag?.end(drop = false)
                        }
                    }
                }
            }
        }
}

private enum class PressResult { HELD, MOVED, OVER }

/** Waits until [down] is a long press, moved, or over. It's also over once something scrolls or is swiped. */
private suspend fun AwaitPointerEventScope.awaitPress(down: PointerInputChange): PressResult {
    val slop = if (down.type == PointerType.Mouse) MOUSE_SLOP.toPx() else viewConfiguration.touchSlop
    return withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var result = PressResult.OVER
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull { it.id == down.id }
            val taken = event.type == PointerEventType.Move && event.changes.any { it.isConsumed }
            if (change == null || !change.pressed || event.changes.size > 1 || taken) break
            if ((change.position - down.position).getDistance() > slop) {
                result = PressResult.MOVED
                break
            }
        }
        result
    } ?: PressResult.HELD
}

/** How far a mouse may move while clicking. */
private val MOUSE_SLOP = 5.dp

/**
 * What a tap on the thing already does isn't repeated here. Without [roomy], people keep to the short list
 * and are edited and deleted on their page. Null once the subject is gone.
 */
@Suppress("DEPRECATION")
private fun menuFor(
    subject: MenuSubject,
    state: AppState,
    roomy: Boolean,
    clipboard: ClipboardManager,
    onNavigate: (String) -> Unit
): MenuContent? {
    fun edit(sheet: SheetState) = MenuAction(IconName.EDIT, strings.edit) { SpheresStore.openSheet(sheet) }
    fun delete(run: () -> Unit) = MenuAction(IconName.TRASH, strings.delete, danger = true, run = run)
    fun copy(text: String) = MenuAction(IconName.NOTE, strings.copy) {
        clipboard.setText(AnnotatedString(text))
        SpheresStore.showToast(strings.copied)
    }

    return when (subject) {
        is MenuSubject.OfPerson -> state.people.firstOrNull { it.id == subject.id }?.let { person ->
            val sphere = state.spheres.firstOrNull { it.id == subject.inSphere && it.id in person.sphereIds }
            val event = state.events.firstOrNull { it.id == subject.atEvent && it.id in person.eventIds }
            MenuContent(person.name, person = person, actions = listOfNotNull(
                MenuAction(IconName.CHECK, strings.checkIn) { SpheresStore.quickCheckIn(person.id) },
                MenuAction(IconName.CHAT, strings.logInteraction) { SpheresStore.openSheet(SheetState.Log(person.id, LogMode.INTERACTION)) },
                MenuAction(IconName.NOTE, strings.addANote) { SpheresStore.openSheet(SheetState.Log(person.id, LogMode.NOTE)) },
                MenuAction(IconName.SNOOZE, strings.waitThreeDays) { SpheresStore.snooze(person.id, 3) }.takeIf { person.intervalDays != null },
                edit(SheetState.EditPerson(person.id)).takeIf { roomy },
                sphere?.let {
                    MenuAction(IconName.CLOSE, strings.removeFromSphere) {
                        SpheresStore.setMembership(person.id, it.id, false)
                        SpheresStore.showToast(strings.removedFrom(it.name)) { SpheresStore.setMembership(person.id, it.id, true) }
                    }
                },
                event?.let {
                    MenuAction(IconName.CLOSE, strings.removeFromEvent) {
                        SpheresStore.updatePerson(person.id) { p -> p.copy(eventIds = p.eventIds - it.id) }
                        SpheresStore.showToast(strings.removedFrom(it.name)) {
                            SpheresStore.updatePerson(person.id) { p -> p.copy(eventIds = p.eventIds - it.id + it.id) }
                        }
                    }
                },
                delete { SpheresStore.deletePerson(person.id) }.takeIf { roomy }
            ))
        }
        is MenuSubject.OfSphere -> state.spheres.firstOrNull { it.id == subject.id }?.let { sphere ->
            MenuContent(sphere.name, listOf(
                MenuAction(IconName.PLUS, strings.newPerson) { SpheresStore.openSheet(SheetState.AddPerson(sphereId = sphere.id)) },
                MenuAction(IconName.PARTY, strings.newEvent) { onNavigate("/events/${SpheresStore.addEvent(sphereIds = listOf(sphere.id))}") },
                edit(SheetState.SphereEdit(sphere.id)),
                delete { SpheresStore.deleteSphere(sphere.id) }
            ))
        }
        is MenuSubject.OfEvent -> state.events.firstOrNull { it.id == subject.id }?.let { event ->
            MenuContent(event.name, listOf(
                edit(SheetState.EventEdit(event.id)),
                delete { SpheresStore.deleteEvent(event.id) }
            ))
        }
        is MenuSubject.OfEntry -> state.entries.firstOrNull { it.id == subject.id }?.let { entry ->
            val person = state.people.firstOrNull { it.id == entry.personId }
            val kind = entryLabel(entry)
            MenuContent(if (subject.withPerson && person != null) "$kind · ${person.name}" else kind, listOfNotNull(
                entry.text.takeIf { it.isNotBlank() }?.let(::copy),
                delete { SpheresStore.deleteEntry(entry.id) }
            ))
        }
        is MenuSubject.OfGift -> state.people.firstOrNull { it.id == subject.personId }?.gifts?.firstOrNull { it.id == subject.id }?.let { gift ->
            MenuContent(gift.text, listOf(
                copy(gift.text),
                delete { SpheresStore.deleteGift(subject.personId, gift) }
            ))
        }
        is MenuSubject.OfItem -> state.items.firstOrNull { it.id == subject.id }?.let { item ->
            MenuContent(item.text, listOf(
                copy(item.text),
                delete { SpheresStore.deleteItem(item) }
            ))
        }
        is MenuSubject.OfDate -> state.dates.firstOrNull { it.id == subject.id }?.let { date ->
            MenuContent(date.label, listOf(delete { SpheresStore.deleteDate(date) }))
        }
        is MenuSubject.OfFact -> state.people.firstOrNull { it.id == subject.personId }?.facts?.firstOrNull { it.id == subject.id }?.let { fact ->
            MenuContent(fact.label, listOf(
                copy(fact.value.trim()),
                delete { SpheresStore.deleteFact(subject.personId, fact) }
            ))
        }
    }
}

private val MENU_WIDTH = 232.dp
private val MENU_GAP = 8.dp
private val MENU_EDGE = 12.dp
private val ITEM_HEIGHT = 44.dp

/** Shows the one menu that's open, above everything else. */
// LocalClipboard has no way to build a text entry from common code
@Suppress("DEPRECATION")
@Composable
fun ContextMenuHost(menu: ContextMenuState, onNavigate: (String) -> Unit) {
    val target = menu.target
    val state by SpheresStore.state.collectAsState()
    val clipboard = LocalClipboardManager.current
    // Keeps showing what it was about while it fades out
    var shown by remember { mutableStateOf<Pair<ContextMenuTarget, MenuContent>?>(null) }
    val roomy = !LocalWindowClass.current.isCompact
    val content = remember(target, state, roomy) { target?.let { menuFor(it.subject, state, roomy, clipboard, onNavigate) } }
    if (target != null && content != null) shown = target to content

    val visible = target != null && content != null
    val close = { menu.target = null }
    val backProgress = rememberPredictiveBack(enabled = visible, onBack = close)

    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
        val (at, items) = shown ?: return@AnimatedVisibility
        var origin by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionInWindow() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .animateEnterExit(enter = fadeIn(tween(150)), exit = fadeOut(tween(130)))
                    .predictiveBackScrim(backProgress)
                    .background(Scrim.copy(alpha = 0.7f))
                    .onSecondaryClick { close() }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close)
            )

            val anchor = at.anchor.translate(-origin)
            val person = items.person
            if (at.avatarSize != null && person != null) LiftedAvatar(person, at.avatarSize, anchor)

            val density = LocalDensity.current
            val screenHeight = maxHeight
            // Good enough to pick a side, the exact place follows from its real size
            val expectedHeight = ITEM_HEIGHT * items.actions.size + 64.dp
            val below = with(density) { anchor.bottom.toDp() } + MENU_GAP + expectedHeight + MENU_EDGE < screenHeight
            val growFrom = TransformOrigin(if (at.centered) 0.5f else 0f, if (below) 0f else 1f)

            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val panel = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        val edge = MENU_EDGE.roundToPx()
                        val gap = if (at.centered) MENU_GAP.toPx() else 0f
                        val x = if (at.centered) anchor.center.x - panel.width / 2f else anchor.left
                        val y = if (below) anchor.bottom + gap else anchor.top - gap - panel.height
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            panel.place(
                                x.toInt().coerceIn(edge, (constraints.maxWidth - panel.width - edge).coerceAtLeast(edge)),
                                y.toInt().coerceIn(edge, (constraints.maxHeight - panel.height - edge).coerceAtLeast(edge))
                            )
                        }
                    }
                    .animateEnterExit(
                        enter = fadeIn(tween(130)) + scaleIn(
                            initialScale = 0.90f,
                            transformOrigin = growFrom,
                            animationSpec = spring(stiffness = 620f, dampingRatio = 0.82f)
                        ),
                        exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.92f, transformOrigin = growFrom, animationSpec = tween(120))
                    )
                    .predictiveBackShrink(backProgress, growFrom)
            ) {
                PixelPanel(
                    tone = PanelTone.WHITE,
                    modifier = Modifier
                        .width(MENU_WIDTH)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = screenHeight - 64.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = items.title,
                            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        for (action in items.actions) {
                            MenuItem(action) {
                                close()
                                action.run()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.animation.AnimatedVisibilityScope.LiftedAvatar(person: Person, size: Dp, anchor: Rect) {
    val lift by transition.animateDp(
        transitionSpec = { spring(stiffness = 580f, dampingRatio = 0.82f) },
        label = "avatarOffset"
    ) { if (it == EnterExitState.Visible) (-4).dp else 0.dp }
    val scale by transition.animateFloat(
        transitionSpec = { spring(stiffness = 580f, dampingRatio = 0.82f) },
        label = "avatarScale"
    ) { if (it == EnterExitState.Visible) 1.04f else 1f }
    with(LocalDensity.current) {
        Box(
            modifier = Modifier
                .offset(x = anchor.left.toDp(), y = anchor.top.toDp() + lift)
                .width(anchor.width.toDp())
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            contentAlignment = Alignment.Center
        ) {
            AvatarRender(
                name = person.name,
                colorHex = intervalInfo(person.intervalDays).color,
                config = person.avatar,
                photoUrl = person.photoUrl,
                size = size
            )
        }
    }
}

@Composable
private fun MenuItem(action: MenuAction, onClick: () -> Unit) {
    val color = if (action.danger) DangerText else Ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ITEM_HEIGHT)
            .hoverHighlight()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelIcon(name = action.icon, size = 20.dp, tint = color)
        Text(
            text = action.label,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 15.sp, color = color),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
