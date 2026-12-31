package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.domain.addLabel
import de.koenidv.spheres.domain.giftList
import de.koenidv.spheres.domain.firstName
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.layout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.PixelSheet

@Composable
fun SheetHost(
    onNavigate: (String) -> Unit
) {
    val state by SpheresStore.state.collectAsState()
    val sheet = state.sheet

    var lastSheet by remember { mutableStateOf<SheetState?>(sheet) }
    if (sheet != null) {
        lastSheet = sheet
    }
    val activeSheet = sheet ?: lastSheet

    // One draft from opening to closing. It's kept up here because the sheet below is replaced by a dialog, and
    // starts over, when the window gets wider.
    val open = sheet != null
    val session = remember { intArrayOf(0) }
    remember(open) { if (open) session[0]++ }
    val scope = rememberCoroutineScope()
    val draft = remember(activeSheet, session[0]) {
        when (activeSheet) {
            is SheetState.AddPerson -> PersonDraft(existing = null, seed = activeSheet, scope = scope)
            is SheetState.EditPerson -> SpheresStore.state.value.people.firstOrNull { it.id == activeSheet.personId }
                ?.let { PersonDraft(existing = it, seed = SheetState.AddPerson(), scope = scope) }
            else -> null
        }
    }

    val focusManager = LocalFocusManager.current
    val nameOf = { id: String -> firstName(state.people.firstOrNull { it.id == id }?.name ?: strings.someone) }
    val title = when (activeSheet) {
        is SheetState.AddPerson, is SheetState.EditPerson -> draft?.title
        is SheetState.AboutEdit -> strings.aboutName(nameOf(activeSheet.personId))
        is SheetState.GiftEdit -> {
            val list = state.customization.giftList
            if (list == null || list.addLabel != list.name) strings.giftFor(nameOf(activeSheet.personId)) else "${list.name} · ${nameOf(activeSheet.personId)}"
        }
        is SheetState.FactEdit -> strings.rememberAbout(nameOf(activeSheet.personId))
        is SheetState.ItemEdit -> state.customization.blocks.firstOrNull { it.id == activeSheet.listId }?.name?.let { "$it · ${nameOf(activeSheet.personId)}" }
        is SheetState.MyFace -> strings.thisIsYou
        is SheetState.TextEdit -> state.customization.blocks.firstOrNull { it.id == activeSheet.blockId }?.name?.let { "$it · ${nameOf(activeSheet.personId)}" }
        is SheetState.DateEdit -> {
            val name = state.customization.blocks.firstOrNull { it.id == activeSheet.blockId }?.name ?: activeSheet.label
            if (name != null) "$name · ${nameOf(activeSheet.personId)}" else strings.dayFor(nameOf(activeSheet.personId))
        }
        is SheetState.BlockEdit -> if (activeSheet.blockId != null) strings.editBlock else strings.newBlock
        is SheetState.RhythmEdit -> if (activeSheet.days != null) strings.editRhythm else strings.newRhythm
        is SheetState.InteractionTypeEdit -> if (activeSheet.typeId != null) strings.editType else strings.newType
        is SheetState.SphereEdit -> if (activeSheet.sphereId != null) strings.editSphere else strings.newSphere
        is SheetState.EventEdit -> strings.editEvent
        is SheetState.LocationEdit -> strings.location
        is SheetState.MissingLocations -> strings.missingLocation
        is SheetState.PickPerson -> if (activeSheet.then == LogMode.NOTE) strings.noteAboutWho else strings.whoWasIt
        is SheetState.LinkContact -> strings.whoIs(activeSheet.contactName)
        is SheetState.Assistant -> strings.assistant
        else -> null
    }

    PixelSheet(
        open = sheet != null,
        onClose = { SpheresStore.closeSheet() },
        onBack = {
            SpheresStore.backSheet()
            // Nothing to type in the menu
            if (SpheresStore.state.value.sheet is SheetState.Action) focusManager.clearFocus(force = true)
        },
        canGoBack = { SpheresStore.canGoBackInSheet },
        title = title,
        // These scroll on their own, to keep a search field or button in place
        scrollable = activeSheet !is SheetState.PickPerson &&
            activeSheet !is SheetState.AddPerson &&
            activeSheet !is SheetState.EditPerson &&
            activeSheet !is SheetState.LinkContact &&
            activeSheet !is SheetState.MissingLocations
    ) {
        AnimatedContent(
            targetState = activeSheet,
            contentKey = { it?.let { s -> s::class } },
            transitionSpec = {
                // The size is animated below, once is enough
                (fadeIn(tween(140)) togetherWith fadeOut(tween(110))).using(null)
            },
            modifier = Modifier
                .fillMaxWidth()
                // While the keyboard opens there's less room than the animation wants. Compose would center what
                // doesn't fit, so the top slid out of view and came back.
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.place(0, (placeable.measuredHeight - placeable.height) / 2)
                    }
                }
                .animateContentSize(spring(stiffness = 500f, dampingRatio = 0.92f))
        ) { current ->
            when (current) {
                is SheetState.Action -> ActionSheet(onNavigate = onNavigate)
                is SheetState.AddPerson, is SheetState.EditPerson -> {
                    // Keeps showing the form while it fades out for another sheet
                    val shown = remember { mutableStateOf(draft) }
                    if (draft != null && current == activeSheet) shown.value = draft
                    shown.value?.let { key(it) { it.Form() } }
                }
                is SheetState.AboutEdit -> AboutSheet(sheet = current)
                is SheetState.GiftEdit -> GiftSheet(sheet = current)
                is SheetState.FactEdit -> FactSheet(sheet = current)
                is SheetState.ItemEdit -> ItemSheet(sheet = current)
                is SheetState.DateEdit -> DateSheet(sheet = current)
                is SheetState.MyFace -> MyFaceSheet()
                is SheetState.TextEdit -> TextSheet(sheet = current)
                is SheetState.BlockEdit -> BlockSheet(sheet = current)
                is SheetState.RhythmEdit -> RhythmSheet(sheet = current)
                is SheetState.InteractionTypeEdit -> InteractionTypeSheet(sheet = current)
                is SheetState.SphereEdit -> SphereSheet(sheet = current)
                is SheetState.EventEdit -> EventSheet(sheet = current)
                is SheetState.LocationEdit -> LocationSheet(sheet = current)
                is SheetState.MissingLocations -> MissingLocationsSheet()
                is SheetState.PickPerson -> PickPersonSheet(sheet = current)
                is SheetState.LinkContact -> LinkContactPickPersonSheet(sheet = current)
                is SheetState.Log -> LogSheet(sheet = current)
                is SheetState.EditEntry -> EditEntrySheet(sheet = current)
                is SheetState.Paywall -> UnlockSheet(sheet = current)
                is SheetState.Assistant -> AssistantSheet()
                is SheetState.Reminders -> RemindersSheet()
                null -> Unit
            }
        }
    }
}
