package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.ui.components.handCursor
import de.koenidv.spheres.domain.detailsToAsk
import de.koenidv.spheres.ui.components.iconNamed
import de.koenidv.spheres.ui.theme.strongOnTint
import de.koenidv.spheres.domain.has
import de.koenidv.spheres.domain.GIFTS_LIST
import de.koenidv.spheres.domain.DETAILS_BLOCK
import de.koenidv.spheres.domain.ABOUT_BLOCK
import de.koenidv.spheres.domain.BIRTHDAY_BLOCK
import de.koenidv.spheres.domain.addLabel
import de.koenidv.spheres.domain.giftList
import de.koenidv.spheres.ui.components.withPrice
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.ui.components.DeleteButton
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import de.koenidv.spheres.ui.components.HoldBackWhile
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.BoxScope
import de.koenidv.spheres.platform.decodeImageBitmap
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.platform.rememberPhotoPickerLauncher
import de.koenidv.spheres.ui.components.PhotoCropDialog
import de.koenidv.spheres.ui.components.randomAvatarConfig
import de.koenidv.spheres.data.ContactChange
import de.koenidv.spheres.domain.AvatarConfig
import de.koenidv.spheres.domain.Fact
import de.koenidv.spheres.ui.components.defaultAvatarConfig
import de.koenidv.spheres.domain.Gift
import de.koenidv.spheres.domain.sphereIdsViaEvents
import de.koenidv.spheres.platform.hasContactPicker
import de.koenidv.spheres.platform.randomUuid
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.LocalScreenActive
import de.koenidv.spheres.ui.components.PixelToggle
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.ui.components.rememberPredictiveBack
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.WeeklyPink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.mixColors
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.components.TileLabel
import de.koenidv.spheres.ui.components.Tile
import de.koenidv.spheres.ui.components.tileRows
import de.koenidv.spheres.ui.components.pixelClickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.PaywallReason
import de.koenidv.spheres.data.PlaceKind
import de.koenidv.spheres.data.PlaceResult
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.FREE_CONNECTIONS_LIMIT
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.rhythmText
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.UNTRACKED_COLOR
import de.koenidv.spheres.domain.birthdayToEpochMillis
import de.koenidv.spheres.domain.canAddPerson
import de.koenidv.spheres.domain.epochMillisToBirthday
import de.koenidv.spheres.domain.formatBirthday
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.platform.PickedContact
import de.koenidv.spheres.platform.rememberContactPickerLauncher
import de.koenidv.spheres.ui.components.AvatarRender
import de.koenidv.spheres.ui.components.rememberDatePicker
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.Field
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PixelPanel
import de.koenidv.spheres.ui.components.PixelTextInput
import de.koenidv.spheres.ui.components.autoFocus
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor

private enum class PersonSubView { FORM, AVATAR, LOCATION }

/**
 * What's typed into the form for adding someone, or for editing [existing] as they were when the sheet opened.
 * Lives outside the sheet, which is built anew when the window turns from compact to wide. [scope] has to
 * outlive the sheet too, so saving isn't cut off.
 */
