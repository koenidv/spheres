package de.koenidv.spheres.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable

/** A list of things to keep about everyone, such as promises. [icon] is the name of an icon in lower case. */
@Serializable
data class CustomList(
    val id: String,
    val name: String,
    val icon: String,
    val color: String,
)

/** The id of the gift ideas in [Customization.lists]. What's on that list is in [Person.gifts]. */
const val GIFTS_LIST = "gifts"

/** How often to be in touch. Replaces the one in [INTERVALS] with the same days, if there is one. */
@Serializable
data class CustomRhythm(
    val days: Int,
    val label: String,
    val color: String,
)

/** A way of being in touch. The built-in ones have the value of their [EntryKind] as their [id]. */
@Serializable
data class InteractionType(
    val id: String,
    val label: String,
    val icon: String,
    val color: String,
)

/** How someone made the app theirs. The defaults are what those who never did see. */
@Serializable
data class Customization(
    val id: String = ID,
    /** Gift ideas are on by default. They can be changed and deleted like any other list. */
    val lists: List<CustomList> = listOf(GIFT_IDEAS),
    val rhythms: List<CustomRhythm> = emptyList(),
    /** Days of the built-in rhythms that were deleted or moved. */
    val hiddenRhythms: List<Int> = emptyList(),
    /** The built-in ones are on by default. They can be changed and deleted like any other. */
    val interactionTypes: List<InteractionType> = INTERACTION_TYPES,
    /** Details to ask for on everyone's page. */
    val detailSuggestions: List<String> = emptyList(),
    /** Cards on a person's page by their key, from top to bottom. Those that aren't in here come after. */
    val cardOrder: List<String> = emptyList(),
    val hiddenCards: List<String> = emptyList(),
    /** Whether people without a rhythm are on the radar. */
    val showUntracked: Boolean = false,
) {
    companion object {
        const val ID = "customize"
    }
}

private val GIFT_IDEAS get() = CustomList(GIFTS_LIST, "Gift ideas", "gift", "#eb78b0")

val Customization.giftList: CustomList? get() = lists.firstOrNull { it.id == GIFTS_LIST }

/** What a single thing on this list is called on a button. */
val CustomList.addLabel: String get() = if (id == GIFTS_LIST && name == GIFT_IDEAS.name) "Gift idea" else name

/** The built-in rhythms and the user's own, from often to seldom. Compose notices when it changes. */
var allRhythms: List<IntervalSpec> by mutableStateOf(INTERVALS)
    private set

fun useRhythms(own: List<CustomRhythm>, hidden: List<Int> = emptyList()) {
    allRhythms = (own.map { IntervalSpec(it.days, it.label, it.color) } + INTERVALS.filter { it.days !in hidden })
        .ifEmpty { INTERVALS }
        .distinctBy { it.days }
        .sortedBy { it.days }
}

/** "Weekly" where there's a word for it, otherwise "Every 3 weeks" in the largest unit that fits. A month has 30 days here. */
fun rhythmText(days: Int): String {
    if (days == 1) return "Daily"
    INTERVALS.firstOrNull { it.days == days }?.let { return it.label }
    val (count, unit) = rhythmUnits(days)
    return "Every $count ${unit.one}s"
}

enum class RhythmUnit(val days: Int, val one: String) { DAY(1, "day"), WEEK(7, "week"), MONTH(30, "month"), YEAR(365, "year") }

fun rhythmUnits(days: Int): Pair<Int, RhythmUnit> {
    val unit = RhythmUnit.entries.last { days % it.days == 0 }
    return days / unit.days to unit
}

/** The ways of being in touch everyone starts with. */
val INTERACTION_TYPES: List<InteractionType> = listOf(
    InteractionType(EntryKind.MEET.value, "Met up", "coffee", "#eb78b0"),
    InteractionType(EntryKind.CALL.value, "Call", "phone", "#5b9cf0"),
    InteractionType(EntryKind.MESSAGE.value, "Chat", "message", "#3fbf9f"),
)

/** What anything is logged as if nothing else was picked. Always there, and always the same. */
val OTHER_TYPE = InteractionType(EntryKind.OTHER.value, "Other", "sparkle", "#9d7ce7")

fun isBuiltInType(id: String): Boolean = id == OTHER_TYPE.id || INTERACTION_TYPES.any { it.id == id }

/** The interaction types that are in use, [OTHER_TYPE] last. Compose notices when they change. */
var allInteractionTypes: List<InteractionType> by mutableStateOf(INTERACTION_TYPES + OTHER_TYPE)
    private set

fun useInteractionTypes(types: List<InteractionType>) {
    allInteractionTypes = types.filter { it.id != OTHER_TYPE.id } + OTHER_TYPE
}

/** What this was logged with. If that own type was deleted since, it counts as "Other". Null for notes, check-ins and deleted types. */
val Entry.type: InteractionType?
    get() = typeId?.takeIf { kind == EntryKind.OTHER }?.let { id -> allInteractionTypes.firstOrNull { it.id == id } }
        ?: allInteractionTypes.firstOrNull { it.id == kind.value }

fun ImportantDate.asBirthday() = Birthday(month, day, year)

/** A list that's ready to use. [example] is what could be on it. */
class ListTemplate(val list: CustomList, val example: String)

val LIST_TEMPLATES = listOf(
    ListTemplate(GIFT_IDEAS, "Coffee subscription"),
    ListTemplate(CustomList("promises", "Promises", "checklist", "#9d7ce7"), "Help with the move in May"),
    ListTemplate(CustomList("lent", "Lent out", "box", "#f0a83c"), "The good drill"),
    ListTemplate(CustomList("experiences", "Shared experiences", "camera", "#3fbf9f"), "That night train to Vienna"),
    ListTemplate(CustomList("travel", "Travel plans", "plane", "#5b9cf0"), "Lisbon in autumn"),
)

fun exampleFor(listId: String): String =
    LIST_TEMPLATES.firstOrNull { it.list.id == listId }?.example ?: "What should go on the list?"

/** In the order they were added, so nothing jumps around when it's ticked off. */
fun itemsOn(listId: String, personId: String, items: List<ListItem>): List<ListItem> =
    items.filter { it.listId == listId && it.personId == personId }.sortedBy { it.createdAt }
