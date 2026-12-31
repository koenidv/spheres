package de.koenidv.spheres.domain

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.inCurrentLanguage
import de.koenidv.spheres.i18n.strings
import kotlinx.serialization.Serializable

enum class BlockType(val value: String) {
    /** Things to tick off, see [ListItem]. */
    LIST("list"),
    /** One day a year, see [ImportantDate]. */
    DATE("date"),
    /** One text per person, saved as a [ListItem] with the id [contentId]. */
    TEXT("text"),
    /** Labels and values. There's only one of these. */
    DETAILS("details");

    val label: String get() = labelIn(strings)
}

fun BlockType.labelIn(language: Strings): String = when (this) {
    BlockType.LIST -> language.list
    BlockType.DATE -> language.dateLabel
    BlockType.TEXT -> language.textLabel
    BlockType.DETAILS -> language.details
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

val DEFAULT_BLOCKS: List<Block> get() = listOf(
    Block(BIRTHDAY_BLOCK, BlockType.DATE.value, strings.birthday, "cake", "#f0a83c"),
    Block(GIFTS_LIST, BlockType.LIST.value, strings.giftIdeas, "gift", "#eb78b0", always = true),
    Block(ABOUT_BLOCK, BlockType.TEXT.value, strings.about, "heart", "#9d7ce7"),
    Block(DETAILS_BLOCK, BlockType.DETAILS.value, strings.details, "user", "#5b9cf0"),
)

val DEFAULT_DETAILS: List<DetailField> get() = with(strings) { listOf(howWeMet, partner, kids, pets, work) }.map { DetailField(it) }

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
val Block.addLabel: String get() = if (id == GIFTS_LIST && name == strings.giftIdeas) strings.giftIdea else name

/** "About" is about someone, unless it was renamed. */
fun Block.titleFor(name: String): String = if (id == ABOUT_BLOCK && this.name == strings.about) strings.aboutName(name) else this.name

/** The dates that are in use, with the current names of their blocks. */
fun Customization.inUse(dates: List<ImportantDate>): List<ImportantDate> = dates.mapNotNull { date ->
    if (date.blockId == null) date.takeIf { has(DETAILS_BLOCK) } else blocks.firstOrNull { it.id == date.blockId }?.let { date.copy(label = it.name) }
}

/** People as reminders and the like should see them: without a birthday if that block was removed. */
fun Customization.asShown(people: List<Person>): List<Person> =
    if (has(BIRTHDAY_BLOCK)) people else people.map { it.copy(birthday = null) }

/** The built-in rhythms and the user's own, from often to seldom. Compose notices when it changes. */
val allRhythms: List<IntervalSpec> by derivedStateOf {
    val (own, hidden, inUse) = rhythmSetup
    (own.map { IntervalSpec(it.days, it.label, it.color) } + INTERVALS.filter { (it in DEFAULT_RHYTHMS || it.days in inUse) && it.days !in hidden })
        .ifEmpty { DEFAULT_RHYTHMS }
        .distinctBy { it.days }
        .sortedBy { it.days }
}

private data class RhythmSetup(val own: List<CustomRhythm> = emptyList(), val hidden: List<Int> = emptyList(), val inUse: Set<Int> = emptySet())

private var rhythmSetup by mutableStateOf(RhythmSetup())

/** [inUse] are the days people already have, as a rhythm that isn't there by default must not take them off the radar. */
fun useRhythms(own: List<CustomRhythm>, hidden: List<Int> = emptyList(), inUse: Set<Int> = emptySet()) {
    rhythmSetup = RhythmSetup(own, hidden, inUse)
}

/** "Weekly" where there's a word for it, otherwise "Every 3 weeks" in the largest unit that fits. A month has 30 days here. */
fun rhythmText(days: Int, language: Strings = strings): String = when (days) {
    1 -> language.daily
    7 -> language.weekly
    14 -> language.twoWeekly
    30 -> language.monthly
    90 -> language.quarterly
    180 -> language.halfYearly
    365 -> language.yearly
    else -> rhythmUnits(days).let { (count, unit) -> language.everyUnits(count, unit) }
}

enum class RhythmUnit(val days: Int) { DAY(1), WEEK(7), MONTH(30), YEAR(365) }

fun rhythmUnits(days: Int): Pair<Int, RhythmUnit> {
    val unit = RhythmUnit.entries.last { days % it.days == 0 }
    return days / unit.days to unit
}

/** The ways of being in touch everyone starts with. */
val INTERACTION_TYPES: List<InteractionType> get() = listOf(
    InteractionType(EntryKind.MEET.value, strings.metUp, "coffee", "#eb78b0"),
    InteractionType(EntryKind.CALL.value, strings.call, "phone", "#5b9cf0"),
    InteractionType(EntryKind.MESSAGE.value, strings.chat, "message", "#3fbf9f"),
)

/** What anything is logged as if nothing was picked. It can't be picked itself, or changed. */
val OTHER_TYPE: InteractionType get() = InteractionType(EntryKind.OTHER.value, strings.other, "sparkle", "#9d7ce7")

fun isBuiltInType(id: String): Boolean = id == OTHER_TYPE.id || INTERACTION_TYPES.any { it.id == id }

/** The interaction types that are in use, [OTHER_TYPE] last. Compose notices when they change. */
val allInteractionTypes: List<InteractionType> by derivedStateOf { (ownTypes ?: INTERACTION_TYPES).filter { it.id != OTHER_TYPE.id } + OTHER_TYPE }

private var ownTypes: List<InteractionType>? by mutableStateOf(null)

fun useInteractionTypes(types: List<InteractionType>) {
    ownTypes = types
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

val BLOCK_TEMPLATES: List<BlockTemplate> get() = listOf(
    BlockTemplate(DEFAULT_BLOCKS[0], "") { strings.emptyBirthday(it) },
    BlockTemplate(DEFAULT_BLOCKS[1], strings.exampleGift) { strings.emptyGifts(it) },
    BlockTemplate(DEFAULT_BLOCKS[2], strings.exampleAbout) { strings.emptyAbout(it) },
    BlockTemplate(DEFAULT_BLOCKS[3], "") { strings.emptyDetails },
    template("promises", BlockType.LIST, strings.promises, "checklist", "#9d7ce7", strings.examplePromise) { strings.emptyPromises(it) },
    template("lent", BlockType.LIST, strings.lentOut, "box", "#f0a83c", strings.exampleLent) { strings.emptyLent(it) },
    template("experiences", BlockType.LIST, strings.sharedExperiences, "camera", "#3fbf9f", strings.exampleExperience) { strings.emptyExperiences(it) },
    template("travel", BlockType.LIST, strings.travelPlans, "plane", "#5b9cf0", strings.exampleTravel) { strings.emptyTravel(it) },
    template("howwemet", BlockType.TEXT, strings.howWeMet, "sparkle", "#3fbf9f", strings.exampleHowWeMet) { strings.emptyHowWeMet(it) },
    template("anniversary", BlockType.DATE, strings.weddingAnniversary, "heart", "#e36f73", "") { strings.emptyAnniversary(it) },
)

private fun templateFor(id: String) = BLOCK_TEMPLATES.firstOrNull { it.block.id == id }

fun exampleFor(blockId: String): String = templateFor(blockId)?.example ?: strings.exampleOther

fun emptyTextFor(block: Block, name: String): String = templateFor(block.id)?.empty?.invoke(name)
    ?: if (block.kind == BlockType.LIST) strings.emptyList(name) else strings.emptyBlock(name)

/** In the order they were added, so nothing jumps around when it's ticked off. */
fun itemsOn(listId: String, personId: String, items: List<ListItem>): List<ListItem> =
    items.filter { it.listId == listId && it.personId == personId }.sortedBy { it.createdAt }

/** What the app suggests to know about someone, or to remember every year. */
private val SUGGESTED_LABELS: List<Strings.() -> String> = listOf(
    { howWeMet }, { partner }, { kids }, { pets }, { work }, { hometown }, { hobbies }, { favouriteFood }, { allergies }, { dreamTrip },
    { weddingAnniversary }, { nameDay }, { workAnniversary }, { childsBirthday }, { dayWeMet }
)

private val BLOCK_NAMES: Map<String, Strings.() -> String> = mapOf(
    BIRTHDAY_BLOCK to { birthday }, GIFTS_LIST to { giftIdeas }, ABOUT_BLOCK to { about }, DETAILS_BLOCK to { details },
    "promises" to { promises }, "lent" to { lentOut }, "experiences" to { sharedExperiences }, "travel" to { travelPlans },
    "howwemet" to { howWeMet }, "anniversary" to { weddingAnniversary }
)

private val TYPE_NAMES: Map<String, Strings.() -> String> = mapOf(
    EntryKind.MEET.value to { metUp }, EntryKind.CALL.value to { call }, EntryKind.MESSAGE.value to { chat }
)

/** With the names that came from the app in the current language. What the user named stays as it is. */
fun Customization.inCurrentLanguage(): Customization = copy(
    blocks = blocks.map { it.copy(name = inCurrentLanguage(it.name, listOfNotNull(BLOCK_NAMES[it.id]))) },
    details = details.map { it.copy(label = inCurrentLanguage(it.label, SUGGESTED_LABELS)) },
    rhythms = rhythms.map { r -> r.copy(label = inCurrentLanguage(r.label, listOf { rhythmText(r.days, this) })) },
    interactionTypes = interactionTypes.map { it.copy(label = inCurrentLanguage(it.label, listOfNotNull(TYPE_NAMES[it.id]))) }
)

fun Person.inCurrentLanguage(): Person =
    if (facts.isEmpty()) this else copy(facts = facts.map { it.copy(label = inCurrentLanguage(it.label, SUGGESTED_LABELS)) })

fun ImportantDate.inCurrentLanguage(): ImportantDate = copy(label = inCurrentLanguage(label, SUGGESTED_LABELS))
