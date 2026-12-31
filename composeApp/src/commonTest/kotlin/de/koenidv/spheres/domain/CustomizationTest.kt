package de.koenidv.spheres.domain

import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.useLanguage
import kotlinx.serialization.json.Json
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomizationTest {
    @BeforeTest
    fun inEnglish() = useLanguage(Strings())


    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun rhythmsAreWrittenInTheLargestUnitThatFits() {
        assertEquals(1 to RhythmUnit.WEEK, rhythmUnits(7))
        assertEquals(2 to RhythmUnit.WEEK, rhythmUnits(14))
        assertEquals(3 to RhythmUnit.WEEK, rhythmUnits(21))
        assertEquals(1 to RhythmUnit.MONTH, rhythmUnits(30))
        assertEquals(2 to RhythmUnit.MONTH, rhythmUnits(60))
        assertEquals(3 to RhythmUnit.MONTH, rhythmUnits(90))
        assertEquals(10 to RhythmUnit.DAY, rhythmUnits(10))
        assertEquals(1 to RhythmUnit.YEAR, rhythmUnits(365))

        assertEquals("Daily", rhythmText(1))
        assertEquals("Weekly", rhythmText(7))
        assertEquals("Quarterly", rhythmText(90))
        assertEquals("Every 3 weeks", rhythmText(21))
        assertEquals("Every 2 months", rhythmText(60))
        assertEquals("Every 10 days", rhythmText(10))
    }

    @Test
    fun ownRhythmsJoinTheBuiltInOnesInOrder() {
        try {
            useRhythms(
                listOf(
                    CustomRhythm(days = 21, label = "Three weeks", color = "#111111"),
                    CustomRhythm(days = 10, label = "Ten days", color = "#222222"),
                    // Same days as "Monthly", so it replaces that
                    CustomRhythm(days = 30, label = "Mine", color = "#333333"),
                )
            )
            assertEquals(listOf(7, 10, 21, 30, 90, 365), allRhythms.map { it.days })
            assertEquals("Mine", intervalInfo(30).label)
            assertEquals("Ten days", intervalInfo(10).label)
            assertEquals("#222222", intervalInfo(10).color)
            // Built-in ones can go, but never all of them without anything instead
            useRhythms(listOf(CustomRhythm(days = 10, label = "Ten days", color = "#222222")), hidden = listOf(7, 365))
            assertEquals(listOf(10, 30, 90), allRhythms.map { it.days })
            // Those that aren't there by default are for whoever already uses them
            useRhythms(emptyList(), hidden = listOf(7), inUse = setOf(14, 30, 45))
            assertEquals(listOf(14, 30, 90, 365), allRhythms.map { it.days })
            useRhythms(emptyList(), hidden = INTERVALS.map { it.days })
            assertEquals(DEFAULT_RHYTHMS, allRhythms)
            // Not an own rhythm any more, so it's written out
            useRhythms(emptyList())
            assertEquals("Every 3 weeks", intervalInfo(21).label)
            assertEquals(DEFAULT_RHYTHMS.map { it.days }, allRhythms.map { it.days })
        } finally {
            useRhythms(emptyList())
        }
    }

    @Test
    fun entriesKnowTheirType() {
        fun entry(kind: EntryKind, typeId: String? = null) = Entry(id = "e", personId = "p", kind = kind, at = 1, createdAt = 1, typeId = typeId)
        try {
            assertEquals("Met up", entry(EntryKind.MEET).type?.label)
            assertNull(entry(EntryKind.CHECKIN).type)
            assertNull(entry(EntryKind.NOTE).type)
            // One changed, one deleted, one added
            useInteractionTypes(
                INTERACTION_TYPES.filter { it.id != "call" }.map { if (it.id == "meet") it.copy(label = "Coffee") else it } +
                    InteractionType("t", "Letter", "letter", "#111111")
            )
            assertEquals("Coffee", entry(EntryKind.MEET).type?.label)
            assertNull(entry(EntryKind.CALL).type)
            assertEquals("Letter", entry(EntryKind.OTHER, "t").type?.label)
            assertEquals("Other", entry(EntryKind.OTHER, "deleted").type?.label)
        } finally {
            useInteractionTypes(INTERACTION_TYPES)
        }
    }

    @Test
    fun oldEntriesStillLoad() {
        val entry = json.decodeFromString<Entry>("""{"id":"e","personId":"p","kind":"call","at":1,"createdAt":2}""")
        assertEquals(EntryKind.CALL, entry.kind)
        assertNull(entry.typeId)
        assertNull(entry.source)

        val newer = json.decodeFromString<Entry>("""{"id":"e","personId":"p","kind":"other","at":1,"createdAt":2,"typeId":"t","fromTheFuture":[1,2]}""")
        assertEquals("t", newer.typeId)
    }

    @Test
    fun customizationLoadsWithMissingAndUnknownFields() {
        val empty = json.decodeFromString<Customization>("{}")
        assertEquals(Customization.ID, empty.id)
        assertEquals(DEFAULT_BLOCKS, empty.blocks)
        assertTrue(json.decodeFromString<Customization>("""{"blocks":[]}""").blocks.isEmpty())
        assertTrue(empty.rhythms.isEmpty() && empty.details == DEFAULT_DETAILS)
        assertEquals(false, empty.showUntracked)

        val newer = json.decodeFromString<Customization>(
            """{"blocks":[{"id":"a","type":"list","name":"A","icon":"star","color":"#fff","extra":1},{"id":"b","type":"fromTheFuture","name":"B","icon":"star","color":"#fff"}],"showUntracked":true,"somethingNew":{"x":1}}"""
        )
        assertEquals(listOf("a"), newer.lists.map { it.id })
        assertNull(newer.blocks[1].kind)
        assertEquals(true, newer.showUntracked)
    }

    @Test
    fun whatHasABlockIsNotAskedForInTheDetails() {
        val custom = Customization(blocks = DEFAULT_BLOCKS + BLOCK_TEMPLATES.first { it.block.id == "howwemet" }.block)
        assertEquals(DEFAULT_DETAILS.map { it.label } - "How we met", custom.detailsToAsk.map { it.label })
    }

    @Test
    fun removedBlocksTakeTheirDatesAlong() {
        fun date(id: String, blockId: String?) = ImportantDate(id = id, personId = "p", label = "Old name", month = 3, day = 1, blockId = blockId, createdAt = 1)
        val dates = listOf(date("1", null), date("2", "anniversary"), date("3", "gone"))
        val custom = Customization(blocks = DEFAULT_BLOCKS + Block("anniversary", "date", "New name", "heart", "#fff"))
        assertEquals(listOf("1" to "Old name", "2" to "New name"), custom.inUse(dates).map { it.id to it.label })
        assertTrue(Customization(blocks = emptyList()).inUse(dates).isEmpty())

        val person = Person(id = "p", name = "Anna", birthday = Birthday(3, 1), createdAt = 1)
        assertNull(Customization(blocks = emptyList()).asShown(listOf(person)).single().birthday)
        assertEquals(person, Customization().asShown(listOf(person)).single())
    }
}
