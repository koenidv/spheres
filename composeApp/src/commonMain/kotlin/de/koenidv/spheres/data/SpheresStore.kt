package de.koenidv.spheres.data

import de.koenidv.spheres.domain.inCurrentLanguage
import de.koenidv.spheres.i18n.strings
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import de.koenidv.spheres.domain.Profile
import de.koenidv.spheres.domain.isDefaultBlock
import de.koenidv.spheres.domain.inUse
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.domain.asShown
import de.koenidv.spheres.domain.contentId
import de.koenidv.spheres.domain.Block
import de.koenidv.spheres.domain.INTERVALS
import de.koenidv.spheres.platform.isWebPlatform
import de.koenidv.spheres.domain.systemTimeZone
import de.koenidv.spheres.BuildFlags
import de.koenidv.spheres.domain.AppUser
import de.koenidv.spheres.domain.AvatarConfig
import de.koenidv.spheres.domain.BillingEntitlement
import de.koenidv.spheres.domain.Birthday
import de.koenidv.spheres.domain.DAY
import de.koenidv.spheres.domain.DEFAULT_UNLIMITED_PRICE
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.EntryKind
import de.koenidv.spheres.domain.EntryOrigin
import de.koenidv.spheres.domain.EventLimitStatus
import de.koenidv.spheres.domain.FREE_CONNECTIONS_LIMIT
import de.koenidv.spheres.domain.Fact
import de.koenidv.spheres.domain.Gift
import de.koenidv.spheres.domain.Customization
import de.koenidv.spheres.domain.ImportantDate
import de.koenidv.spheres.domain.ListItem
import de.koenidv.spheres.domain.InteractionKind
import de.koenidv.spheres.domain.MIN_PHONE_CALL_DURATION_SECONDS
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.Quality
import de.koenidv.spheres.domain.SPHERE_COLORS
import de.koenidv.spheres.domain.SocialEvent
import de.koenidv.spheres.domain.Sphere
import de.koenidv.spheres.domain.UNLIMITED_PRODUCT_ID
import de.koenidv.spheres.domain.UNLINKED_CALL_NOTIFY_DURATION_SECONDS
import de.koenidv.spheres.domain.at9
import de.koenidv.spheres.domain.canAddPerson
import de.koenidv.spheres.domain.canCreateSphere
import de.koenidv.spheres.domain.evaluateEventLimitStatus
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.formatDay
import de.koenidv.spheres.domain.hashPhoneNumbers
import de.koenidv.spheres.domain.matchPersonForCall
import de.koenidv.spheres.domain.parseQuickAdd
import de.koenidv.spheres.domain.syncReminderSchedule
import de.koenidv.spheres.domain.useInteractionTypes
import de.koenidv.spheres.domain.useRhythms
import de.koenidv.spheres.domain.CustomRhythm
import de.koenidv.spheres.domain.toEntryKind
import de.koenidv.spheres.domain.wasEventCreatedBeforeLimit
import de.koenidv.spheres.platform.NotificationActionBridge
import de.koenidv.spheres.platform.NotificationActionType
import de.koenidv.spheres.platform.PlatformAnalytics
import de.koenidv.spheres.platform.PlatformBilling
import de.koenidv.spheres.platform.PlatformLocation
import de.koenidv.spheres.platform.PlatformNotifications
import de.koenidv.spheres.platform.PlatformPhoneIntegration
import de.koenidv.spheres.platform.PlatformStorage
import de.koenidv.spheres.platform.PurchaseOutcome
import de.koenidv.spheres.platform.RestoreOutcome
import de.koenidv.spheres.platform.UnlinkedCallPrompt
import de.koenidv.spheres.platform.UserLocation
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.platform.randomUuid
import de.koenidv.spheres.platform.signInWithAppleNative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface PaywallReason {
    data object ConnectionsLimit : PaywallReason
    data object SpheresLimit : PaywallReason
    data class EventGraceEnded(val eventName: String? = null) : PaywallReason
    data object Assistant : PaywallReason
    data object Customize : PaywallReason
    data object Settings : PaywallReason
}

sealed interface SheetState {
    data object Action : SheetState
    data class AddPerson(
        val intervalDays: Int? = 30,
        val sphereId: String? = null,
        val name: String? = null,
        val note: String? = null,
    ) : SheetState
    data class EditPerson(val personId: String) : SheetState
    /** The text about someone that stays on their page, unlike a dated note. */
    data class AboutEdit(val personId: String) : SheetState
    /** A new one without [giftId]. */
    data class GiftEdit(val personId: String, val giftId: String? = null) : SheetState
    /** Something on one of the user's lists. A new one without [itemId]. */
    data class ItemEdit(val personId: String, val listId: String, val itemId: String? = null) : SheetState
    /** What someone has in a text block. */
    data class TextEdit(val personId: String, val blockId: String) : SheetState
    /** A new one without [dateId], for a block or with a [label] that's clear already. */
    data class DateEdit(val personId: String, val dateId: String? = null, val blockId: String? = null, val label: String? = null) : SheetState
    /** A new one without [blockId]. */
    data class BlockEdit(val blockId: String? = null) : SheetState
    /** A new one without [days]. */
    data class RhythmEdit(val days: Int? = null) : SheetState
    /** A new one without [typeId]. */
    data class InteractionTypeEdit(val typeId: String? = null) : SheetState
    /** A new one without [factId]. */
    data class FactEdit(val personId: String, val factId: String? = null, val label: String? = null) : SheetState
    data class SphereEdit(val sphereId: String? = null) : SheetState
    data class EventEdit(val eventId: String) : SheetState
    data class LocationEdit(val personId: String) : SheetState
    data object MissingLocations : SheetState
    data class PickPerson(val then: LogMode, val selected: List<String> = emptyList()) : SheetState
    data class LinkContact(
        val contactId: String,
        val contactName: String,
        val callStartedAt: Long,
        val durationMinutes: Long,
    ) : SheetState
    data class Log(
        val personId: String,
        val mode: LogMode,
        val personIds: List<String> = listOf(personId),
    ) : SheetState
    data class EditEntry(val entryId: String) : SheetState
    data object Assistant : SheetState
    /** What the user themselves looks like. */
    data object MyFace : SheetState
    /** Offers reminders, see [ReminderPrompt]. */
    data object Reminders : SheetState
    data class Paywall(
        val reason: PaywallReason = PaywallReason.Settings,
        val returnTo: SheetState? = null,
    ) : SheetState
}

enum class LogMode { INTERACTION, NOTE }

/** What an edit does to the phone contact someone is linked to. */
sealed interface ContactChange {
    data object Keep : ContactChange
    data object Unlink : ContactChange
    data class Link(val id: String?, val name: String, val phoneNumbers: List<String>) : ContactChange
}

data class ToastData(val id: Long, val text: String, val undo: (() -> Unit)? = null)

data class PendingTransfer(
    val platform: String,
    val productId: String,
    val purchaseToken: String,
    val returnTo: SheetState? = null,
)

data class AppState(
    val authReady: Boolean = false,
    val user: AppUser? = null,
    val dataReady: Boolean = false,
    val spheres: List<Sphere> = emptyList(),
    val events: List<SocialEvent> = emptyList(),
    val people: List<Person> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val items: List<ListItem> = emptyList(),
    val dates: List<ImportantDate> = emptyList(),
    val customization: Customization = Customization(),
    val profile: Profile = Profile(),
    val paywallEnabled: Boolean = BuildFlags.PAYWALL_ENABLED,
    val isUnlimited: Boolean = !BuildFlags.PAYWALL_ENABLED,
    val unlimitedPrice: String = DEFAULT_UNLIMITED_PRICE,
    val isPurchasing: Boolean = false,
    val pendingTransfer: PendingTransfer? = null,
    val phoneIntegrationEnabled: Boolean = false,
    val unlinkedCallPrompts: List<UnlinkedCallPrompt> = emptyList(),
    val showUserLocation: Boolean = false,
    val userLocation: UserLocation? = null,
    val isLocatingUser: Boolean = false,
    /** Null until loaded. */
    val assistantAccess: AssistantAccess? = null,
    /** The access token, if it was created on this device and is still the current one. */
    val assistantToken: String? = null,
    val assistantBusy: Boolean = false,
    val sheet: SheetState? = null,
    val toast: ToastData? = null,
)

/** How long something can be undone. */
private const val UNDO_MILLIS = 8000L

object SpheresStore {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val backend = FirestoreBackend()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private var toastJob: Job? = null
    private var toastCounter = 0L
    private var locationJob: Job? = null

    init {
        val phonePref = PlatformStorage.getString("phone_integration_enabled") == "true"
        val phoneActive = phonePref && PlatformPhoneIntegration.isSupported() && PlatformPhoneIntegration.isGranted()
        val locPref = PlatformStorage.getString("show_user_location") == "true"
        val locActive = locPref && PlatformLocation.isSupported() && PlatformLocation.isGranted()
        val savedPromptsRaw = PlatformStorage.getString("phone_integration_pending_prompts")
        val savedPrompts = if (!savedPromptsRaw.isNullOrBlank()) {
            try {
                json.decodeFromString<List<UnlinkedCallPrompt>>(savedPromptsRaw)
            } catch (_: Exception) {
                emptyList()
            }
        } else emptyList()
        if (phoneActive || locActive || savedPrompts.isNotEmpty()) {
            _state.update {
                it.copy(
                    phoneIntegrationEnabled = phoneActive,
                    showUserLocation = locActive,
                    unlinkedCallPrompts = savedPrompts
                )
            }
        }
        loadCachedAuthAndData()
        scope.launch {
            state.map { s -> Triple(s.customization.rhythms, s.customization.hiddenRhythms, s.people.mapNotNull { it.intervalDays }.toSet()) }
                .distinctUntilChanged().collect { (own, hidden, inUse) -> useRhythms(own, hidden, inUse) }
        }
        scope.launch { state.map { it.customization.interactionTypes }.distinctUntilChanged().collect(::useInteractionTypes) }
        backend.onLimitReached = { collection ->
            showToast(
                if (collection == "people" || collection == "spheres") strings.notSavedFull
                else strings.notSavedUnlimited
            )
        }
        if (BuildFlags.PAYWALL_ENABLED) {
            PlatformBilling.initialize { verified, platform, purchaseToken ->
                if (verified) {
                    val u = state.value.user
                    if (u != null && state.value.isUnlimited) {
                        grantUnlimited(platform = platform, purchaseToken = purchaseToken)
                    }
                } else {
                    revokeUnlimitedIfOwnedByPlatform(platform)
                }
            }
            scope.launch {
                val info = PlatformBilling.queryProduct(UNLIMITED_PRODUCT_ID)
                _state.update { it.copy(unlimitedPrice = info.formattedPrice) }
            }
        }
        NotificationActionBridge.registerHandler { personId, action ->
            scope.launch {
                when (action) {
                    NotificationActionType.CHECKIN -> quickCheckIn(personId)
                    NotificationActionType.SNOOZE -> snooze(personId, 3)
                }
            }
        }
    }