class PersonDraft(
    val existing: Person?,
    private val seed: SheetState.AddPerson,
    private val scope: CoroutineScope
) {
    private var subView by mutableStateOf(PersonSubView.FORM)
    private val formScroll = ScrollState(0)
    private val lookScroll = ScrollState(0)
    private var batch by mutableStateOf<List<PickedContact>?>(null)
    private var skipped by mutableIntStateOf(0)
    private var name by mutableStateOf(existing?.name ?: seed.name ?: "")
    private var interval by mutableStateOf(if (existing != null) existing.intervalDays else seed.intervalDays ?: 30)
    private var sphereIds by mutableStateOf(existing?.sphereIds ?: listOfNotNull(seed.sphereId))
    private var birthday by mutableStateOf(existing?.birthday)
    private var note by mutableStateOf(existing?.note ?: seed.note ?: "")
    private var noteOpen by mutableStateOf(note.isNotBlank())
    private var focusNote by mutableStateOf(false)
    private var gifts by mutableStateOf(existing?.gifts.orEmpty())
    private var facts by mutableStateOf(existing?.facts.orEmpty())
    // The row that was just added, or whose label was just picked, to type in right away
    private var focusLabel by mutableStateOf<String?>(null)
    private var focusValue by mutableStateOf<String?>(null)
    private var city by mutableStateOf(existing?.city ?: "")
    private var address by mutableStateOf(existing?.address)
    private var country by mutableStateOf(existing?.country)
    private var lat by mutableStateOf(existing?.lat)
    private var lng by mutableStateOf(existing?.lng)
    private var avatar by mutableStateOf(existing?.avatar)
    /** Faces nobody changed are made from the name. Someone who is only renamed keeps theirs. */
    private val face: AvatarConfig?
        get() = avatar ?: existing?.let { defaultAvatarConfig(it.name) }
    private var photoUrl by mutableStateOf(existing?.photoUrl?.ifBlank { null })
    private var photoBytes by mutableStateOf<ByteArray?>(null)
    private var photoBitmap by mutableStateOf<ImageBitmap?>(null)
    /** The photo as it was picked, to crop it again. */
    private var photoSource by mutableStateOf<ByteArray?>(null)
    private var cropping by mutableStateOf<ByteArray?>(null)
    private var contact by mutableStateOf<ContactChange>(ContactChange.Keep)
    private val linkedBefore = existing != null && (existing.contactName != null || existing.contactPhoneHashes.isNotEmpty() ||
        SpheresStore.getLocalContactId(existing.id) != null)
    private var saving by mutableStateOf(false)
    private var errorText by mutableStateOf<String?>(null)

    val title: String
        get() = when {
            subView == PersonSubView.AVATAR -> "Their look"
            existing == null -> "New person"
            else -> "Edit person"
        }

    /** A photo can take a while to upload, and the sheet may be closed by then. */
    private fun isOpen() = existing != null &&
        (SpheresStore.state.value.sheet as? SheetState.EditPerson)?.personId == existing.id

    /** Nothing is saved before the button is pressed. */
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun Form() {
        val state by SpheresStore.state.collectAsState()
        val spheres = state.spheres
        val people = state.people
        val margin = with(LocalDensity.current) { 56.dp.toPx() }
        val spec = remember(margin) { MarginBringIntoViewSpec(margin) }
        // A search for a place can be left at any time, the rest of the form can't
        HoldBackWhile(subView == PersonSubView.FORM && (existing != null || name.isNotBlank() || batch != null))
        val viaEvents = remember(state.events) { existing?.let { sphereIdsViaEvents(it, state.events) }.orEmpty() }

        val openView = { view: PersonSubView ->
            // Or the last row would take the focus again on the way back
            focusNote = false
            focusLabel = null
            focusValue = null
            subView = view
        }

        // Back leaves the avatar or location first, and doesn't throw the whole form away
        rememberPredictiveBack(enabled = subView != PersonSubView.FORM && LocalScreenActive.current, overKeyboard = true) {
            subView = PersonSubView.FORM
        }

        val pickContact = rememberContactPickerLauncher(allowMultiple = existing == null) { picked ->
            val valid = picked.filter { it.name.isNotBlank() }
            if (valid.size == 1) {
                val c = valid[0]
                if (existing == null || name.isBlank()) name = c.name.trim()
                contact = ContactChange.Link(c.contactId?.ifBlank { null }, c.name.trim(), c.phoneNumbers)
                // Only fills in what isn't known yet. A place is taken as a whole, so a street never ends up in the wrong city.
                if (city.isBlank() && address == null && country == null && lat == null && lng == null) {
                    city = c.city?.trim().orEmpty()
                    address = c.address?.trim()?.ifEmpty { null }
                    country = c.country?.trim()?.ifEmpty { null }
                }
                if (birthday == null) birthday = c.birthday
                return@rememberContactPickerLauncher
            }
            val knownNames = people.map { it.name.trim().lowercase() }.toMutableSet()
            val knownContactIds = SpheresStore.getLocalContactLinks().values.toMutableSet()
            val fresh = valid.filter { c ->
                val cid = c.contactId
                if (cid != null && cid in knownContactIds) return@filter false
                val key = c.name.trim().lowercase()
                if (knownNames.contains(key)) false else {
                    knownNames.add(key)
                    if (cid != null) knownContactIds.add(cid)
                    true
                }
            }
            skipped = valid.size - fresh.size
            if (fresh.isNotEmpty()) {
                batch = fresh
            } else if (valid.isNotEmpty()) {
                SpheresStore.showToast(
                    if (valid.size == 1) "Already one of your people" else "They're all here already"
                )
            }
        }

        val toggleSphere = { id: String ->
            sphereIds = if (sphereIds.contains(id)) sphereIds - id else sphereIds + id
        }

        val submit: () -> Unit = {
            val currentBatch = batch
            val cleanGifts = gifts.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
            val cleanFacts = facts
                .map { it.copy(label = it.label.trim().ifEmpty { "Detail" }, value = it.value.trim()) }
                .filter { it.value.isNotEmpty() }
            if (existing != null) {
                if (name.isNotBlank() && !saving) {
                    saving = true
                    errorText = null
                    scope.launch {
                        val result = SpheresStore.editPerson(
                            personId = existing.id,
                            contact = contact,
                            newPhotoBytes = photoBytes,
                            removePhoto = photoUrl == null && photoBytes == null,
                        ) {
                            it.copy(
                                name = name.trim(),
                                intervalDays = interval,
                                dismissedAt = if (interval != null && interval != existing.intervalDays) null else it.dismissedAt,
                                sphereIds = sphereIds,
                                birthday = birthday,
                                note = note.trim(),
                                gifts = cleanGifts,
                                facts = cleanFacts,
                                city = city.trim().ifEmpty { null },
                                address = address,
                                country = country,
                                lat = lat,
                                lng = lng,
                                avatar = if (name.trim() == existing.name) avatar else face,
                            )
                        }
                        saving = false
                        if (result.isSuccess) {
                            haptic(Haptic.SUCCESS)
                            if (city.isNotBlank() && lat == null) SpheresStore.geocodeMissingCities()
                            if (isOpen()) SpheresStore.closeSheet()
                            SpheresStore.showToast("Saved")
                        } else {
                            val problem = result.exceptionOrNull()?.message ?: "Couldn't save that. Try again?"
                            if (isOpen()) errorText = problem else SpheresStore.showToast(problem)
                        }
                    }
                }
            } else if (currentBatch != null) {
                if (!canAddPerson(people.size, state.isUnlimited, currentBatch.size)) {
                    SpheresStore.openSheet(
                        SheetState.Paywall(reason = PaywallReason.ConnectionsLimit, returnTo = seed)
                    )
                } else {
                    for (c in currentBatch) {
                        SpheresStore.addPerson(
                            name = c.name.trim(),
                            intervalDays = interval,
                            sphereIds = sphereIds,
                            birthday = c.birthday,
                            city = c.city?.trim()?.ifEmpty { null },
                            address = c.address?.trim()?.ifEmpty { null },
                            country = c.country?.trim()?.ifEmpty { null },
                            contactId = c.contactId,
                            contactName = c.name.trim(),
                            phoneNumbers = c.phoneNumbers,
                        )
                    }
                    SpheresStore.geocodeMissingCities()
                    haptic(Haptic.SUCCESS)
                    SpheresStore.showToast("Added ${currentBatch.size} ${if (currentBatch.size == 1) "person" else "people"}")
                    SpheresStore.closeSheet()
                }
            } else {
                val n = name.trim()
                if (n.isNotEmpty()) {
                    if (!canAddPerson(people.size, state.isUnlimited, 1)) {
                        SpheresStore.openSheet(
                            SheetState.Paywall(reason = PaywallReason.ConnectionsLimit, returnTo = seed)
                        )
                    } else {
                        val linked = contact as? ContactChange.Link
                        SpheresStore.addPerson(
                            name = n,
                            intervalDays = interval,
                            sphereIds = sphereIds,
                            birthday = birthday,
                            note = note.trim(),
                            city = city.trim().ifEmpty { null },
                            address = address,
                            country = country,
                            lat = lat,
                            lng = lng,
                            avatar = avatar,
                            photoBytes = photoBytes,
                            contactId = linked?.id,
                            contactName = linked?.name,
                            phoneNumbers = linked?.phoneNumbers.orEmpty(),
                            gifts = cleanGifts,
                            facts = cleanFacts,
                        )
                        if (city.isNotBlank() && (lat == null || lng == null)) {
                            SpheresStore.geocodeMissingCities()
                        }
                        haptic(Haptic.SUCCESS)
                        SpheresStore.showToast("Added $n")
                        SpheresStore.closeSheet()
                    }
                }
            }
        }

        val accentHex = intervalInfo(interval).color
        val accentColor = parseHexColor(accentHex)

        AnimatedContent(
            targetState = subView,
            transitionSpec = {
                (fadeIn(tween(140)) togetherWith fadeOut(tween(110))).using(
                    SizeTransform(clip = false)
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { currentView ->
            when (currentView) {
                PersonSubView.AVATAR -> Look(accentHex, accentColor)

                PersonSubView.LOCATION -> {
                    val cleanCity = city.trim().ifEmpty { null }
                    val hasLoc = cleanCity != null || !address.isNullOrBlank()
                    val existingLabel = listOfNotNull(address, cleanCity).joinToString(", ").ifBlank { null }
                    val initialPlace = remember(lat, lng, cleanCity, address, country) {
                        val la = lat
                        val ln = lng
                        val title = address ?: cleanCity
                        if (la != null && ln != null && title != null) {
                            PlaceResult(
                                title = title,
                                subtitle = if (address != null) listOfNotNull(cleanCity, country).joinToString(", ") else country.orEmpty(),
                                city = cleanCity,
                                address = address,
                                country = country,
                                lat = la,
                                lng = ln,
                                kind = if (address != null) PlaceKind.ADDRESS else PlaceKind.CITY,
                            )
                        } else null
                    }
                    val personPreview = remember(name, interval, avatar, photoUrl, cleanCity, address, country, lat, lng) {
                        Person(
                            id = "__draft__",
                            name = name.trim().ifEmpty { "New" },
                            intervalDays = interval,
                            avatar = face,
                            photoUrl = photoUrl,
                            city = cleanCity,
                            address = address,
                            country = country,
                            lat = lat,
                            lng = lng,
                            createdAt = 0L,
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SubViewHeader(
                            title = "Location",
                            onBack = { subView = PersonSubView.FORM }
                        )
                        LocationEditor(
                            stateKey = "person_location",
                            personPreview = personPreview,
                            initialPlace = initialPlace,
                            initialPrecision = if (address != null) PlaceKind.ADDRESS else PlaceKind.CITY,
                            hasExistingLocation = hasLoc,
                            existingLocationLabel = existingLabel,
                            saveLabel = "Done",
                            onSavePlace = { newCity, newAddress, newCountry, newLat, newLng ->
                                city = newCity.orEmpty()
                                address = newAddress
                                country = newCountry
                                lat = newLat
                                lng = newLng
                                subView = PersonSubView.FORM
                            },
                            onClear = {
                                city = ""
                                address = null
                                country = null
                                lat = null
                                lng = null
                                subView = PersonSubView.FORM
                            }
                        )
                    }
                }

                PersonSubView.FORM -> CompositionLocalProvider(LocalBringIntoViewSpec provides spec, LocalFormScroll provides formScroll) {
                    val currentBatch = batch
                    val batchExceedsLimit = currentBatch != null && !canAddPerson(people.size, state.isUnlimited, currentBatch.size)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // The button stays put below, so a small change doesn't need a trip to the end of the form
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(formScroll)
                                    .padding(top = 4.dp, bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                if (currentBatch != null) {
                                    Field(label = "${currentBatch.size} from contacts") {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            currentBatch.forEach { c ->
                                                Row(
                                                    modifier = Modifier
                                                        .heightIn(min = 40.dp)
                                                        .pixelClickable(PxClipShape, FieldBg) {
                                                            val rest = currentBatch.filter { it != c }
                                                            batch = rest.ifEmpty { null }
                                                        }
                                                        .padding(start = 4.dp, end = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    PixelAvatar(
                                                        name = c.name,
                                                        colorHex = intervalInfo(interval).color,
                                                        size = 32.dp
                                                    )
                                                    Text(
                                                        text = c.name,
                                                        style = TextStyle(
                                                            fontFamily = SansFontFamily(),
                                                            fontWeight = FontWeight.Medium,
                                                            fontSize = 14.sp,
                                                            color = Ink
                                                        )
                                                    )
                                                    PixelIcon(
                                                        name = IconName.CLOSE,
                                                        size = 14.dp,
                                                        tint = Ink.copy(alpha = 0.4f)
                                                    )
                                                }
                                            }
                                        }
                                        if (skipped > 0) {
                                            Text(
                                                text = "$skipped already here, so we skipped ${if (skipped == 1) "them" else "those"}.",
                                                style = TextStyle(
                                                    fontFamily = SansFontFamily(),
                                                    fontSize = 13.sp,
                                                    color = Muted
                                                ),
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                        if (batchExceedsLimit) {
                                            val over = (people.size + currentBatch.size) - FREE_CONNECTIONS_LIMIT
                                            Spacer(modifier = Modifier.height(10.dp))
                                            PixelPanel(color = Amber) {
                                                Text(
                                                    text = "That's $over more than your $FREE_CONNECTIONS_LIMIT free spots. Tap someone above to leave them out, or get Unlimited.",
                                                    style = TextStyle(
                                                        fontFamily = SansFontFamily(),
                                                        fontSize = 13.sp,
                                                        lineHeight = 19.sp,
                                                        color = Ink
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LookScene(accentHex, accentColor, onClick = { openView(PersonSubView.AVATAR) }) {
                                        SceneButton(IconName.EDIT, "Look", Modifier.align(Alignment.TopEnd)) { openView(PersonSubView.AVATAR) }
                                    }
                                    val change = contact
                                    val linkedName = when (change) {
                                        is ContactChange.Link -> change.name
                                        ContactChange.Unlink -> null
                                        ContactChange.Keep -> if (linkedBefore) existing?.contactName ?: "your phone contact" else null
                                    }
                                    RowGroup {
                                        row("name") {
                                            PixelTextInput(
                                                value = name,
                                                onValueChange = { name = it },
                                                placeholder = "What's their name?",
                                                modifier = Modifier
                                                    .height(56.dp)
                                                    .autoFocus(enabled = remember { existing == null && name.isBlank() })
                                            )
                                        }
                                        if (linkedName != null || hasContactPicker) row("contact") {
                                            ContactRow(linkedName, onPick = pickContact) {
                                                contact = if (linkedBefore) ContactChange.Unlink else ContactChange.Keep
                                            }
                                        }
                                    }
                                }

                                Question("How often do you want to talk?") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val rhythms = allRhythms
                                        // A rhythm that was deleted since stays pickable for as long as they have it
                                        val extra = interval?.takeIf { d -> rhythms.none { it.days == d } }
                                        (rhythms.map { Triple<Int?, String, String>(it.days, it.label, it.color) } +
                                            listOfNotNull(extra?.let { Triple<Int?, String, String>(it, rhythmText(it), UNTRACKED_COLOR) }) +
                                            Triple(null, "Not now", UNTRACKED_COLOR))
                                            .let { tileRows(it) }
                                            .forEach { row ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    row.forEach { (days, label, hex) ->
                                                        val on = interval == days
                                                        val color = parseHexColor(hex)
                                                        val colors = labelColors(color)
                                                        Tile(
                                                            on = on,
                                                            fill = if (on) colors.fill else FieldBg,
                                                            shadow = if (on) mixColors(colors.fill, Ink, 0.7f) else OffShadow,
                                                            onClick = { interval = days },
                                                            modifier = Modifier.weight(1f)
                                                        ) { TileLabel(label, if (on) colors.text else Ink) }
                                                    }
                                                }
                                            }
                                    }
                                }

                                if (spheres.isNotEmpty()) {
                                    Question("Part of a sphere?") {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            spheres.forEach { s ->
                                                val viaEvent = s.id in viaEvents
                                                PixelToggle(
                                                    label = s.name,
                                                    color = parseHexColor(s.color),
                                                    on = viaEvent || s.id in sphereIds,
                                                    viaEvent = viaEvent,
                                                    onToggle = { toggleSphere(s.id) }
                                                )
                                            }
                                        }
                                        if (viaEvents.isNotEmpty()) {
                                            Text(
                                                text = "The ones with a balloon come from an event.",
                                                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 13.sp, lineHeight = 18.sp, color = Muted),
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                    }
                                }

                                if (currentBatch == null) {
                                    val openBirthdayPicker = rememberDatePicker(
                                        initialDateMillis = birthdayToEpochMillis(birthday),
                                        onDateSelected = { pickedMillis ->
                                            birthday = epochMillisToBirthday(pickedMillis)
                                        }
                                    )
                                    val place = listOfNotNull(address, city.trim().ifEmpty { null }).joinToString(", ")
                                    val bday = birthday
                                    val custom = state.customization
                                    Question(if (existing == null) "Anything else?" else "Good to know") {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            RowGroup {
                                                if (place.isNotEmpty()) row("place") {
                                                    ExtraRow(IconName.PIN, place, QuarterlyBlue, onClick = { openView(PersonSubView.LOCATION) }) {
                                                        city = ""
                                                        address = null
                                                        country = null
                                                        lat = null
                                                        lng = null
                                                    }
                                                }
                                                if (bday != null && custom.has(BIRTHDAY_BLOCK)) row("birthday") {
                                                    ExtraRow(IconName.CAKE, formatBirthday(bday), Amber, onClick = openBirthdayPicker) { birthday = null }
                                                }
                                                if (noteOpen && custom.has(ABOUT_BLOCK)) row("note") {
                                                    FilledRow(IconName.HEART, MonthlyPurple, onClear = {
                                                        note = ""
                                                        noteOpen = false
                                                    }) {
                                                        InlineInput(
                                                            value = note,
                                                            onValueChange = { note = it },
                                                            placeholder = "What are they like? What do they love?",
                                                            modifier = Modifier.autoFocus(enabled = focusNote)
                                                        )
                                                    }
                                                }
                                                if (custom.has(GIFTS_LIST)) gifts.forEach { g ->
                                                    row(g.id) {
                                                        FilledRow(IconName.GIFT, WeeklyPink, onClear = { gifts = gifts.filter { it.id != g.id } }) {
                                                            InlineInput(
                                                                value = g.text,
                                                                onValueChange = { v -> gifts = gifts.map { if (it.id == g.id) it.copy(text = v) else it } },
                                                                placeholder = "What would make them smile?",
                                                                modifier = Modifier.autoFocus(enabled = focusValue == g.id)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (custom.has(DETAILS_BLOCK)) facts.forEach { f ->
                                                    row(f.id) {
                                                        FactRow(
                                                            fact = f,
                                                            suggestions = custom.detailsToAsk.filter { !it.date }.map { it.label }.filter { s -> facts.none { it.label.trim().equals(s, ignoreCase = true) } },
                                                            focusLabel = focusLabel == f.id,
                                                            focusValue = focusValue == f.id,
                                                            onChange = { next -> facts = facts.map { if (it.id == f.id) next else it } },
                                                            onSuggestion = { label ->
                                                                facts = facts.map { if (it.id == f.id) it.copy(label = label) else it }
                                                                focusLabel = null
                                                                focusValue = f.id
                                                            },
                                                            onClear = { facts = facts.filter { it.id != f.id } }
                                                        )
                                                    }
                                                }
                                            }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (place.isEmpty()) SmallAction(IconName.PIN, "City", tint = strongOnTint(QuarterlyBlue)) { openView(PersonSubView.LOCATION) }
                                                if (bday == null && custom.has(BIRTHDAY_BLOCK)) SmallAction(IconName.CAKE, "Birthday", tint = strongOnTint(Amber), onClick = openBirthdayPicker)
                                                if (!noteOpen && custom.has(ABOUT_BLOCK)) SmallAction(IconName.HEART, "About them", tint = strongOnTint(MonthlyPurple)) {
                                                    focusNote = true
                                                    noteOpen = true
                                                }
                                                state.customization.giftList?.let { list -> SmallAction(iconNamed(list.icon), list.addLabel, tint = strongOnTint(parseHexColor(list.color))) {
                                                    val gift = Gift(id = randomUuid(), text = "")
                                                    gifts = gifts + gift
                                                    focusValue = gift.id
                                                } }
                                                if (custom.has(DETAILS_BLOCK)) SmallAction(IconName.PLUS, "Detail") {
                                                    val fact = Fact(id = randomUuid(), label = "", value = "")
                                                    facts = facts + fact
                                                    focusLabel = fact.id
                                                }
                                            }
                                        }
                                    }
                                }

                                if (existing != null) {
                                    // The page they were on leaves by itself
                                    DeleteButton("Delete person", enabled = !saving, onClick = {
                                        SpheresStore.closeSheet()
                                        SpheresStore.deletePerson(existing.id)
                                    })
                                }
                            }
                            BottomFade(formScroll, Modifier.align(Alignment.BottomCenter))
                        }
                        errorText?.let {
                            Text(
                                text = it,
                                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = DangerText),
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                        PixelButton(
                            text = when {
                                existing != null -> if (saving) "Saving…" else "Save"
                                batchExceedsLimit -> withPrice("Get Unlimited", state.unlimitedPrice)
                                currentBatch != null -> "Add ${currentBatch.size} ${if (currentBatch.size == 1) "person" else "people"}"
                                else -> "Add person"
                            },
                            icon = if (batchExceedsLimit) IconName.SPARKLE else null,
                            size = ButtonSize.LG,
                            fullWidth = true,
                            enabled = !saving && (currentBatch != null || name.isNotBlank()),
                            onClick = submit
                        )
                    }
                }
            }
        }
    }

    /** How they look right now, in front of the hills. */
    @Composable
    private fun LookScene(accentHex: String, accentColor: Color, onClick: () -> Unit, actions: @Composable BoxScope.() -> Unit) {
        Scene(accentColor) {
            // Pixel people stand on the edge, photos hang in a frame
            val frame = if (hasPhoto) {
                Modifier.padding(bottom = 10.dp).pixelFill(PxClipShape, Color.White).padding(4.dp)
            } else Modifier
            Box(modifier = frame) {
                AvatarRender(
                    name = name.trim().ifEmpty { "New" },
                    colorHex = accentHex,
                    config = face,
                    photoUrl = photoUrl,
                    photoOverride = photoBitmap,
                    size = 148.dp,
                    modifier = Modifier.handCursor().clickable(onClick = onClick)
                )
            }
            actions()
        }
    }

    private val hasPhoto get() = photoBitmap != null || photoUrl != null

    @Composable
    private fun Look(accentHex: String, accentColor: Color) {
        val shownName = name.trim().ifEmpty { "New" }
        // What they look like without any changes
        val own = defaultAvatarConfig(existing?.name ?: shownName)
        val current = face ?: own
        val change = { next: AvatarConfig -> avatar = next.takeIf { it != own } }
        val pickPhoto = rememberPhotoPickerLauncher { cropping = it }
        val source = photoSource

        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f, fill = false)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(lookScroll)
                        .padding(top = 4.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LookScene(accentHex, accentColor, onClick = { if (source != null) cropping = source else pickPhoto() }) {
                            if (!hasPhoto) {
                                SceneButton(IconName.SPARKLE, "Shuffle", Modifier.align(Alignment.TopEnd)) {
                                    haptic()
                                    change(randomAvatarConfig())
                                }
                            } else if (source != null) {
                                SceneButton(IconName.EDIT, "Crop", Modifier.align(Alignment.TopEnd)) { cropping = source }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallAction(IconName.CAMERA, if (hasPhoto) "Other photo" else "Use a photo", Modifier.weight(1f), onClick = pickPhoto)
                            if (hasPhoto) {
                                SmallAction(IconName.USER, "Pixel face", Modifier.weight(1f)) {
                                    photoUrl = null
                                    photoBytes = null
                                    photoBitmap = null
                                    photoSource = null
                                }
                            }
                        }
                    }
                    if (!hasPhoto) FaceOptions(shownName, accentHex, current, change)
                }
                BottomFade(lookScroll, Modifier.align(Alignment.BottomCenter))
            }
            PixelButton(
                text = "Done",
                size = ButtonSize.LG,
                fullWidth = true,
                onClick = { subView = PersonSubView.FORM }
            )
        }

        cropping?.let { bytes ->
            PhotoCropDialog(
                sourceBytes = bytes,
                accentColor = accentColor,
                onConfirm = { cropped ->
                    photoSource = bytes
                    photoBytes = cropped
                    photoBitmap = decodeImageBitmap(cropped)
                    cropping = null
                },
                onCancel = { cropping = null }
            )
        }
    }
}

@Composable
private fun SubViewHeader(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PixelIconButton(
            icon = IconName.BACK,
            onClick = onBack
        )
        Text(
            text = title,
            style = TextStyle(
                fontFamily = PixelFontFamily(),
                fontSize = 20.sp,
                color = Ink
            )
        )
    }
}

@Composable
internal fun SceneButton(icon: IconName, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .padding(12.dp)
            .heightIn(min = 36.dp)
            .pixelClickable(PxClipShape, Color.White, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PixelIcon(name = icon, size = 16.dp, tint = Ink)
        TileLabel(label, Ink)
    }
}

private val OffShadow = Color(0xFFDADADA)

private class RowGroupScope {
    val rows = mutableListOf<Pair<String, @Composable () -> Unit>>()
    fun row(key: String, content: @Composable () -> Unit) {
        rows += key to content
    }
}

/** Things that belong together, in one box with thin lines between. */
@Composable
private fun RowGroup(build: RowGroupScope.() -> Unit) {
    val rows = RowGroupScope().apply(build).rows
    if (rows.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().pixelFill(PxClipShape, FieldBg)) {
        rows.forEachIndexed { i, (id, content) ->
            key(id) {
                Column {
                    if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(Ink.copy(alpha = 0.08f)))
                    content()
                }
            }
        }
    }
}

/** Something already filled in: tap to change it, or take it off again. */
@Composable
private fun ExtraRow(icon: IconName, text: String, color: Color, onClick: () -> Unit, onClear: () -> Unit) {
    FilledRow(icon, color, onClear, onClick) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Ink)
        )
    }
}

@Composable
private fun FilledRow(
    icon: IconName,
    color: Color,
    onClear: () -> Unit,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .followFocus()
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.pixelClickable(PxClipShape, FieldBg, onClick = onClick) else Modifier)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelIcon(name = icon, size = 20.dp, tint = mixColors(labelColors(color).fill, Ink, 0.85f))
        Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) { content() }
        PixelIconButton(icon = IconName.CLOSE, onClick = onClear, size = 40.dp, tint = Ink.copy(alpha = 0.45f))
    }
}

