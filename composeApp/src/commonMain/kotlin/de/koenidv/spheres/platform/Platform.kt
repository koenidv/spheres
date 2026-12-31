package de.koenidv.spheres.platform

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import de.koenidv.spheres.domain.Birthday
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
data class PickedContact(
    val name: String,
    val contactId: String? = null,
    val phoneNumbers: List<String> = emptyList(),
    val city: String? = null,
    val address: String? = null,
    val country: String? = null,
    val birthday: Birthday? = null,
)

@Serializable
data class PlatformReminderItem(
    val id: String,
    val title: String,
    val body: String,
    val at: Long,
    /** Who the check-in and snooze actions apply to; null for reminders without actions. */
    val personId: String? = null,
)

@Serializable
data class PhoneCallRecord(
    val id: String,
    val number: String? = null,
    val contactId: String? = null,
    val contactName: String? = null,
    val startedAt: Long,
    val durationSeconds: Long,
)

data class AppleSignInCredential(
    val idToken: String,
    val rawNonce: String,
    val fullName: String? = null,
    val authorizationCode: String? = null,
)

@Serializable
data class BillingProductInfo(
    val productId: String,
    val formattedPrice: String,
    val isStoreConnected: Boolean = false,
)

sealed interface PurchaseOutcome {
    data class Success(
        val productId: String,
        val platform: String? = null,
        val purchaseToken: String? = null,
    ) : PurchaseOutcome
    data object Cancelled : PurchaseOutcome
    data class Error(val message: String) : PurchaseOutcome
}

sealed interface RestoreOutcome {
    data class Found(val platform: String, val purchaseToken: String? = null) : RestoreOutcome
    data object NotFound : RestoreOutcome
}

expect object PlatformBilling {
    fun initialize(onEntitlementVerified: (verified: Boolean, platform: String?, purchaseToken: String?) -> Unit)
    suspend fun queryProduct(productId: String): BillingProductInfo
    suspend fun purchaseUnlimited(productId: String): PurchaseOutcome
    suspend fun restorePurchases(productId: String): RestoreOutcome
}

/** True in the browser, where plain single-key shortcuts replace the ⌘ combinations. */
expect val isWebPlatform: Boolean

/** How far a trackpad or mouse wheel scrolled, in pixels. */
expect fun PointerEvent.scrolledBy(density: Density): Offset

/** Feedback the system plays in its own way, and only if the user has touch feedback turned on. */
enum class Haptic {
    /** Another option was picked. */
    SELECT,

    /** A switch was flipped. */
    TOGGLE_ON,
    TOGGLE_OFF,

    /** A drag went far enough to do something when let go. */
    THRESHOLD,

    /** Something was saved. */
    SUCCESS,
}

expect fun haptic(kind: Haptic = Haptic.SELECT)
expect fun currentTimeMillis(): Long

/** The languages the user prefers for this app, the favourite first, such as "de-AT". */
expect fun systemLanguages(): List<String>
expect fun randomUuid(): String
expect fun sha256Hex(input: String): String

expect object PlatformStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

expect object PlatformPhotoCache {
    fun get(key: String): ByteArray?
    fun put(key: String, bytes: ByteArray)
    fun delete(key: String)
}

expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?

expect fun cropSquareAvatarJpeg(
    sourceBytes: ByteArray,
    leftFrac: Float,
    topFrac: Float,
    widthFrac: Float,
    heightFrac: Float,
): ByteArray?

@Serializable
data class UserLocation(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Float? = null,
    val updatedAt: Long = 0L,
)

expect object PlatformLocation {
    fun isSupported(): Boolean
    fun isGranted(): Boolean
    suspend fun requestPermission(): Boolean
    suspend fun getCurrentLocation(): UserLocation?
}

expect object PlatformNotifications {
    fun isSupported(): Boolean
    fun isGranted(): Boolean
    suspend fun requestPermission(): Boolean
    fun syncSchedule(items: List<PlatformReminderItem>, overdueCount: Int)
}

expect object PlatformPhoneIntegration {
    fun isSupported(): Boolean
    fun isGranted(): Boolean
    suspend fun requestPermission(): Boolean
    fun fetchCallsLongerThan(minDurationSeconds: Long, sinceMillis: Long): List<PhoneCallRecord>
    fun getPhoneNumbersForContact(contactId: String): List<String>
}

