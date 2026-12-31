package de.koenidv.spheres.domain

import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.strings
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Sphere(
    val id: String,
    val name: String,
    val color: String,
    val note: String = "",
    val createdAt: Long,
    val kind: String? = null,
    val date: Long? = null,
)

@Serializable
data class SocialEvent(
    val id: String,
    val name: String,
    val date: Long,
    val sphereIds: List<String> = emptyList(),
    val color: String,
    val note: String = "",
    val createdAt: Long,
    val createdBeforeLimit: Boolean? = null,
)

@Serializable
data class Birthday(
    val month: Int,
    val day: Int,
    val year: Int? = null,
)

@Serializable
data class Gift(
    val id: String,
    val text: String,
    val done: Boolean = false,
)

@Serializable
data class Fact(
    val id: String,
    val label: String,
    val value: String,
)

@Serializable
enum class Quality(val value: String, val symbol: String, private val text: Strings.() -> String, val weight: Double) {
    @SerialName("bad") BAD("bad", "-", { qualityBad }, 0.5),
    @SerialName("regular") REGULAR("regular", "+", { qualityRegular }, 1.0),
    @SerialName("good") GOOD("good", "++", { qualityGood }, 1.5),
    @SerialName("amazing") AMAZING("amazing", "+++", { qualityAmazing }, 2.0);

    val label: String get() = strings.text()

    companion object {
        fun fromValue(value: String?): Quality = when (value) {
            "bad" -> BAD
            "good" -> GOOD
            "amazing" -> AMAZING
            else -> REGULAR
        }
    }
}

@Serializable
enum class InteractionKind(val value: String) {
    @SerialName("checkin") CHECKIN("checkin"),
    @SerialName("meet") MEET("meet"),
    @SerialName("call") CALL("call"),
    @SerialName("message") MESSAGE("message"),
    @SerialName("other") OTHER("other");

    companion object {
        fun fromValue(value: String?): InteractionKind = when (value) {
            "meet" -> MEET
            "call" -> CALL
            "message" -> MESSAGE
            "other" -> OTHER
            else -> CHECKIN
        }
    }
}

@Serializable
enum class EntryKind(val value: String) {
    @SerialName("checkin") CHECKIN("checkin"),
    @SerialName("meet") MEET("meet"),
    @SerialName("call") CALL("call"),
    @SerialName("message") MESSAGE("message"),
    @SerialName("other") OTHER("other"),
    @SerialName("note") NOTE("note");

    val isNote: Boolean get() = this == NOTE

    companion object {
        fun fromValue(value: String?): EntryKind = when (value) {
            "meet" -> MEET
            "call" -> CALL
            "message" -> MESSAGE
            "other" -> OTHER
            "note" -> NOTE
            else -> CHECKIN
        }
    }
}

fun InteractionKind.toEntryKind(): EntryKind = when (this) {
    InteractionKind.CHECKIN -> EntryKind.CHECKIN
    InteractionKind.MEET -> EntryKind.MEET
    InteractionKind.CALL -> EntryKind.CALL
    InteractionKind.MESSAGE -> EntryKind.MESSAGE
    InteractionKind.OTHER -> EntryKind.OTHER
}

@Serializable
data class AvatarConfig(
    val skin: Int? = null,
    val hairStyle: String? = null,
    val hairColor: Int? = null,
    val glasses: String? = null,
)

/** The user themselves. */
@Serializable
data class Profile(
    val id: String = ID,
    /** Without one, their face is made from their name. */
    val avatar: AvatarConfig? = null,
) {
    companion object {
        const val ID = "profile"
    }
}

@Serializable
data class Person(
    val id: String,
    val name: String,
    val intervalDays: Int? = null,
    val sphereIds: List<String> = emptyList(),
    val city: String? = null,
    /** Optional street and number; [city] stays the coarse location. */
    val address: String? = null,
    val country: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val eventIds: List<String> = emptyList(),
    val followUpAt: Long? = null,
    val baseContactAt: Long? = null,
    val birthday: Birthday? = null,
    val gifts: List<Gift> = emptyList(),
    val note: String = "",
    val facts: List<Fact> = emptyList(),
    val snoozedUntil: Long? = null,
    val dismissedAt: Long? = null,
    val avatar: AvatarConfig? = null,
    val photoUrl: String? = null,
    val contactName: String? = null,
    val contactPhoneHashes: List<String> = emptyList(),
    val createdAt: Long,
)

@Serializable
data class Entry(
    val id: String,
    val personId: String,
    val kind: EntryKind,
    val text: String = "",
    val quality: Quality? = null,
    val at: Long,
    val createdAt: Long,
    /** Who logged it, see [origin]. A plain string, so a value from a newer version doesn't break loading. */
    val source: String? = null,
    /** One of [Customization.interactionTypes]. The [kind] is [EntryKind.OTHER] then, which is what older apps show. */
    val typeId: String? = null,
)

/** Something on one of the user's own lists about someone. Not part of [Person], as apps up to 1.4 would erase it there. */
@Serializable
data class ListItem(
    val id: String,
    val personId: String,
    val listId: String,
    val text: String,
    val done: Boolean = false,
    val dueAt: Long? = null,
    val createdAt: Long,
)

/** A day that comes around every year, other than the birthday. */
@Serializable
data class ImportantDate(
    val id: String,
    val personId: String,
    val label: String,
    val month: Int,
    val day: Int,
    val year: Int? = null,
    /** The [Block] this is in. Without one, it goes with the details. */
    val blockId: String? = null,
    val createdAt: Long,
)

/** The [Entry.source] of an entry the user edited. It counts as theirs from then on, whoever logged it. */
const val EDITED_BY_USER = "user"

/** Who logged an entry, if it wasn't the user. */
enum class EntryOrigin(val source: String) {
    /** The call detection on the phone. */
    CALL_DETECTION("call_detection"),

    /** An AI assistant, through the MCP server (functions/mcp/server.js). */
    ASSISTANT("assistant"),
}

private val DETECTED_CALL_TEXT = Regex("\\d+ min call")

val Entry.origin: EntryOrigin?
    get() = EntryOrigin.entries.firstOrNull { it.source == source }
        // Detected calls from before the source was saved are still recognisable by their text
        ?: EntryOrigin.CALL_DETECTION.takeIf { source == null && kind == EntryKind.CALL && DETECTED_CALL_TEXT.matches(text) }

@Serializable
data class AppUser(
    val uid: String,
    val name: String,
    val email: String? = null,
    val photoUrl: String? = null,
    val idToken: String? = null,
    val refreshToken: String? = null,
)

@Serializable
data class BillingEntitlement(
    val id: String = "unlimited",
    val unlocked: Boolean = false,
    val unlockedAt: Long? = null,
    val productId: String? = null,
    val platform: String? = null,
    val purchaseToken: String? = null,
    val revokedAt: Long? = null,
)

val Person.hasCoordinates: Boolean get() = lat != null && lng != null

/** One-line place for lists: "Street 1, Berlin" or just "Berlin". */
fun Person.locationLabel(): String? {
    val parts = listOfNotNull(address?.trim()?.ifEmpty { null }, city?.trim()?.ifEmpty { null })
    return parts.joinToString(", ").ifEmpty { null }
}