/** The phone contact behind this person. Stays in one place, linked or not. */
@Composable
private fun ContactRow(linkedName: String?, onPick: () -> Unit, onUnlink: () -> Unit) {
    if (linkedName != null) {
        ExtraRow(IconName.CHECK, "Linked to $linkedName", HalfYearlyGreen, onClick = onPick, onClear = onUnlink)
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pixelClickable(PxClipShape, FieldBg, onClick = onPick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelIcon(name = IconName.PHONE, size = 20.dp, tint = Ink)
        Text(
            text = "Link contact",
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink),
            modifier = Modifier.weight(1f)
        )
        PixelIcon(name = IconName.CHEVRON_RIGHT, size = 20.dp, tint = Ink.copy(alpha = 0.4f))
    }
}

/** A detail with its label on top. Suggests labels until there is one. */
@Composable
private fun FactRow(
    fact: Fact,
    suggestions: List<String>,
    focusLabel: Boolean,
    focusValue: Boolean,
    onChange: (Fact) -> Unit,
    onSuggestion: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledRow(IconName.USER, HalfYearlyGreen, onClear) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                InlineInput(
                    value = fact.label,
                    onValueChange = { onChange(fact.copy(label = it)) },
                    placeholder = "What is it about?",
                    modifier = Modifier.autoFocus(enabled = focusLabel),
                    small = true
                )
                InlineInput(
                    value = fact.value,
                    onValueChange = { onChange(fact.copy(value = it)) },
                    placeholder = "What should you remember?",
                    modifier = Modifier.autoFocus(enabled = focusValue)
                )
            }
        }
        if (fact.label.isBlank() && suggestions.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { Chip(label = it, onClick = { onSuggestion(it) }) }
            }
        }
    }
}

