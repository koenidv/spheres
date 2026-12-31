package de.koenidv.spheres.domain

import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.useLanguage
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryOriginTest {
    @BeforeTest
    fun inEnglish() = useLanguage(Strings())

    private fun entry(kind: EntryKind, text: String, source: String? = null) =
        Entry(id = "e", personId = "p", kind = kind, text = text, at = 0L, createdAt = 0L, source = source)

    @Test
    fun savedSourceWins() {
        assertEquals(EntryOrigin.ASSISTANT, entry(EntryKind.CALL, "12 min call", "assistant").origin)
        assertEquals(EntryOrigin.CALL_DETECTION, entry(EntryKind.CALL, "", "call_detection").origin)
    }

    @Test
    fun olderDetectedCallsAreRecognised() {
        assertEquals(EntryOrigin.CALL_DETECTION, entry(EntryKind.CALL, "42 min call").origin)
    }

    @Test
    fun everythingElseIsByHand() {
        assertNull(entry(EntryKind.CALL, "Great 42 min call").origin)
        assertNull(entry(EntryKind.NOTE, "42 min call").origin)
        assertNull(entry(EntryKind.MEET, "", "from_the_future").origin)
    }

    @Test
    fun editedEntriesBelongToTheUser() {
        val call = Entry(id = "e", personId = "p", kind = EntryKind.CALL, text = "24 min call", at = 0, createdAt = 0)
        assertEquals(EntryOrigin.CALL_DETECTION, call.origin)
        assertEquals(null, call.copy(source = EDITED_BY_USER).origin)
    }

    @Test
    fun historyIsGroupedByDayThenMonth() {
        val now = 1_700_049_600_000L // 15 November 2023, midday
        val day = 86_400_000L
        assertEquals("Today", historySection(now, now))
        assertEquals("Yesterday", historySection(now - day, now))
        assertEquals("November", historySection(now - 5 * day, now))
        assertEquals("October", historySection(now - 30 * day, now))
        assertEquals("November 2022", historySection(now - 365 * day, now))
    }
}