    private fun loadCachedAuthAndData() {
        val userStr = PlatformStorage.getString("auth_user")
        if (!userStr.isNullOrBlank()) {
            try {
                val user = json.decodeFromString<AppUser>(userStr)
                if (user.uid != "default_user" && !user.idToken.isNullOrBlank()) {
                    _state.update { it.copy(user = user, authReady = true) }
                    PlatformAnalytics.identify(user.uid)
                    loadCachedDataForUser(user.uid)
                    scope.launch { syncRemote(user.uid) }
                    return
                } else {
                    PlatformStorage.putString("auth_user", null)
                }
            } catch (_: Exception) {
                PlatformStorage.putString("auth_user", null)
            }
        }
        _state.update { it.copy(authReady = true) }
    }

    private fun loadCachedDataForUser(uid: String) {
        val sStr = PlatformStorage.getString("cache_${uid}_spheres")
        val eStr = PlatformStorage.getString("cache_${uid}_events")
        val pStr = PlatformStorage.getString("cache_${uid}_people")
        val entStr = PlatformStorage.getString("cache_${uid}_entries")
        val cachedUnlimited = PlatformStorage.getString("cache_${uid}_unlimited") == "true"
        if (cachedUnlimited || !BuildFlags.PAYWALL_ENABLED) {
            _state.update { it.copy(isUnlimited = true) }
        } else {
            _state.update { it.copy(isUnlimited = false) }
        }

        val spheres = if (!sStr.isNullOrBlank()) try { json.decodeFromString<List<Sphere>>(sStr) } catch (_: Exception) { emptyList() } else emptyList()
        val events = if (!eStr.isNullOrBlank()) try { json.decodeFromString<List<SocialEvent>>(eStr) } catch (_: Exception) { emptyList() } else emptyList()
        val people = if (!pStr.isNullOrBlank()) try { json.decodeFromString<List<Person>>(pStr) } catch (_: Exception) { emptyList() } else emptyList()
        val entries = if (!entStr.isNullOrBlank()) try { json.decodeFromString<List<Entry>>(entStr) } catch (_: Exception) { emptyList() } else emptyList()

        val extras = cachedExtras(uid)

        val hasData = extras != Extras() || spheres.isNotEmpty() || events.isNotEmpty() || people.isNotEmpty() || entries.isNotEmpty()
        if (hasData) {
            val sortedSpheres = sortSpheres(spheres)
            val sortedEvents = sortEvents(events)
            val normPeople = normalizePeople(people)
            _state.update {
                it.copy(
                    spheres = sortedSpheres,
                    events = sortedEvents,
                    people = normPeople,
                    entries = entries,
                    items = extras.items,
                    dates = extras.dates,
                    customization = extras.customization,
                    profile = extras.profile,
                    dataReady = true
                )
            }
            planReminders()
        }
    }

    /** What came with customizing the app. */
    private data class Extras(
        val items: List<ListItem> = emptyList(),
        val dates: List<ImportantDate> = emptyList(),
        val customization: Customization = Customization(),
        val profile: Profile = Profile(),
    )

