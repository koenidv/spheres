package de.koenidv.spheres.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable

enum class BlockType(val value: String, val label: String) {
    /** Things to tick off, see [ListItem]. */
    LIST("list", "List"),
    /** One day a year, see [ImportantDate]. */
    DATE("date", "Date"),
    /** One text per person, saved as a [ListItem] with the id [contentId]. */
    TEXT("text", "Text"),
    /** Labels and values. There's only one of these. */
    DETAILS("details", "Details")
}

/** A card on everyone's page. [icon] is the name of an icon in lower case. */
@Serializable
data class Block(
    val id: String,
    /** The value of a [BlockType]. A newer version may know more of them, so they're kept but not shown. */
    val type: String,
    val name: String,
    val icon: String,
    val color: String,
    /** Whether it's also there without anything in it. Otherwise it's a chip until then. */
    val always: Boolean = false,
) {
    val kind: BlockType? get() = BlockType.entries.firstOrNull { it.value == type }
}

/** Something to ask for on everyone's page that goes with the details: a text, or a day if [date] is set. */
@Serializable
data class DetailField(val label: String, val date: Boolean = false)

// The blocks everyone starts with. What's in them is saved with the person.
const val BIRTHDAY_BLOCK = "birthday"
const val GIFTS_LIST = "gifts"
const val ABOUT_BLOCK = "about"
const val DETAILS_BLOCK = "details"

val DEFAULT_BLOCKS: List<Block> = listOf(
    Block(BIRTHDAY_BLOCK, BlockType.DATE.value, "Birthday", "cake", "#f0a83c"),
    Block(GIFTS_LIST, BlockType.LIST.value, "Gift ideas", "gift", "#eb78b0", always = true),
    Block(ABOUT_BLOCK, BlockType.TEXT.value, "About", "heart", "#9d7ce7"),
    Block(DETAILS_BLOCK, BlockType.DETAILS.value, "Details", "user", "#5b9cf0"),
)

val DEFAULT_DETAILS: List<DetailField> = listOf("How we met", "Partner", "Kids", "Pets", "Work").map { DetailField(it) }

fun isDefaultBlock(id: String): Boolean = DEFAULT_BLOCKS.any { it.id == id }

/** The id of what someone has in a text or date block, as there's only one of it. */
fun contentId(blockId: String, personId: String) = "${blockId}_$personId"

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
    /** What's on a person's page, from top to bottom. */
    val blocks: List<Block> = DEFAULT_BLOCKS,
    /** What to ask for in the details. It's also what's offered wherever a detail is added. */
    val details: List<DetailField> = DEFAULT_DETAILS,
    val rhythms: List<CustomRhythm> = emptyList(),
    /** Days of the built-in rhythms that were deleted or moved. */
    val hiddenRhythms: List<Int> = emptyList(),
    /** The built-in ones are on by default. They can be changed and deleted like any other. */
    val interactionTypes: List<InteractionType> = INTERACTION_TYPES,
    /** Whether people without a rhythm are on the radar. */
    val showUntracked: Boolean = false,
) {
    companion object {
        const val ID = "customize"
    }
}

val Customization.lists: List<Block> get() = blocks.filter { it.kind == BlockType.LIST }

/** The details to ask for. What has a block of its own isn't one of them. */
val Customization.detailsToAsk: List<DetailField> get() = details.filter { d -> blocks.none { it.name.trim().equals(d.label.trim(), ignoreCase = true) } }

fun Customization.has(blockId: String): Boolean = blocks.any { it.id == blockId }

val Customization.giftList: Block? get() = blocks.firstOrNull { it.id == GIFTS_LIST }

/** What a single thing in this block is called on a button. */
val Block.addLabel: String get() = if (id == GIFTS_LIST && name == "Gift ideas") "Gift idea" else name

/** "About" is about someone, unless it was renamed. */
fun Block.titleFor(name: String): String = if (id == ABOUT_BLOCK && this.name == "About") "About $name" else this.name