/** A field without a box of its own, for inside a filled row. */
@Composable
private fun InlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    small: Boolean = false
) {
    val style = TextStyle(
        fontFamily = SansFontFamily(),
        fontWeight = if (small) FontWeight.SemiBold else FontWeight.Medium,
        fontSize = if (small) 13.sp else 15.sp,
        lineHeight = if (small) 18.sp else 22.sp,
        color = if (small) Ink.copy(alpha = 0.65f) else Ink
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = small,
        textStyle = style,
        cursorBrush = SolidColor(Ink),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(text = placeholder, style = style.copy(color = Ink.copy(alpha = 0.4f)))
                field()
            }
        }
    )
}

private val LocalFormScroll = staticCompositionLocalOf<ScrollState?> { null }

/** Scrolls to this once something in it gets the focus, and again while the keyboard takes away room. */
@Composable
private fun Modifier.followFocus(): Modifier {
    val scroll = LocalFormScroll.current ?: return this
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (focused) snapshotFlow { scroll.viewportSize to scroll.maxValue }.collectLatest { requester.bringIntoView() }
    }
    return bringIntoViewRequester(requester).onFocusChanged { focused = it.hasFocus }
}

/** Keeps what's being typed clear of the edges, where it would fade out behind the button. */
@OptIn(ExperimentalFoundationApi::class)
private class MarginBringIntoViewSpec(private val margin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val above = offset - margin
        val below = offset + size + margin - containerSize
        return when {
            above >= 0f && below <= 0f -> 0f
            // Doesn't fit with the margin
            above < 0f && below > 0f -> 0f
            above < 0f -> above
            else -> below
        }
    }
}

/** Shows that the form goes on behind the button. */
@Composable
private fun BottomFade(scroll: ScrollState, modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(24.dp)
            .graphicsLayer { alpha = ((scroll.maxValue - scroll.value) / 24.dp.toPx()).coerceIn(0f, 1f) }
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White)))
    )
}