    private inline fun <reified T> cached(uid: String, name: String, fallback: T): T {
        val saved = PlatformStorage.getString("cache_${uid}_$name")
        if (saved.isNullOrBlank()) return fallback
        return try {
            json.decodeFromString<T>(saved)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun cachedExtras(uid: String) = Extras(
        items = cached(uid, "items", emptyList()),
        dates = cached(uid, "dates", emptyList<ImportantDate>()).map { it.inCurrentLanguage() },
        customization = cached(uid, "customize", Customization()).inCurrentLanguage(),
        profile = cached(uid, "profile", Profile()),
    )

    private fun persistExtras(uid: String, extras: Extras) {
        PlatformStorage.putString("cache_${uid}_items", json.encodeToString(extras.items))
        PlatformStorage.putString("cache_${uid}_dates", json.encodeToString(extras.dates))
        PlatformStorage.putString("cache_${uid}_customize", json.encodeToString(extras.customization))
        PlatformStorage.putString("cache_${uid}_profile", json.encodeToString(extras.profile))
    }

    /** What couldn't be loaded stays as it is here. */
    private suspend fun fetchExtras(uid: String, token: String?): Extras = coroutineScope {
        val items = async { backend.fetchItems(uid, token) }
        val dates = async { backend.fetchDates(uid, token) }
        val customization = async { backend.fetchCustomization(uid, token) }
        val profile = async { backend.fetchProfile(uid, token) }
        Extras(
            items = items.await() ?: state.value.items,
            dates = dates.await()?.map { it.inCurrentLanguage() } ?: state.value.dates,
            customization = customization.await()?.inCurrentLanguage() ?: state.value.customization,
            profile = profile.await() ?: state.value.profile,
        )
    }

    /** The language can change while the app is running. What it named itself goes along. */
    fun languageChanged() {
        _state.update { s ->
            s.copy(
                people = normalizePeople(s.people),
                dates = s.dates.map { it.inCurrentLanguage() },
                customization = s.customization.inCurrentLanguage()
            )
        }
        if (state.value.dataReady) planReminders()
    }

    private fun planReminders() = state.value.let { syncReminderSchedule(it.customization.asShown(it.people), it.entries, it.customization.inUse(it.dates), it.items) }

    private fun persistLocalData(
        uid: String,
        spheres: List<Sphere>,
        events: List<SocialEvent>,
        people: List<Person>,
        entries: List<Entry>
    ) {
        PlatformStorage.putString("cache_${uid}_spheres", json.encodeToString(spheres))
        PlatformStorage.putString("cache_${uid}_events", json.encodeToString(events))
        PlatformStorage.putString("cache_${uid}_people", json.encodeToString(people))
        PlatformStorage.putString("cache_${uid}_entries", json.encodeToString(entries))
    }

    private suspend fun syncRemote(uid: String, pendingUser: AppUser? = null) {
        var activeUser = pendingUser ?: state.value.user ?: return
        var token = activeUser.idToken
        if (!activeUser.refreshToken.isNullOrBlank()) {
            val refreshed = backend.refreshAuthToken(activeUser.refreshToken)
            if (refreshed != null) {
                token = refreshed.first
                activeUser = activeUser.copy(idToken = refreshed.first, refreshToken = refreshed.second)
                PlatformStorage.putString("auth_user", json.encodeToString(activeUser))
                if (pendingUser == null) {
                    _state.update { it.copy(user = activeUser) }
                }
            }
        }
        val (remoteSpheres, remoteEvents, remotePeople, remoteEntries, remoteEntitlement, extras) = coroutineScope {
            val extrasDeferred = async { fetchExtras(uid, token) }
            val spheresDeferred = async { backend.fetchSpheres(uid, token) }
            val eventsDeferred = async { backend.fetchEvents(uid, token) }
            val peopleDeferred = async { backend.fetchPeople(uid, token) }
            val entriesDeferred = async { backend.fetchEntries(uid, token) }
            val entitlementDeferred = if (BuildFlags.PAYWALL_ENABLED) {
                async { backend.fetchEntitlement(uid, token) }
            } else null
            RemoteSyncSnapshot(
                spheres = spheresDeferred.await() ?: state.value.spheres,
                events = eventsDeferred.await() ?: state.value.events,
                people = peopleDeferred.await() ?: state.value.people,
                entries = entriesDeferred.await() ?: state.value.entries,
                entitlement = entitlementDeferred?.await(),
                extras = extrasDeferred.await(),
            )
        }
        if (BuildFlags.PAYWALL_ENABLED) {
            if (remoteEntitlement?.unlocked == true) {
                PlatformStorage.putString("cache_${uid}_unlimited", "true")
                remoteEntitlement.platform?.let { p ->
                    PlatformStorage.putString("cache_${uid}_billing_platform", p)
                }
                remoteEntitlement.purchaseToken?.let { t ->
                    PlatformStorage.putString("cache_${uid}_billing_token", t)
                }
                _state.update { it.copy(isUnlimited = true) }
            } else if (remoteEntitlement != null && !remoteEntitlement.unlocked && remoteEntitlement.revokedAt != null) {
                revokeUnlimitedLocal(uid)
            } else if (remoteEntitlement != null && state.value.isUnlimited) {
                confirmUnlimited(uid, token)
            }
        }

        val hasRemote = extras != Extras() || remoteSpheres.isNotEmpty() || remoteEvents.isNotEmpty() || remotePeople.isNotEmpty() || remoteEntries.isNotEmpty()
        if (hasRemote || !state.value.dataReady) {
            val sortedSpheres = sortSpheres(remoteSpheres)
            val sortedEvents = sortEvents(remoteEvents)
            val normPeople = normalizePeople(remotePeople)
            persistLocalData(uid, sortedSpheres, sortedEvents, normPeople, remoteEntries)
            persistExtras(uid, extras)
            _state.update {
                it.copy(
                    user = if (pendingUser != null) activeUser else it.user,
                    authReady = true,
                    spheres = sortedSpheres,
                    events = sortedEvents,
                    people = normPeople,
                    entries = remoteEntries,
                    items = extras.items,
                    dates = extras.dates,
                    customization = extras.customization,
                    profile = extras.profile,
                    dataReady = true
                )
            }
            migrate()
            planReminders()
        } else if (pendingUser != null) {
            _state.update { it.copy(user = activeUser, authReady = true) }
        }
        syncPhoneCalls()
        deleteDiscardedPhotos(discardedPhotos(uid))
    }

    private var refreshJob: Job? = null

    /** Picks up changes made elsewhere, such as by a connected assistant, when the app comes back to the foreground. */
    fun refreshFromRemote() {
        if (refreshJob?.isActive == true) return
        refreshJob = scope.launch {
            val before = state.value
            val uid = before.user?.uid ?: return@launch
            if (!before.dataReady) return@launch
            val token = refreshSessionToken()
            // Changes that never reached the server would be reverted by loading its state
            if (backend.hasFailedWrites) return@launch
            coroutineScope {
                val extrasDeferred = async { fetchExtras(uid, token) }
                val spheresDeferred = async { backend.fetchSpheres(uid, token) }
                val eventsDeferred = async { backend.fetchEvents(uid, token) }
                val peopleDeferred = async { backend.fetchPeople(uid, token) }
                val entriesDeferred = async { backend.fetchEntries(uid, token) }
                val spheres = sortSpheres(spheresDeferred.await() ?: return@coroutineScope)
                val events = sortEvents(eventsDeferred.await() ?: return@coroutineScope)
                val people = normalizePeople(peopleDeferred.await() ?: return@coroutineScope)
                val entries = entriesDeferred.await() ?: return@coroutineScope
                val extras = extrasDeferred.await()
                var applied = false
                _state.update {
                    // Skip when something was edited here meanwhile; the next refresh catches up
                    applied = it.user?.uid == uid && !backend.hasFailedWrites &&
                        it.spheres === before.spheres && it.events === before.events &&
                        it.people === before.people && it.entries === before.entries &&
                        it.items === before.items && it.dates === before.dates && it.customization === before.customization && it.profile === before.profile
                    if (applied) it.copy(
                        spheres = spheres, events = events, people = people, entries = entries,
                        items = extras.items, dates = extras.dates, customization = extras.customization, profile = extras.profile
                    ) else it
                }
                if (applied) {
                    persistLocalData(uid, spheres, events, people, entries)
                    persistExtras(uid, extras)
                    planReminders()
                }
            }
        }
    }

    /** The server only keeps a hash, so the token itself is remembered here, next to the login. */
    @Serializable
    private data class SavedAssistantToken(val token: String, val createdAt: Long? = null)

    private fun assistantTokenKey(uid: String) = "assistant_token_$uid"

    private fun savedAssistantToken(uid: String): SavedAssistantToken? =
        PlatformStorage.getString(assistantTokenKey(uid))?.takeIf { it.isNotBlank() }?.let {
            try {
                json.decodeFromString<SavedAssistantToken>(it)
            } catch (_: Exception) {
                null
            }
        }

    private fun launchAssistantChange(block: suspend (uid: String, idToken: String) -> Unit) {
        val uid = state.value.user?.uid ?: return
        if (state.value.assistantBusy) return
        _state.update { it.copy(assistantBusy = true) }
        // Not tied to the sheet: closing it early must not lose a token that was just created
        scope.launch {
            try {
                refreshSessionToken()?.let { block(uid, it) }
            } finally {
                _state.update { it.copy(assistantBusy = false) }
            }
        }
    }

    private fun showAssistantAccess(uid: String, access: AssistantAccess, token: String?) {
        _state.update {
            if (it.user?.uid == uid) it.copy(assistantAccess = access, assistantToken = token) else it
        }
    }

    fun refreshAssistantAccess() = launchAssistantChange { uid, idToken ->
        val access = backend.fetchAssistantAccess(idToken) ?: return@launchAssistantChange
        // Another device may have replaced the token since
        val saved = savedAssistantToken(uid)
            ?.takeIf { access.connected && (it.createdAt == null || it.createdAt == access.createdAt) }
        if (saved == null) PlatformStorage.putString(assistantTokenKey(uid), null)
        showAssistantAccess(uid, access, saved?.token)
    }

    fun createAssistantToken() = launchAssistantChange { uid, idToken ->
        val token = backend.createAssistantToken(idToken, systemTimeZone().id)
        if (token == null) {
            showToast(strings.didntWork)
            return@launchAssistantChange
        }
        val access = backend.fetchAssistantAccess(idToken) ?: AssistantAccess(connected = true)
        PlatformStorage.putString(
            assistantTokenKey(uid),
            json.encodeToString(SavedAssistantToken(token, access.createdAt))
        )
        showAssistantAccess(uid, access, token)
    }

    fun revokeAssistantToken() = launchAssistantChange { uid, idToken ->
        if (backend.revokeAssistantToken(idToken)) {
            PlatformStorage.putString(assistantTokenKey(uid), null)
            showAssistantAccess(uid, AssistantAccess(), null)
            showToast(strings.assistantDisconnected)
        } else {
            showToast(strings.couldntDisconnect)
        }
    }

    private data class RemoteSyncSnapshot(
        val spheres: List<Sphere>,
        val events: List<SocialEvent>,
        val people: List<Person>,
        val entries: List<Entry>,
        val entitlement: BillingEntitlement?,
        val extras: Extras,
    )

    private fun migrate() {
        migrateEvents()
        migrateCity()
    }

    private fun migrateCity() {
        val people = state.value.people
        for (p in people) {
            val fact = p.facts.firstOrNull { it.label.trim().equals("city", ignoreCase = true) } ?: continue
            val updated = p.copy(
                city = if (p.city.isNullOrBlank()) fact.value.trim() else p.city,
                facts = p.facts.filter { it != fact }
            )
            updatePerson(p.id) { updated }
        }
    }

    private fun migrateEvents() {
        val uid = state.value.user?.uid ?: return
        val spheres = state.value.spheres
        val legacy = spheres.filter { it.kind == "event" }
        if (legacy.isEmpty()) return
        val legacyIds = legacy.map { it.id }.toSet()
        val existingEventIds = state.value.events.map { it.id }.toSet()
        for (s in legacy) {
            if (!existingEventIds.contains(s.id)) {
                val event = SocialEvent(
                    id = s.id,
                    name = s.name,
                    date = s.date ?: s.createdAt,
                    sphereIds = emptyList(),
                    color = s.color,
                    note = s.note,
                    createdAt = s.createdAt,
                )
                _state.update { st -> st.copy(events = sortEvents(st.events + event)) }
                scope.launch { backend.saveEvent(uid, event, state.value.user?.idToken) }
            }
        }
        for (p in state.value.people) {
            val hit = p.sphereIds.filter { legacyIds.contains(it) }
            if (hit.isNotEmpty()) {
                val updated = p.copy(
                    sphereIds = p.sphereIds.filter { !legacyIds.contains(it) },
                    eventIds = (p.eventIds + hit).distinct()
                )
                updatePerson(p.id) { updated }
            }
        }
        for (s in legacy) {
            removeSphere(s.id)
        }
    }

    private fun sortSpheres(list: List<Sphere>): List<Sphere> =
        list.sortedByDescending { it.createdAt }

    private fun sortEvents(list: List<SocialEvent>): List<SocialEvent> =
        list.sortedWith(compareByDescending<SocialEvent> { it.date }.thenByDescending { it.createdAt })

    private fun normalizePeople(list: List<Person>): List<Person> = list.map { it.inCurrentLanguage() }

    suspend fun signIn(idToken: String? = null) {
        val user = if (!idToken.isNullOrBlank()) {
            backend.signInWithGoogleIdToken(idToken)
                ?: throw Exception("Google authentication failed")
        } else {
            backend.signInWithGoogle()
        }
        completeSignIn(user)
    }

    suspend fun signInWithApple() {
        completeSignIn(backend.signInWithApple())
    }

    private suspend fun completeSignIn(user: AppUser) {
        PlatformStorage.putString("auth_user", json.encodeToString(user))
        PlatformAnalytics.identify(user.uid)
        PlatformAnalytics.capture("user_signed_in")
        loadCachedDataForUser(user.uid)
        syncRemote(user.uid, pendingUser = user)
    }

    suspend fun deleteAccount() {
        val uid = state.value.user?.uid ?: return
        val token = refreshSessionToken() ?: throw Exception(strings.signInAgain)
        if (backend.signInProvider(token) == "apple.com") {
            // Apple requires revoking its tokens, which needs a fresh authorization code
            val apple = signInWithAppleNative()
            apple.authorizationCode?.let { backend.revokeAppleToken(token, it) }
        }
        backend.deleteAccount(token)
        listOf("spheres", "events", "people", "entries", "items", "dates", "customize", "unlimited", "billing_platform", "billing_token", "discarded_photos").forEach {
            PlatformStorage.putString("cache_${uid}_$it", null)
        }
        signOut()
    }

    fun signOut() {
        state.value.user?.let { PlatformStorage.putString(assistantTokenKey(it.uid), null) }
        PlatformStorage.putString("auth_user", null)
        _state.update {
            it.copy(
                user = null,
                dataReady = false,
                spheres = emptyList(),
                events = emptyList(),
                people = emptyList(),
                entries = emptyList(),
                items = emptyList(),
                dates = emptyList(),
                customization = Customization(),
                profile = Profile(),
                isUnlimited = !BuildFlags.PAYWALL_ENABLED,
                isPurchasing = false,
                pendingTransfer = null,
                assistantAccess = null,
                assistantToken = null,
                sheet = null,
            )
        }
        PlatformNotifications.syncSchedule(emptyList(), 0)
        PlatformAnalytics.capture("user_signed_out")
        PlatformAnalytics.reset()
    }

    /** The sheets that led to the open one, to go back to. */
    private var sheetTrail: List<SheetState> = emptyList()

    val canGoBackInSheet: Boolean get() = sheetTrail.isNotEmpty()

    /** [backTo] is what going back shows, if that isn't the open sheet as it was opened. */
    fun openSheet(sheet: SheetState?, backTo: SheetState? = state.value.sheet) {
        if (!BuildFlags.PAYWALL_ENABLED && sheet is SheetState.Paywall) return
        val current = state.value
        val gated = when (sheet) {
            is SheetState.AddPerson -> {
                if (!canAddPerson(current.people.size, current.isUnlimited)) {
                    SheetState.Paywall(reason = PaywallReason.ConnectionsLimit, returnTo = sheet)
                } else {
                    sheet
                }
            }
            is SheetState.SphereEdit -> {
                if (sheet.sphereId == null && !canCreateSphere(current.spheres.size, current.isUnlimited)) {
                    SheetState.Paywall(reason = PaywallReason.SpheresLimit, returnTo = sheet)
                } else {
                    sheet
                }
            }
            is SheetState.Assistant -> {
                // An existing connection stays reachable, so it can still be turned off
                if (!current.isUnlimited && current.assistantAccess?.connected != true) {
                    SheetState.Paywall(reason = PaywallReason.Assistant, returnTo = sheet)
                } else {
                    sheet
                }
            }
            else -> if (sheet != null && needsUnlimited(sheet) && !current.isUnlimited) {
                SheetState.Paywall(reason = PaywallReason.Customize, returnTo = sheet)
            } else {
                sheet
            }
        }
        sheetTrail = when {
            current.sheet == null || gated == null -> emptyList()
            // Only what is picked from is worth going back to
            backTo is SheetState.Action || backTo is SheetState.PickPerson -> sheetTrail + backTo
            else -> sheetTrail
        }
        _state.update { it.copy(sheet = gated) }
    }

    /** Adding to lists and dates, and everything on the screen for customizing. What's already there can still be changed. */
    private fun needsUnlimited(sheet: SheetState): Boolean = when (sheet) {
        is SheetState.ItemEdit -> sheet.itemId == null
        is SheetState.DateEdit -> sheet.dateId == null
        is SheetState.TextEdit -> state.value.items.none { it.id == contentId(sheet.blockId, sheet.personId) }
        is SheetState.BlockEdit, is SheetState.RhythmEdit, is SheetState.InteractionTypeEdit -> true
        else -> false
    }

    /** One step back, or closed if this was the first sheet. */
    fun backSheet() {
        val previous = sheetTrail.lastOrNull() ?: return closeSheet()
        sheetTrail = sheetTrail.dropLast(1)
        _state.update { it.copy(sheet = previous, pendingTransfer = null) }
    }

    fun closeSheet() {
        sheetTrail = emptyList()
        _state.update { it.copy(sheet = null, pendingTransfer = null) }
    }

    /** Unlimited is on here, but the server doesn't know about it. It has the last word. */
    private suspend fun confirmUnlimited(uid: String, idToken: String?) {
        val platform = PlatformStorage.getString("cache_${uid}_billing_platform")
        val purchaseToken = PlatformStorage.getString("cache_${uid}_billing_token")
        when {
            // Nothing is sold here, so there's nothing to show for it
            isWebPlatform -> revokeUnlimitedLocal(uid)
            platform == "debug_fallback" || platform.isNullOrBlank() || purchaseToken.isNullOrBlank() || idToken.isNullOrBlank() -> {}
            backend.claimPurchase(idToken, platform, UNLIMITED_PRODUCT_ID, purchaseToken) is BillingClaimResult.OwnedByOther ->
                revokeUnlimitedLocal(uid)
        }
    }

    private fun grantUnlimited(
        platform: String? = null,
        purchaseToken: String? = null,
    ) {
        val u = state.value.user
        val effectivePlatform = platform ?: u?.let { PlatformStorage.getString("cache_${it.uid}_billing_platform") }
        val effectiveToken = purchaseToken ?: u?.let { PlatformStorage.getString("cache_${it.uid}_billing_token") }
        u?.let {
            PlatformStorage.putString("cache_${it.uid}_unlimited", "true")
            effectivePlatform?.let { p -> PlatformStorage.putString("cache_${it.uid}_billing_platform", p) }
            effectiveToken?.let { t -> PlatformStorage.putString("cache_${it.uid}_billing_token", t) }
        }
        _state.update { it.copy(isUnlimited = true, pendingTransfer = null) }
    }

    private fun revokeUnlimitedLocal(uid: String? = state.value.user?.uid) {
        uid?.let {
            PlatformStorage.putString("cache_${it}_unlimited", "false")
            PlatformStorage.putString("cache_${it}_billing_platform", null)
            PlatformStorage.putString("cache_${it}_billing_token", null)
        }
        if (BuildFlags.PAYWALL_ENABLED) {
            _state.update { it.copy(isUnlimited = false) }
        }
    }

    private fun revokeUnlimitedIfOwnedByPlatform(storePlatform: String?) {
        if (!BuildFlags.PAYWALL_ENABLED || storePlatform.isNullOrBlank()) return
        val uid = state.value.user?.uid ?: return
        val storedPlatform = PlatformStorage.getString("cache_${uid}_billing_platform")
        // Preserve debug fallback entitlements and purchases owned by the other OS.
        if (storedPlatform == "debug_fallback") return
        if (storedPlatform != null && storedPlatform != storePlatform) return
        val wasUnlimited = state.value.isUnlimited || PlatformStorage.getString("cache_${uid}_unlimited") == "true"
        if (!wasUnlimited) return

        revokeUnlimitedLocal(uid)
        scope.launch {
            val u = state.value.user ?: return@launch
            backend.saveEntitlement(
                u.uid,
                BillingEntitlement(
                    unlocked = false,
                    productId = UNLIMITED_PRODUCT_ID,
                    platform = storePlatform,
                    revokedAt = currentTimeMillis(),
                ),
                u.idToken
            )
        }
    }

    private suspend fun claimOrPromptTransfer(
        platform: String?,
        productId: String,
        purchaseToken: String?,
        successMessage: String,
    ) {
        val returnTo = (state.value.sheet as? SheetState.Paywall)?.returnTo
        val u = state.value.user
        val idToken = u?.idToken

        if (platform == "debug_fallback" || platform.isNullOrBlank() || purchaseToken.isNullOrBlank() || idToken.isNullOrBlank()) {
            grantUnlimited(platform = platform, purchaseToken = purchaseToken)
            _state.update { it.copy(isPurchasing = false, sheet = returnTo, pendingTransfer = null) }
            showToast(successMessage)
            return
        }

        when (val claim = backend.claimPurchase(idToken, platform, productId, purchaseToken, allowTransfer = false)) {
            BillingClaimResult.Claimed, BillingClaimResult.Transferred -> {
                grantUnlimited(platform = platform, purchaseToken = purchaseToken)
                _state.update { it.copy(isPurchasing = false, sheet = returnTo, pendingTransfer = null) }
                showToast(successMessage)
            }
            BillingClaimResult.OwnedByOther -> {
                val currentSheet = state.value.sheet as? SheetState.Paywall ?: SheetState.Paywall(reason = PaywallReason.Settings)
                _state.update {
                    it.copy(
                        isPurchasing = false,
                        sheet = currentSheet,
                        pendingTransfer = PendingTransfer(
                            platform = platform,
                            productId = productId,
                            purchaseToken = purchaseToken,
                            returnTo = returnTo,
                        )
                    )
                }
            }
            is BillingClaimResult.Error -> {
                _state.update { it.copy(isPurchasing = false) }
                showToast(claim.message)
            }
        }
    }

    fun confirmTransferPurchase() {
        val pending = state.value.pendingTransfer ?: return
        val idToken = state.value.user?.idToken ?: return
        if (state.value.isPurchasing) return
        _state.update { it.copy(isPurchasing = true) }
        scope.launch {
            try {
                when (
                    val claim = backend.claimPurchase(
                        idToken = idToken,
                        platform = pending.platform,
                        productId = pending.productId,
                        purchaseToken = pending.purchaseToken,
                        allowTransfer = true,
                    )
                ) {
                    BillingClaimResult.Claimed, BillingClaimResult.Transferred -> {
                        grantUnlimited(
                            platform = pending.platform,
                            purchaseToken = pending.purchaseToken
                        )
                        _state.update { it.copy(isPurchasing = false, sheet = pending.returnTo, pendingTransfer = null) }
                        showToast(strings.unlimitedMoved)
                    }
                    BillingClaimResult.OwnedByOther -> {
                        _state.update { it.copy(isPurchasing = false) }
                        showToast(strings.couldntMoveNow)
                    }
                    is BillingClaimResult.Error -> {
                        _state.update { it.copy(isPurchasing = false) }
                        showToast(claim.message)
                    }
                }
            } catch (e: Throwable) {
                _state.update { it.copy(isPurchasing = false) }
                showToast(strings.couldntMove)
            }
        }
    }

    fun dismissTransferPrompt() {
        _state.update { it.copy(pendingTransfer = null) }
    }

    fun purchaseUnlimited() {
        if (state.value.isPurchasing) return
        if (state.value.isUnlimited) {
            val returnTo = (state.value.sheet as? SheetState.Paywall)?.returnTo
            _state.update { it.copy(sheet = returnTo) }
            showToast(strings.alreadyUnlimited)
            return
        }
        _state.update { it.copy(isPurchasing = true, pendingTransfer = null) }
        scope.launch {
            try {
                when (val outcome = PlatformBilling.purchaseUnlimited(UNLIMITED_PRODUCT_ID)) {
                    is PurchaseOutcome.Success -> {
                        claimOrPromptTransfer(
                            platform = outcome.platform,
                            productId = outcome.productId,
                            purchaseToken = outcome.purchaseToken,
                            successMessage = strings.thankYou,
                        )
                    }
                    is PurchaseOutcome.Cancelled -> {
                        _state.update { it.copy(isPurchasing = false) }
                    }
                    is PurchaseOutcome.Error -> {
                        _state.update { it.copy(isPurchasing = false) }
                        showToast(outcome.message)
                    }
                }
            } catch (e: Throwable) {
                _state.update { it.copy(isPurchasing = false) }
                showToast(strings.purchaseFailed)
            }
        }
    }

    fun restorePurchases() {
        if (state.value.isPurchasing) return
        _state.update { it.copy(isPurchasing = true, pendingTransfer = null) }
        scope.launch {
            try {
                when (val storeRestore = PlatformBilling.restorePurchases(UNLIMITED_PRODUCT_ID)) {
                    is RestoreOutcome.Found -> {
                        claimOrPromptTransfer(
                            platform = storeRestore.platform,
                            productId = UNLIMITED_PRODUCT_ID,
                            purchaseToken = storeRestore.purchaseToken,
                            successMessage = strings.welcomeBack,
                        )
                    }
                    RestoreOutcome.NotFound -> {
                        val u = state.value.user
                        val remote = if (u != null) backend.fetchEntitlement(u.uid, u.idToken) else null
                        if (remote?.unlocked == true) {
                            grantUnlimited(
                                    platform = remote.platform,
                                purchaseToken = remote.purchaseToken
                            )
                            val returnTo = (state.value.sheet as? SheetState.Paywall)?.returnTo
                            _state.update { it.copy(isPurchasing = false, sheet = returnTo) }
                            showToast(strings.welcomeBack)
                        } else {
                            _state.update { it.copy(isPurchasing = false) }
                            showToast(if (isWebPlatform) strings.accountHasNoUnlimited else strings.noPurchaseFound)
                        }
                    }
                }
            } catch (_: Throwable) {
                _state.update { it.copy(isPurchasing = false) }
                showToast(strings.couldntLookUp)
            }
        }
    }

    fun showToast(text: String, undo: (() -> Unit)? = null) {
        // What can be undone was just saved
        if (undo != null) haptic(Haptic.SUCCESS)
        toastJob?.cancel()
        val id = ++toastCounter
        _state.update { it.copy(toast = ToastData(id, text, undo)) }
        toastJob = scope.launch {
            delay(if (undo != null) UNDO_MILLIS else 4000L)
            _state.update { if (it.toast?.id == id) it.copy(toast = null) else it }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _state.update { it.copy(toast = null) }
    }

    fun addSphere(name: String, color: String, note: String = ""): String {
        val id = randomUuid()
        val sphere = Sphere(
            id = id,
            name = name.trim(),
            color = color,
            note = note,
            createdAt = currentTimeMillis(),
        )
        _state.update { s ->
            val updated = sortSpheres(s.spheres + sphere)
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_spheres", json.encodeToString(updated)) }
            s.copy(spheres = updated)
        }
        scope.launch {
            state.value.user?.let { backend.saveSphere(it.uid, sphere, it.idToken) }
        }
        return id
    }

    fun updateSphere(id: String, name: String? = null, color: String? = null, note: String? = null) {
        val sphere = state.value.spheres.firstOrNull { it.id == id } ?: return
        val updated = sphere.copy(
            name = name?.trim() ?: sphere.name,
            color = color ?: sphere.color,
            note = note ?: sphere.note,
        )
        _state.update { s ->
            val list = s.spheres.map { if (it.id == id) updated else it }
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_spheres", json.encodeToString(list)) }
            s.copy(spheres = list)
        }
        scope.launch {
            state.value.user?.let { backend.saveSphere(it.uid, updated, it.idToken) }
        }
    }

    /** Deletes a sphere, but nobody in it. */
    fun deleteSphere(id: String) {
        val sphere = state.value.spheres.firstOrNull { it.id == id } ?: return
        val memberIds = state.value.people.filter { id in it.sphereIds }.map { it.id }
        val eventIds = state.value.events.filter { id in it.sphereIds }.map { it.id }
        val removal = removeSphere(id)
        showToast(strings.deletedNamed(sphere.name)) {
            changeSpheres { list -> sortSpheres(list.filter { it.id != id } + sphere) }
            scope.launch {
                removal.join()
                state.value.user?.let { backend.saveSphere(it.uid, sphere, it.idToken, restoring = true) }
            }
            for (pid in memberIds) updatePerson(pid) { it.copy(sphereIds = (it.sphereIds + id).distinct()) }
            for (e in state.value.events.filter { it.id in eventIds }) {
                updateEvent(e.id, sphereIds = (e.sphereIds + id).distinct())
            }
        }
    }

    private fun removeSphere(id: String): Job {
        for (p in state.value.people.filter { it.sphereIds.contains(id) }) {
            updatePerson(p.id) { it.copy(sphereIds = it.sphereIds.filter { sId -> sId != id }) }
        }
        for (e in state.value.events.filter { it.sphereIds.contains(id) }) {
            updateEvent(e.id, sphereIds = e.sphereIds.filter { sId -> sId != id })
        }
        changeSpheres { list -> list.filter { it.id != id } }
        return scope.launch {
            state.value.user?.let { backend.deleteSphere(it.uid, id, it.idToken) }
        }
    }

    private fun changeSpheres(change: (List<Sphere>) -> List<Sphere>) = _state.update { s ->
        val updated = change(s.spheres)
        s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_spheres", json.encodeToString(updated)) }
        s.copy(spheres = updated)
    }

    fun addEvent(
        name: String? = null,
        date: Long? = null,
        sphereIds: List<String> = emptyList(),
        color: String? = null,
    ): String {
        val id = randomUuid()
        val t = currentTimeMillis()
        val eventDate = date ?: t
        val eventColor = color ?: SPHERE_COLORS[state.value.events.size % SPHERE_COLORS.size]
        val eventName = name?.trim()?.ifEmpty { null } ?: "Event · ${formatDay(eventDate)}"
        val event = SocialEvent(
            id = id,
            name = eventName,
            date = eventDate,
            sphereIds = sphereIds,
            color = eventColor,
            note = "",
            createdAt = t,
            createdBeforeLimit = state.value.people.size < FREE_CONNECTIONS_LIMIT,
        )
        _state.update { s ->
            val updated = sortEvents(s.events + event)
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_events", json.encodeToString(updated)) }
            s.copy(events = updated)
        }
        scope.launch {
            state.value.user?.let { backend.saveEvent(it.uid, event, it.idToken) }
        }
        return id
    }

    fun updateEvent(
        id: String,
        name: String? = null,
        date: Long? = null,
        sphereIds: List<String>? = null,
        color: String? = null,
        note: String? = null,
    ) {
        val event = state.value.events.firstOrNull { it.id == id } ?: return
        val updated = event.copy(
            name = name?.trim() ?: event.name,
            date = date ?: event.date,
            sphereIds = sphereIds ?: event.sphereIds,
            color = color ?: event.color,
            note = note ?: event.note,
        )
        _state.update { s ->
            val list = sortEvents(s.events.map { if (it.id == id) updated else it })
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_events", json.encodeToString(list)) }
            s.copy(events = list)
        }
        scope.launch {
            state.value.user?.let { backend.saveEvent(it.uid, updated, it.idToken) }
        }
    }

    /** People who are only here because of this event: not in touch with, and in no sphere or other event. */
    fun peopleOnlyAt(eventId: String): List<Person> =
        state.value.people.filter { it.eventIds == listOf(eventId) && it.intervalDays == null && it.sphereIds.isEmpty() }

    fun deleteEvent(id: String, withPeopleOnlyHere: Boolean = false) {
        val event = state.value.events.firstOrNull { it.id == id } ?: return
        val removedPeople = if (withPeopleOnlyHere) removePeople(peopleOnlyAt(id)) else null
        val guestIds = state.value.people.filter { id in it.eventIds }.map { it.id }
        for (pid in guestIds) updatePerson(pid) { it.copy(eventIds = it.eventIds - id) }
        changeEvents { list -> list.filter { it.id != id } }
        val removal = scope.launch {
            state.value.user?.let { backend.deleteEvent(it.uid, id, it.idToken) }
        }
        showToast(strings.deletedNamed(event.name)) {
            changeEvents { list -> sortEvents(list.filter { it.id != id } + event) }
            scope.launch {
                removal.join()
                state.value.user?.let { backend.saveEvent(it.uid, event, it.idToken, restoring = true) }
            }
            for (pid in guestIds) updatePerson(pid) { it.copy(eventIds = (it.eventIds + id).distinct()) }
            removedPeople?.let { putBack(it) }
        }
    }

    private fun changeEvents(change: (List<SocialEvent>) -> List<SocialEvent>) = _state.update { s ->
        val updated = change(s.events)
        s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_events", json.encodeToString(updated)) }
        s.copy(events = updated)
    }

    fun addPerson(
        name: String,
        intervalDays: Int? = null,
        sphereIds: List<String> = emptyList(),
        eventIds: List<String> = emptyList(),
        baseContactAt: Long? = null,
        birthday: Birthday? = null,
        note: String = "",
        city: String? = null,
        address: String? = null,
        country: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        avatar: AvatarConfig? = null,
        photoBytes: ByteArray? = null,
        contactId: String? = null,
        contactName: String? = null,
        phoneNumbers: List<String> = emptyList(),
        gifts: List<Gift> = emptyList(),
        facts: List<Fact> = emptyList(),
    ): String {
        val id = randomUuid()
        val uid = state.value.user?.uid
        val hashes = if (uid != null && phoneNumbers.isNotEmpty()) {
            hashPhoneNumbers(phoneNumbers, uid)
        } else emptyList()
        val person = Person(
            id = id,
            name = name.trim(),
            intervalDays = intervalDays,
            sphereIds = sphereIds,
            city = city?.trim()?.ifEmpty { null },
            address = address?.trim()?.ifEmpty { null },
            country = country?.trim()?.ifEmpty { null },
            lat = lat,
            lng = lng,
            avatar = avatar,
            eventIds = eventIds,
            followUpAt = null,
            baseContactAt = baseContactAt,
            birthday = birthday,
            gifts = gifts,
            note = note,
            facts = facts,
            snoozedUntil = null,
            dismissedAt = null,
            contactName = contactName?.trim()?.ifEmpty { null },
            contactPhoneHashes = hashes,
            createdAt = currentTimeMillis(),
        )
        if (!contactId.isNullOrBlank()) {
            setLocalContactId(id, contactId)
        }
        _state.update { s ->
            val updated = s.people + person
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_people", json.encodeToString(updated)) }
            s.copy(people = updated)
        }
        scope.launch {
            val user = state.value.user
            if (user != null) {
                var toSave = person
                if (photoBytes != null) {
                    val upload = uploadAvatarPhotoWithRetry(user, id, photoBytes)
                    val uploadedUrl = upload.getOrNull()
                    if (uploadedUrl != null) {
                        toSave = (state.value.people.firstOrNull { it.id == id } ?: person)
                            .copy(photoUrl = uploadedUrl)
                        _state.update { s ->
                            val list = s.people.map { if (it.id == id) toSave else it }
                            PlatformStorage.putString("cache_${user.uid}_people", json.encodeToString(list))
                            s.copy(people = list)
                        }
                    } else {
                        showToast(upload.exceptionOrNull()?.message ?: strings.couldntUpload)
                    }
                }
                backend.savePerson(user.uid, toSave, user.idToken)
            }
            planReminders()
        }
        ReminderPrompt.personAdded()
        return id
    }

    fun updatePerson(id: String, transform: (Person) -> Person) {
        val person = state.value.people.firstOrNull { it.id == id } ?: return
        val updated = transform(person)
        _state.update { s ->
            val list = s.people.map { if (it.id == id) updated else it }
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_people", json.encodeToString(list)) }
            s.copy(people = list)
        }
        scope.launch {
            state.value.user?.let { backend.savePerson(it.uid, updated, it.idToken) }
            planReminders()
        }
    }

    private val geocodeAttempted = mutableSetOf<String>()
    private var geocodeJob: Job? = null

    /** Resolves coordinates for people who only have a typed city, once per session each. */
    fun geocodeMissingCities() {
        if (geocodeJob?.isActive == true) return
        geocodeJob = scope.launch {
            val pending = state.value.people.filter {
                !it.city.isNullOrBlank() && it.lat == null && it.id !in geocodeAttempted
            }
            for (p in pending) {
                geocodeAttempted += p.id
                val query = listOfNotNull(p.address, p.city, p.country).joinToString(", ")
                val hit = Geocoder.search(query, limit = 1).firstOrNull()
                if (hit != null) {
                    updatePerson(p.id) { cur ->
                        if (cur.city == p.city && cur.lat == null) {
                            cur.copy(lat = hit.lat, lng = hit.lng, country = cur.country ?: hit.country)
                        } else cur
                    }
                }
                kotlinx.coroutines.delay(1100)
            }
        }
    }

    /** Deletes someone with everything about them. */
    fun deletePerson(id: String) {
        val person = state.value.people.firstOrNull { it.id == id } ?: return
        val removed = removePeople(listOf(person))
        showToast(strings.deletedNamed(person.name)) { putBack(removed) }
    }

    /** Deleted people and what went with them. [removal] is what still has to reach the server. */
    private class RemovedPeople(
        val people: List<Person>,
        val entries: List<Entry>,
        val items: List<ListItem>,
        val dates: List<ImportantDate>,
        val contactIds: Map<String, String>,
        val removal: Job
    )

    private fun removePeople(people: List<Person>): RemovedPeople {
        val ids = people.map { it.id }.toSet()
        val entries = state.value.entries.filter { it.personId in ids }
        val items = state.value.items.filter { it.personId in ids }
        val dates = state.value.dates.filter { it.personId in ids }
        val contactIds = getLocalContactLinks().filterKeys { it in ids }
        changePeopleAndEntries(
            people = { list -> list.filter { it.id !in ids } },
            entries = { list -> list.filter { it.personId !in ids } }
        )
        changeItems { list -> list - items.toSet() }
        changeDates { list -> list - dates.toSet() }
        contactIds.keys.forEach { setLocalContactId(it, null) }
        val removal = scope.launch {
            val user = state.value.user ?: return@launch
            coroutineScope {
                people.forEach { launch { backend.deletePerson(user.uid, it.id, user.idToken) } }
                entries.forEach { launch { backend.deleteEntry(user.uid, it.id, user.idToken) } }
                items.forEach { launch { backend.deleteItem(user.uid, it.id, user.idToken) } }
                dates.forEach { launch { backend.deleteDate(user.uid, it.id, user.idToken) } }
            }
            planReminders()
        }
        discardPhotosLater(people.mapNotNull { it.photoUrl })
        return RemovedPeople(people, entries, items, dates, contactIds, removal)
    }

    /** Brings deleted people back just as they were. */
    private fun putBack(removed: RemovedPeople) {
        keepPhotos(removed.people.mapNotNull { it.photoUrl })
        val personIds = removed.people.map { it.id }.toSet()
        val entryIds = removed.entries.map { it.id }.toSet()
        changePeopleAndEntries(
            people = { list -> list.filter { it.id !in personIds } + removed.people },
            entries = { list -> list.filter { it.id !in entryIds } + removed.entries }
        )
        changeItems { list -> list - removed.items.toSet() + removed.items }
        changeDates { list -> list - removed.dates.toSet() + removed.dates }
        removed.contactIds.forEach { (personId, contactId) -> setLocalContactId(personId, contactId) }
        scope.launch {
            removed.removal.join()
            val user = state.value.user ?: return@launch
            coroutineScope {
                // As they are by now, in case something was changed right after
                state.value.people.filter { it.id in personIds }
                    .forEach { launch { backend.savePerson(user.uid, it, user.idToken, restoring = true) } }
                state.value.entries.filter { it.id in entryIds }
                    .forEach { launch { backend.saveEntry(user.uid, it, user.idToken) } }
                removed.items.forEach { launch { backend.saveItem(user.uid, it, user.idToken) } }
                removed.dates.forEach { launch { backend.saveDate(user.uid, it, user.idToken) } }
            }
            planReminders()
        }
    }

    private fun changePeopleAndEntries(
        people: (List<Person>) -> List<Person> = { it },
        entries: (List<Entry>) -> List<Entry>
    ) = _state.update { s ->
        val newPeople = people(s.people)
        val newEntries = entries(s.entries)
        s.user?.let { u ->
            PlatformStorage.putString("cache_${u.uid}_people", json.encodeToString(newPeople))
            PlatformStorage.putString("cache_${u.uid}_entries", json.encodeToString(newEntries))
        }
        s.copy(people = newPeople, entries = newEntries)
    }

    private fun discardedPhotosKey(uid: String) = "cache_${uid}_discarded_photos"

    private fun discardedPhotos(uid: String): List<String> =
        PlatformStorage.getString(discardedPhotosKey(uid)).orEmpty().split("\n").filter { it.isNotBlank() }

    /**
     * A photo can't be brought back, so it's only deleted once that can't be undone anymore. It's written down
     * until then, as the app may be closed before.
     */
    private fun discardPhotosLater(urls: List<String>) {
        val uid = state.value.user?.uid ?: return
        if (urls.isEmpty()) return
        PlatformStorage.putString(discardedPhotosKey(uid), (discardedPhotos(uid) + urls).distinct().joinToString("\n"))
        scope.launch {
            delay(UNDO_MILLIS + 2000L)
            deleteDiscardedPhotos(urls)
        }
    }

    private fun keepPhotos(urls: List<String>) {
        val uid = state.value.user?.uid ?: return
        PlatformStorage.putString(discardedPhotosKey(uid), (discardedPhotos(uid) - urls.toSet()).joinToString("\n"))
    }

    /** Only those of [urls] that are still meant to go. */
    private suspend fun deleteDiscardedPhotos(urls: List<String>) {
        val user = state.value.user ?: return
        for (url in urls) {
            if (url !in discardedPhotos(user.uid)) continue
            keepPhotos(listOf(url))
            AvatarPhotoCache.remove(url)
            backend.deleteAvatarPhotoByUrl(url, user.idToken)
        }
    }

    /** Takes one thing off a person. */
    private fun removeFromPerson(personId: String, message: String, remove: (Person) -> Person, putBack: (Person) -> Person) {
        updatePerson(personId, remove)
        showToast(message) { updatePerson(personId, putBack) }
    }

    fun deleteGift(personId: String, gift: Gift) {
        val index = state.value.people.firstOrNull { it.id == personId }?.gifts?.indexOfFirst { it.id == gift.id } ?: return
        if (index < 0) return
        removeFromPerson(
            personId, strings.giftIdeaDeleted,
            remove = { p -> p.copy(gifts = p.gifts.filter { it.id != gift.id }) },
            putBack = { p -> p.copy(gifts = p.gifts.take(index) + gift + p.gifts.drop(index)) }
        )
    }

    fun deleteFact(personId: String, fact: Fact) {
        val index = state.value.people.firstOrNull { it.id == personId }?.facts?.indexOfFirst { it.id == fact.id } ?: return
        if (index < 0) return
        removeFromPerson(
            personId, strings.detailDeleted,
            remove = { p -> p.copy(facts = p.facts.filter { it.id != fact.id }) },
            putBack = { p -> p.copy(facts = p.facts.take(index) + fact + p.facts.drop(index)) }
        )
    }

    private fun changeItems(change: (List<ListItem>) -> List<ListItem>) = _state.update { s ->
        val updated = change(s.items)
        s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_items", json.encodeToString(updated)) }
        s.copy(items = updated)
    }

    private fun changeDates(change: (List<ImportantDate>) -> List<ImportantDate>) = _state.update { s ->
        val updated = change(s.dates)
        s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_dates", json.encodeToString(updated)) }
        s.copy(dates = updated)
    }

    /** Adds [item], or replaces the one with its id. */
    fun saveItem(item: ListItem) {
        changeItems { list -> if (list.any { it.id == item.id }) list.map { if (it.id == item.id) item else it } else list + item }
        scope.launch {
            state.value.user?.let { backend.saveItem(it.uid, item, it.idToken) }
            planReminders()
        }
    }

    fun deleteItem(item: ListItem) {
        val removal = removeItems(listOf(item))
        showToast(strings.deleted) { putBackItems(listOf(item), removal) }
    }

    private fun removeItems(items: List<ListItem>): Job {
        val ids = items.map { it.id }.toSet()
        changeItems { list -> list.filter { it.id !in ids } }
        return scope.launch {
            state.value.user?.let { user ->
                coroutineScope { items.forEach { launch { backend.deleteItem(user.uid, it.id, user.idToken) } } }
            }
            planReminders()
        }
    }

    private fun putBackItems(items: List<ListItem>, removal: Job) {
        val ids = items.map { it.id }.toSet()
        changeItems { list -> list.filter { it.id !in ids } + items }
        scope.launch {
            removal.join()
            state.value.user?.let { user ->
                coroutineScope { items.forEach { launch { backend.saveItem(user.uid, it, user.idToken) } } }
            }
            planReminders()
        }
    }

    /** Adds [date], or replaces the one with its id. */
    fun saveDate(date: ImportantDate) {
        changeDates { list -> if (list.any { it.id == date.id }) list.map { if (it.id == date.id) date else it } else list + date }
        scope.launch {
            state.value.user?.let { backend.saveDate(it.uid, date, it.idToken) }
            planReminders()
        }
    }

    fun deleteDate(date: ImportantDate) {
        val removal = removeDates(listOf(date))
        showToast(strings.deletedNamed(date.label)) { putBackDates(listOf(date), removal) }
    }

    private fun removeDates(dates: List<ImportantDate>): Job {
        val ids = dates.map { it.id }.toSet()
        changeDates { list -> list.filter { it.id !in ids } }
        return scope.launch {
            state.value.user?.let { user ->
                coroutineScope { dates.forEach { launch { backend.deleteDate(user.uid, it.id, user.idToken) } } }
            }
            planReminders()
        }
    }

    private fun putBackDates(dates: List<ImportantDate>, removal: Job) {
        val ids = dates.map { it.id }.toSet()
        changeDates { list -> list.filter { it.id !in ids } + dates }
        scope.launch {
            removal.join()
            state.value.user?.let { user ->
                coroutineScope { dates.forEach { launch { backend.saveDate(user.uid, it, user.idToken) } } }
            }
            planReminders()
        }
    }

    /** What the user looks like. Null goes back to the face made from their name. */
    fun saveMyFace(avatar: AvatarConfig?) {
        val profile = state.value.profile.copy(avatar = avatar)
        _state.update { it.copy(profile = profile) }
        val user = state.value.user ?: return
        PlatformStorage.putString("cache_${user.uid}_profile", json.encodeToString(profile))
        scope.launch { backend.saveProfile(user.uid, profile, user.idToken) }
    }

    private var customizeJob: Job? = null

    /** Changes how the app is set up, or offers Unlimited to those who can't. True if it was changed. */
    fun customize(change: (Customization) -> Customization): Boolean {
        if (!state.value.isUnlimited) {
            openSheet(SheetState.Paywall(PaywallReason.Customize))
            return false
        }
        _state.update { s ->
            val updated = change(s.customization)
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_customize", json.encodeToString(updated)) }
            s.copy(customization = updated)
        }
        val before = customizeJob
        customizeJob = scope.launch {
            // One after the other, so the last change is the one that stays
            before?.join()
            state.value.let { s -> s.user?.let { backend.saveCustomization(it.uid, s.customization, it.idToken) } }
            planReminders()
        }
        return true
    }

    /** Adds [next], or replaces [before] with it. Everyone who had [before] goes along. */
    fun saveRhythm(before: CustomRhythm?, next: CustomRhythm) {
        val saved = customize { c ->
            val moved = before?.days?.takeIf { d -> d != next.days && INTERVALS.any { it.days == d } }
            c.copy(
                rhythms = c.rhythms.filter { it.days != before?.days && it.days != next.days } + next,
                hiddenRhythms = (c.hiddenRhythms - next.days + listOfNotNull(moved)).distinct()
            )
        }
        if (!saved) return
        if (before != null && before.days != next.days) {
            state.value.people.filter { it.intervalDays == before.days }
                .forEach { p -> updatePerson(p.id) { it.copy(intervalDays = next.days) } }
        }
        showToast(if (before != null) strings.saved else strings.rhythmReady(next.label))
    }

    /** Whoever has this rhythm keeps it, without a ring of its own. */
    fun deleteRhythm(rhythm: CustomRhythm) {
        val before = state.value.customization
        val saved = customize { c ->
            c.copy(
                rhythms = c.rhythms.filter { it.days != rhythm.days },
                hiddenRhythms = if (INTERVALS.any { it.days == rhythm.days }) (c.hiddenRhythms + rhythm.days).distinct() else c.hiddenRhythms
            )
        }
        if (saved) showToast(strings.deletedNamed(rhythm.label)) {
            customize { c ->
                c.copy(
                    rhythms = c.rhythms.filter { it.days != rhythm.days } + before.rhythms.filter { it.days == rhythm.days },
                    hiddenRhythms = c.hiddenRhythms - rhythm.days
                )
            }
        }
    }

    /**
     * Takes a block off everyone's page. The default ones keep what's in them for when they come back, the others are
     * deleted with everything.
     */
    fun removeBlock(block: Block) {
        val index = state.value.customization.blocks.indexOfFirst { it.id == block.id }
        if (index < 0) return
        if (!customize { c -> c.copy(blocks = c.blocks.filter { it.id != block.id }) }) return
        val kept = isDefaultBlock(block.id)
        val items = if (kept) emptyList() else state.value.items.filter { it.listId == block.id }
        val dates = if (kept) emptyList() else state.value.dates.filter { it.blockId == block.id }
        val itemRemoval = removeItems(items)
        val dateRemoval = removeDates(dates)
        showToast(if (kept) strings.blockRemoved(block.name) else strings.deletedNamed(block.name)) {
            customize { c -> c.copy(blocks = c.blocks.filter { it.id != block.id }.let { it.take(index) + block + it.drop(index) }) }
            putBackItems(items, itemRemoval)
            putBackDates(dates, dateRemoval)
        }
    }

    fun deleteLocation(personId: String) {
        val before = state.value.people.firstOrNull { it.id == personId } ?: return
        removeFromPerson(
            personId, strings.locationDeleted,
            remove = { it.copy(city = null, address = null, country = null, lat = null, lng = null) },
            putBack = {
                it.copy(city = before.city, address = before.address, country = before.country, lat = before.lat, lng = before.lng)
            }
        )
    }

    private suspend fun refreshSessionToken(): String? {
        val currentUser = state.value.user ?: return null
        val refresh = currentUser.refreshToken?.takeIf { it.isNotBlank() } ?: return currentUser.idToken
        val refreshed = backend.refreshAuthToken(refresh) ?: return currentUser.idToken
        val updatedUser = currentUser.copy(idToken = refreshed.first, refreshToken = refreshed.second)
        PlatformStorage.putString("auth_user", json.encodeToString(updatedUser))
        _state.update { it.copy(user = updatedUser) }
        return refreshed.first
    }

    private val photoTokenLock = Mutex()

    suspend fun downloadPhotoBytes(url: String): ByteArray? {
        val token = state.value.user?.idToken
        val first = backend.downloadBytes(url, token)
        if (!first.refused) return first.bytes
        // Right after the start the saved token is often too old. Only the first photo has to get a new one.
        val fresh = photoTokenLock.withLock {
            state.value.user?.idToken?.takeIf { it != token } ?: refreshSessionToken()
        }
        return if (fresh.isNullOrBlank() || fresh == token) null else backend.downloadBytes(url, fresh).bytes
    }

    private suspend fun uploadAvatarPhotoWithRetry(
        user: AppUser,
        personId: String,
        photoBytes: ByteArray,
    ): Result<String> {
        val version = currentTimeMillis()
        var token = user.idToken
        var upload = backend.uploadAvatarPhoto(user.uid, personId, version, photoBytes, token)
        if (upload.downloadUrl == null && (upload.statusCode == 401 || upload.statusCode == 403)) {
            token = refreshSessionToken()
            if (!token.isNullOrBlank()) {
                upload = backend.uploadAvatarPhoto(user.uid, personId, version, photoBytes, token)
            }
        }
        val uploadedUrl = upload.downloadUrl
            ?: return Result.failure(Exception(strings.couldntUpload))
        AvatarPhotoCache.seed(uploadedUrl, photoBytes)
        return Result.success(uploadedUrl)
    }

    /**
     * Saves everything the edit sheet changed in one go, or nothing if a new photo can't be uploaded.
     * Keeps going when the sheet is closed in the meantime.
     */
    suspend fun editPerson(
        personId: String,
        contact: ContactChange = ContactChange.Keep,
        newPhotoBytes: ByteArray? = null,
        removePhoto: Boolean = false,
        edit: (Person) -> Person,
    ): Result<Unit> = scope.async {
        val person = state.value.people.firstOrNull { it.id == personId }
            ?: return@async Result.failure(Exception(strings.personNotFound))
        val previousPhotoUrl = person.photoUrl

        val finalPhotoUrl = if (newPhotoBytes != null) {
            val user = state.value.user ?: return@async Result.failure(Exception(strings.signInAgain))
            uploadAvatarPhotoWithRetry(user, personId, newPhotoBytes).getOrElse {
                return@async Result.failure(it)
            }
        } else if (removePhoto) {
            null
        } else {
            previousPhotoUrl
        }

        val contactHashes = when (contact) {
            is ContactChange.Link -> hashContactNumbers(contact.id, contact.phoneNumbers)
            else -> emptyList()
        }
        when (contact) {
            is ContactChange.Link -> {
                setLocalContactId(personId, contact.id)
                contact.id?.let { dismissUnlinkedCallPrompt(it) }
            }
            ContactChange.Unlink -> setLocalContactId(personId, null)
            ContactChange.Keep -> Unit
        }

        updatePerson(personId) {
            val edited = edit(it).copy(photoUrl = finalPhotoUrl)
            when (contact) {
                is ContactChange.Link -> edited.copy(
                    contactName = contact.name.trim().ifEmpty { null },
                    contactPhoneHashes = contactHashes,
                )
                ContactChange.Unlink -> edited.copy(contactName = null, contactPhoneHashes = emptyList())
                ContactChange.Keep -> edited
            }
        }

        if (!previousPhotoUrl.isNullOrBlank() && previousPhotoUrl != finalPhotoUrl) {
            AvatarPhotoCache.remove(previousPhotoUrl)
            scope.launch {
                val token = state.value.user?.idToken
                backend.deleteAvatarPhotoByUrl(previousPhotoUrl, token)
            }
        }
        Result.success(Unit)
    }.await()

    fun setMembership(personId: String, sphereId: String, member: Boolean) {
        val person = state.value.people.firstOrNull { it.id == personId } ?: return
        val rest = person.sphereIds.filter { it != sphereId }
        updatePerson(personId) { it.copy(sphereIds = if (member) rest + sphereId else rest) }
    }

    fun logEntry(
        personId: String,
        kind: EntryKind,
        text: String = "",
        at: Long? = null,
        quality: Quality? = null,
        source: String? = null,
        typeId: String? = null,
    ): String {
        val id = randomUuid()
        val t = currentTimeMillis()
        val entry = Entry(
            id = id,
            personId = personId,
            kind = kind,
            text = text,
            quality = if (kind.isNote) null else quality,
            at = at ?: t,
            createdAt = t,
            source = source,
            typeId = typeId,
        )
        _state.update { s ->
            val updated = s.entries + entry
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_entries", json.encodeToString(updated)) }
            s.copy(entries = updated)
        }
        scope.launch {
            state.value.user?.let { backend.saveEntry(it.uid, entry, it.idToken) }
            planReminders()
        }
        val person = state.value.people.firstOrNull { it.id == personId }
        if (!kind.isNote && person?.followUpAt != null && person.followUpAt <= t + DAY) {
            updatePerson(person.id) { it.copy(followUpAt = null) }
        }
        PlatformAnalytics.capture(
            event = "checkin_logged",
            properties = mapOf("kind" to kind.name.lowercase())
        )
        return id
    }

    fun updateEntry(id: String, transform: (Entry) -> Entry) {
        val entry = state.value.entries.firstOrNull { it.id == id } ?: return
        val updated = transform(entry)
        _state.update { s ->
            val list = s.entries.map { if (it.id == id) updated else it }
            s.user?.let { u -> PlatformStorage.putString("cache_${u.uid}_entries", json.encodeToString(list)) }
            s.copy(entries = list)
        }
        scope.launch {
            state.value.user?.let { backend.saveEntry(it.uid, updated, it.idToken) }
            planReminders()
        }
    }

    fun deleteEntry(id: String) {
        val entry = state.value.entries.firstOrNull { it.id == id } ?: return
        val removal = removeEntry(id)
        showToast(if (entry.kind.isNote) strings.noteDeleted else strings.interactionDeleted) {
            changePeopleAndEntries(entries = { list -> list.filter { it.id != id } + entry })
            scope.launch {
                removal.join()
                state.value.user?.let { backend.saveEntry(it.uid, entry, it.idToken) }
                planReminders()
            }
        }
    }

    private fun removeEntry(id: String): Job {
        changePeopleAndEntries(entries = { list -> list.filter { it.id != id } })
        return scope.launch {
            state.value.user?.let { backend.deleteEntry(it.uid, id, it.idToken) }
            planReminders()
        }
    }

    fun quickCheckIn(personId: String, kind: InteractionKind = InteractionKind.CHECKIN) {
        val person = state.value.people.firstOrNull { it.id == personId }
        val prevSnooze = person?.snoozedUntil
        val prevFollowUp = person?.followUpAt
        val entryId = logEntry(personId = personId, kind = kind.toEntryKind())
        if (prevSnooze != null) {
            updatePerson(personId) { it.copy(snoozedUntil = null) }
        }
        val first = firstName(person?.name ?: strings.someone)
        showToast(strings.checkedInWith(first)) {
            removeEntry(entryId)
            updatePerson(personId) { it.copy(snoozedUntil = prevSnooze, followUpAt = prevFollowUp) }
        }
    }

    /** Plans reminders again, needed once notifications were allowed. */
    fun syncReminders() = planReminders()

    fun snooze(personId: String, days: Int) {
        val person = state.value.people.firstOrNull { it.id == personId }
        val prev = person?.snoozedUntil
        val prevFollowUp = person?.followUpAt
        val now = currentTimeMillis()
        val until = now + days * DAY
        updatePerson(personId) {
            // A follow-up that already came up is what's being snoozed, so it moves along
            val followUp = it.followUpAt?.let { at -> if (at <= now) at9(until) else at }
            it.copy(snoozedUntil = until, followUpAt = followUp)
        }
        val first = firstName(person?.name ?: strings.someone)
        showToast(strings.canWait(first, days)) {
            updatePerson(personId) { it.copy(snoozedUntil = prev, followUpAt = prevFollowUp) }
        }
    }

    fun dismissSuggestion(personId: String) {
        val person = state.value.people.firstOrNull { it.id == personId }
        updatePerson(personId) { it.copy(dismissedAt = currentTimeMillis()) }
        val first = firstName(person?.name ?: strings.someone)
        showToast(strings.okayNot(first)) {
            updatePerson(personId) { it.copy(dismissedAt = null) }
        }
    }

    fun keepInTouch(personId: String, intervalDays: Int) {
        updatePerson(personId) { it.copy(intervalDays = intervalDays, dismissedAt = null) }
    }

    /** Null for no rhythm. */
    fun moveToRhythm(personId: String, intervalDays: Int?) {
        val before = state.value.people.firstOrNull { it.id == personId } ?: return
        if (before.intervalDays == intervalDays) return
        updatePerson(personId) { it.copy(intervalDays = intervalDays, dismissedAt = if (intervalDays != null) null else it.dismissedAt) }
        val first = firstName(before.name)
        showToast(if (intervalDays == null) strings.hasNoRhythm(first) else "$first: ${intervalInfo(intervalDays).label}") {
            updatePerson(personId) { it.copy(intervalDays = before.intervalDays, dismissedAt = before.dismissedAt) }
        }
    }

    fun setFollowUp(personId: String, days: Int?) {
        val person = state.value.people.firstOrNull { it.id == personId } ?: return
        val prev = person.followUpAt
        if (days == null) {
            updatePerson(personId) { it.copy(followUpAt = null) }
            return
        }
        val targetTime = at9(currentTimeMillis() + days * DAY)
        updatePerson(personId) { it.copy(followUpAt = targetTime) }
        showToast(strings.nudgeIn(days)) {
            updatePerson(personId) { it.copy(followUpAt = prev) }
        }
    }

    fun quickAddToEvent(eventId: String, raw: String): String? {
        val parsed = parseQuickAdd(raw)
        if (parsed.name.isEmpty()) return null
        val current = state.value
        val event = current.events.firstOrNull { it.id == eventId }
        if (event != null) {
            val limitStatus = evaluateEventLimitStatus(
                event = event,
                people = current.people,
                isUnlimited = current.isUnlimited,
                now = currentTimeMillis(),
            )
            if (limitStatus == EventLimitStatus.HARD_LIMIT) {
                val reason = if (wasEventCreatedBeforeLimit(event, current.people)) {
                    PaywallReason.EventGraceEnded(event.name)
                } else {
                    PaywallReason.ConnectionsLimit
                }
                openSheet(SheetState.Paywall(reason = reason))
                return null
            }
        } else if (!canAddPerson(current.people.size, current.isUnlimited)) {
            openSheet(SheetState.Paywall(reason = PaywallReason.ConnectionsLimit))
            return null
        }
        return addPerson(
            name = parsed.name,
            note = parsed.note,
            intervalDays = null,
            sphereIds = emptyList(),
            eventIds = listOf(eventId),
        )
    }

    fun exportData(): String {
        val s = state.value
        @Serializable
        data class ExportPayload(
            val exportedAt: String,
            val spheres: List<Sphere>,
            val events: List<SocialEvent>,
            val people: List<Person>,
            val entries: List<Entry>,
            val listItems: List<ListItem>,
            val dates: List<ImportantDate>,
            val customization: Customization,
            val profile: Profile,
        )
        val payload = ExportPayload(
            exportedAt = Instant.fromEpochMilliseconds(currentTimeMillis()).toString(),
            spheres = s.spheres,
            events = s.events,
            people = s.people,
            entries = s.entries,
            listItems = s.items,
            dates = s.dates,
            customization = s.customization,
            profile = s.profile,
        )
        return Json { prettyPrint = true }.encodeToString(payload)
    }

    fun setShowUserLocation(
        enabled: Boolean,
        silent: Boolean = false,
        refreshImmediately: Boolean = false
    ) {
        val active = enabled && PlatformLocation.isSupported() && PlatformLocation.isGranted()
        PlatformStorage.putString("show_user_location", if (active) "true" else "false")
        if (!active) {
            locationJob?.cancel()
            locationJob = null
            _state.update { it.copy(showUserLocation = false, userLocation = null, isLocatingUser = false) }
            if (!enabled && !silent) showToast(strings.offTheMap)
            return
        }
        _state.update { it.copy(showUserLocation = true) }
        if (!silent) showToast(strings.youOnTheMap)
        if (refreshImmediately) refreshUserLocation()
    }

    fun refreshUserLocation() {
        val current = state.value
        if (!current.showUserLocation) return
        if (!PlatformLocation.isSupported() || !PlatformLocation.isGranted()) {
            PlatformStorage.putString("show_user_location", "false")
            _state.update { it.copy(showUserLocation = false, userLocation = null, isLocatingUser = false) }
            return
        }
        locationJob?.cancel()
        locationJob = scope.launch {
            _state.update { it.copy(isLocatingUser = true) }
            val loc = try {
                PlatformLocation.getCurrentLocation()
            } catch (_: Throwable) {
                null
            }
            _state.update { s ->
                if (!s.showUserLocation) s.copy(userLocation = null, isLocatingUser = false)
                else s.copy(userLocation = loc ?: s.userLocation, isLocatingUser = false)
            }
        }
    }

    fun setPhoneIntegrationEnabled(enabled: Boolean) {
        val active = enabled && PlatformPhoneIntegration.isSupported() && PlatformPhoneIntegration.isGranted()
        PlatformStorage.putString("phone_integration_enabled", if (active) "true" else "false")
        _state.update { it.copy(phoneIntegrationEnabled = active) }
        PlatformAnalytics.capture(
            event = "phone_integration_toggled",
            properties = mapOf("enabled" to active)
        )
        if (active) {
            if (PlatformStorage.getString("phone_integration_last_sync_at") == null) {
                PlatformStorage.putString(
                    "phone_integration_last_sync_at",
                    (currentTimeMillis() - DAY).toString()
                )
            }
            showToast(strings.callsCount(added = syncPhoneCalls()))
        } else if (!enabled) {
            // Drop any call details detected on this device.
            PlatformStorage.putString("phone_integration_detected_calls", null)
            showToast(strings.callsNoLongerCount)
        }
    }

    fun syncPhoneCalls(): Int {
        val current = state.value
        if (!current.phoneIntegrationEnabled || !current.dataReady) return 0
        if (!PlatformPhoneIntegration.isSupported() || !PlatformPhoneIntegration.isGranted()) return 0

        val now = currentTimeMillis()
        val lastSyncAt = PlatformStorage.getString("phone_integration_last_sync_at")
            ?.toLongOrNull()
            ?: (now - DAY)

        val calls = PlatformPhoneIntegration.fetchCallsLongerThan(
            minDurationSeconds = MIN_PHONE_CALL_DURATION_SECONDS,
            sinceMillis = lastSyncAt,
        )
        if (calls.isEmpty()) return 0

        val processedRaw = PlatformStorage.getString("phone_integration_processed_ids").orEmpty()
        val processed = processedRaw.split(",").filter { it.isNotBlank() }.toMutableList()
        val processedSet = processed.toMutableSet()
        val ignoredContacts = PlatformStorage.getString("phone_integration_ignored_contacts")
            .orEmpty()
            .split(",")
            .filter { it.isNotBlank() }
            .toSet()

        val localContactIds = getLocalContactLinks()
        val salt = current.user?.uid
        var loggedCount = 0
        var maxStartedAt = lastSyncAt

        for (call in calls) {
            if (call.startedAt > maxStartedAt) {
                maxStartedAt = call.startedAt
            }
            if (!processedSet.add(call.id)) continue
            processed.add(call.id)

            val person = matchPersonForCall(
                call = call,
                people = current.people,
                localContactIds = localContactIds,
                salt = salt,
            )
            if (person != null) {
                if (!call.contactId.isNullOrBlank() && localContactIds[person.id] != call.contactId) {
                    setLocalContactId(person.id, call.contactId)
                }
                val durationMinutes = (call.durationSeconds / 60L).coerceAtLeast(1L)
                logEntry(
                    personId = person.id,
                    kind = EntryKind.CALL,
                    text = strings.callText(durationMinutes),
                    at = call.startedAt,
                    source = EntryOrigin.CALL_DETECTION.source,
                )
                if (person.snoozedUntil != null) {
                    updatePerson(person.id) { it.copy(snoozedUntil = null) }
                }
                loggedCount++
            } else if (
                call.durationSeconds >= UNLINKED_CALL_NOTIFY_DURATION_SECONDS &&
                !call.contactId.isNullOrBlank() &&
                call.contactId !in ignoredContacts
            ) {
                addUnlinkedCallPrompt(
                    UnlinkedCallPrompt(
                        contactId = call.contactId,
                        contactName = call.contactName ?: strings.contact,
                        durationMinutes = (call.durationSeconds / 60L).coerceAtLeast(30L),
                        callStartedAt = call.startedAt,
                    )
                )
            }
        }

        val trimmedProcessed = if (processed.size > 500) processed.takeLast(500) else processed
        PlatformStorage.putString("phone_integration_processed_ids", trimmedProcessed.joinToString(","))
        PlatformStorage.putString("phone_integration_last_sync_at", maxStartedAt.toString())
        return loggedCount
    }

    fun getLocalContactLinks(): Map<String, String> {
        val uid = state.value.user?.uid ?: return emptyMap()
        val raw = PlatformStorage.getString("local_contact_links_$uid") ?: return emptyMap()
        return try {
            json.decodeFromString<Map<String, String>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun getLocalContactId(personId: String): String? = getLocalContactLinks()[personId]

    private fun setLocalContactId(personId: String, contactId: String?) {
        val uid = state.value.user?.uid ?: return
        val map = getLocalContactLinks().toMutableMap()
        val clean = contactId?.trim()?.ifEmpty { null }
        if (clean != null) {
            map[personId] = clean
        } else {
            map.remove(personId)
        }
        PlatformStorage.putString("local_contact_links_$uid", json.encodeToString(map))
    }

    private fun addUnlinkedCallPrompt(prompt: UnlinkedCallPrompt) {
        _state.update { s ->
            val updated = s.unlinkedCallPrompts.filter { it.contactId != prompt.contactId } + prompt
            PlatformStorage.putString("phone_integration_pending_prompts", json.encodeToString(updated))
            s.copy(unlinkedCallPrompts = updated)
        }
    }

    fun dismissUnlinkedCallPrompt(contactId: String) {
        _state.update { s ->
            val updated = s.unlinkedCallPrompts.filter { it.contactId != contactId }
            PlatformStorage.putString("phone_integration_pending_prompts", json.encodeToString(updated))
            s.copy(unlinkedCallPrompts = updated)
        }
    }

    fun ignoreUnlinkedContact(contactId: String) {
        val existing = PlatformStorage.getString("phone_integration_ignored_contacts").orEmpty()
        val set = existing.split(",").filter { it.isNotBlank() }.toMutableSet()
        if (set.add(contactId)) {
            PlatformStorage.putString("phone_integration_ignored_contacts", set.joinToString(","))
        }
        dismissUnlinkedCallPrompt(contactId)
    }

    private fun hashContactNumbers(contactId: String?, phoneNumbers: List<String>): List<String> {
        val uid = state.value.user?.uid ?: return emptyList()
        val numbers = phoneNumbers.ifEmpty {
            contactId?.let { PlatformPhoneIntegration.getPhoneNumbersForContact(it) }.orEmpty()
        }
        return hashPhoneNumbers(numbers, uid)
    }

    fun linkContact(personId: String, contactId: String, contactName: String?) {
        val cleanId = contactId.trim().ifEmpty { return }
        setLocalContactId(personId, cleanId)
        dismissUnlinkedCallPrompt(cleanId)
        val hashes = hashContactNumbers(cleanId, emptyList())
        updatePerson(personId) { p ->
            p.copy(
                contactName = contactName?.trim()?.ifEmpty { null },
                contactPhoneHashes = (p.contactPhoneHashes + hashes).distinct(),
            )
        }
    }
}