expect fun shareJsonFile(filename: String, jsonContent: String)
expect fun openExternalUrl(url: String)
expect suspend fun launchGoogleAuthFlow(authUrl: String, callbackScheme: String): String
/** An ID token, or an access token on the web, where Google only gives out those in a window of its own. */
expect suspend fun signInWithGoogleNative(serverClientId: String): String?
expect fun isAppleSignInSupported(): Boolean
expect suspend fun signInWithAppleNative(): AppleSignInCredential

/** Apple's official logo glyph for the Sign in with Apple button, null where unavailable. */

/** False where there's no address book to pick from. */
expect val hasContactPicker: Boolean

@Composable
expect fun rememberContactPickerLauncher(
    allowMultiple: Boolean = true,
    onPicked: (List<PickedContact>) -> Unit,
): () -> Unit

@Composable
expect fun rememberPhotoPickerLauncher(onPicked: (ByteArray) -> Unit): () -> Unit

@Composable
expect fun StatusBarEffect(colorHex: Long, dimmed: Boolean)

/** True where the OS owns the edge swipe and reports it through [PlatformPredictiveBackHandler]. */
expect val hasSystemBackGesture: Boolean

/** Whether back on another tab returns to the first one. iOS only swipes back out of screens that were opened. */
expect val backLeavesTabs: Boolean

/**
 * Handles system back. [onBack] must collect the flow of gesture progress (0..1): it completes when
 * back is committed (right away for a button press) and is cancelled when the gesture is aborted.
 */
/** Back normally closes an open keyboard first. This takes it before the keyboard does. */
@Composable
expect fun PlatformBackOverKeyboard(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun PlatformPredictiveBackHandler(
    enabled: Boolean = true,
    onBack: suspend (progress: Flow<Float>) -> Unit
)

enum class NotificationActionType { CHECKIN, SNOOZE }

object NotificationActionBridge {
    private var handler: ((personId: String, action: NotificationActionType) -> Unit)? = null
    private const val PENDING_KEY = "pending_notification_actions"

    fun registerHandler(onAction: (personId: String, action: NotificationActionType) -> Unit) {
        handler = onAction
        drainPending()
    }

    fun dispatch(personId: String, action: NotificationActionType) {
        val active = handler
        if (active != null) {
            active(personId, action)
        } else {
            val existing = PlatformStorage.getString(PENDING_KEY).orEmpty()
            val entry = "$personId:${action.name}"
            val updated = if (existing.isBlank()) entry else "$existing\n$entry"
            PlatformStorage.putString(PENDING_KEY, updated)
        }
    }

    fun drainPending() {
        val active = handler ?: return
        val raw = PlatformStorage.getString(PENDING_KEY) ?: return
        PlatformStorage.putString(PENDING_KEY, null)
        raw.lines().filter { it.isNotBlank() }.forEach { line ->
            val parts = line.split(":", limit = 2)
            if (parts.size == 2) {
                val action = NotificationActionType.entries.firstOrNull { it.name == parts[1] } ?: return@forEach
                active(parts[0], action)
            }
        }
    }
}

@Serializable
data class UnlinkedCallPrompt(
    val contactId: String,
    val contactName: String,
    val durationMinutes: Long,
    val callStartedAt: Long,
)

object PostHogConstants {
    const val API_KEY: String = "phc_vQHABLdS6yd3pMEtFDJi9sbSKdBr9B4aYqdLvUVNRjFu"
    const val HOST: String = "https://eu.i.posthog.com"
}

object PlatformAnalytics {
    fun capture(event: String, properties: Map<String, Any> = emptyMap()) {
        com.posthog.kmp.PostHog.capture(
            event = event,
            properties = properties.ifEmpty { null }
        )
    }

    fun screen(screenTitle: String, properties: Map<String, Any> = emptyMap()) {
        com.posthog.kmp.PostHog.screen(
            screenName = screenTitle,
            properties = properties.ifEmpty { null }
        )
    }

    fun identify(distinctId: String, userProperties: Map<String, Any> = emptyMap()) {
        com.posthog.kmp.PostHog.identify(
            distinctId = distinctId,
            userProperties = userProperties.ifEmpty { null }
        )
    }

    fun reset() {
        com.posthog.kmp.PostHog.reset()
    }
}

/** Hides the keyboard, even if the field it belonged to is already gone. */
@Composable
expect fun rememberKeyboardHider(): () -> Unit