/** The dates that are in use, with the current names of their blocks. */
fun Customization.inUse(dates: List<ImportantDate>): List<ImportantDate> = dates.mapNotNull { date ->
    if (date.blockId == null) date.takeIf { has(DETAILS_BLOCK) } else blocks.firstOrNull { it.id == date.blockId }?.let { date.copy(label = it.name) }
}

/** People as reminders and the like should see them: without a birthday if that block was removed. */
fun Customization.asShown(people: List<Person>): List<Person> =
    if (has(BIRTHDAY_BLOCK)) people else people.map { it.copy(birthday = null) }

/** The built-in rhythms and the user's own, from often to seldom. Compose notices when it changes. */
var allRhythms: List<IntervalSpec> by mutableStateOf(DEFAULT_RHYTHMS)
    private set

/** [inUse] are the days people already have, as a rhythm that isn't there by default must not take them off the radar. */
fun useRhythms(own: List<CustomRhythm>, hidden: List<Int> = emptyList(), inUse: Set<Int> = emptySet()) {
    allRhythms = (own.map { IntervalSpec(it.days, it.label, it.color) } + INTERVALS.filter { (it in DEFAULT_RHYTHMS || it.days in inUse) && it.days !in hidden })
        .ifEmpty { DEFAULT_RHYTHMS }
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

/** What anything is logged as if nothing was picked. It can't be picked itself, or changed. */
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

/** A block that's ready to use. [example] is what could be in it, [empty] what it says for someone without anything in it. */
class BlockTemplate(val block: Block, val example: String, val empty: (String) -> String)

private fun template(id: String, type: BlockType, name: String, icon: String, color: String, example: String, empty: (String) -> String) =
    BlockTemplate(Block(id, type.value, name, icon, color, always = type == BlockType.LIST), example, empty)

val BLOCK_TEMPLATES: List<BlockTemplate> = listOf(
    BlockTemplate(DEFAULT_BLOCKS[0], "") { "When is $it's big day? Tap to add it." },
    BlockTemplate(DEFAULT_BLOCKS[1], "Coffee subscription") { "Heard $it wish for something? Keep it here for the next birthday." },
    BlockTemplate(DEFAULT_BLOCKS[2], "What are they like? What do they love?") { "What is $it like? Tap to write down what you want to remember." },
    BlockTemplate(DEFAULT_BLOCKS[3], "") { "Partner, pets, coffee order… Tap to add the little things." },
    template("promises", BlockType.LIST, "Promises", "checklist", "#9d7ce7", "Help with the move in May") { "Did you promise $it something? Keep it here so it doesn't slip your mind." },
    template("lent", BlockType.LIST, "Lent out", "box", "#f0a83c", "The good drill") { "Did $it borrow something? Keep it here so it finds its way back." },
    template("experiences", BlockType.LIST, "Shared experiences", "camera", "#3fbf9f", "That night train to Vienna") { "What will you and $it still talk about in ten years?" },
    template("travel", BlockType.LIST, "Travel plans", "plane", "#5b9cf0", "Lisbon in autumn") { "Where do you and $it want to go? Keep it here for the next long weekend." },
    template("howwemet", BlockType.TEXT, "How we met", "sparkle", "#3fbf9f", "At the bus stop, in the rain…") { "How did you and $it meet? Tap to write it down." },
    template("anniversary", BlockType.DATE, "Wedding anniversary", "heart", "#e36f73", "") { "When did $it get married? Tap to add it." },
)

private fun templateFor(id: String) = BLOCK_TEMPLATES.firstOrNull { it.block.id == id }

fun exampleFor(blockId: String): String = templateFor(blockId)?.example ?: "What do you want to keep here?"

fun emptyTextFor(block: Block, name: String): String = templateFor(block.id)?.empty?.invoke(name)
    ?: if (block.kind == BlockType.LIST) "Nothing here for $name yet." else "Nothing here for $name yet. Tap to add it."

/** In the order they were added, so nothing jumps around when it's ticked off. */
fun itemsOn(listId: String, personId: String, items: List<ListItem>): List<ListItem> =
    items.filter { it.listId == listId && it.personId == personId }.sortedBy { it.createdAt }
