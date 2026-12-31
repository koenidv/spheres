package de.koenidv.spheres.i18n

import de.koenidv.spheres.domain.Block
import de.koenidv.spheres.domain.CustomRhythm
import de.koenidv.spheres.domain.Customization
import de.koenidv.spheres.domain.DEFAULT_BLOCKS
import de.koenidv.spheres.domain.DEFAULT_RHYTHMS
import de.koenidv.spheres.domain.Birthday
import de.koenidv.spheres.domain.DAY
import de.koenidv.spheres.domain.DueStatus
import de.koenidv.spheres.domain.Fact
import de.koenidv.spheres.domain.INTERACTION_TYPES
import de.koenidv.spheres.domain.Person
import de.koenidv.spheres.domain.allRhythms
import de.koenidv.spheres.domain.formatBirthday
import de.koenidv.spheres.domain.inCurrentLanguage
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.domain.rhythmText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LanguageTest {
    private val english = LANGUAGES.first { it.code == "en" }
    private val german = LANGUAGES.first { it.code == "de" }

    @AfterTest
    fun backToEnglish() = useLanguage(english)

    @Test
    fun picksTheFirstLanguageItSpeaks() {
        assertEquals("de", languageFor(listOf("de-AT")).code)
        assertEquals("de", languageFor(listOf("fr-FR", "de", "en")).code)
        assertEquals("en", languageFor(listOf("en-US", "de-DE")).code)
        assertEquals("en", languageFor(listOf("fr")).code)
        assertEquals("en", languageFor(emptyList()).code)
    }

    @Test
    fun germanDatesAndCases() {
        useLanguage(german)
        val now = 1_700_049_600_000L
        assertEquals("heute", relativeDays(now, now))
        assertEquals("vor 3 Tagen", relativeDays(now - 3 * DAY, now))
        assertEquals("in 2 Wochen", relativeDays(now + 15 * DAY, now))
        assertEquals("vor 1 Jahr", relativeDays(now - 370 * DAY, now))
        assertEquals("12. März 1990", formatBirthday(Birthday(month = 3, day = 12, year = 1990)))
        assertEquals("Alle 3 Wochen", rhythmText(21))
        assertEquals("1 Tag drüber", german.dueText(-1, overdue = true))
        assertEquals("Heute dran", german.dueShort(0, DueStatus.OVERDUE))
        assertEquals("wird morgen 30", german.birthdayWhen(1, 30))
    }

    @Test
    fun defaultsFollowTheLanguage() {
        assertEquals("Weekly", allRhythms.first().label)
        useLanguage(german)
        assertEquals(DEFAULT_RHYTHMS, allRhythms)
        assertEquals("Wöchentlich", allRhythms.first().label)
        assertEquals("Getroffen", INTERACTION_TYPES.first().label)
    }

    @Test
    fun savedNamesFollowTheLanguageUnlessTheyAreTheUsersOwn() {
        val saved = Customization(
            blocks = DEFAULT_BLOCKS.map { if (it.id == "gifts") it.copy(name = "Surprises") else it } + Block("x", "list", "Birthday", "star", "#fff"),
            rhythms = listOf(CustomRhythm(7, "Weekly", "#fff"), CustomRhythm(21, "Now and then", "#fff")),
            interactionTypes = INTERACTION_TYPES
        )
        val person = Person(id = "p", name = "Ada", facts = listOf(Fact("1", "Pets", "Cat"), Fact("2", "Boat", "Red")), createdAt = 0)

        useLanguage(german)
        val shown = saved.inCurrentLanguage()
        assertEquals(listOf("Geburtstag", "Surprises", "Über", "Details", "Birthday"), shown.blocks.map { it.name })
        assertEquals(listOf("Wöchentlich", "Now and then"), shown.rhythms.map { it.label })
        assertEquals("Kennengelernt", shown.details.first().label)
        assertEquals(INTERACTION_TYPES, shown.interactionTypes)
        assertEquals(listOf("Haustiere", "Boat"), person.inCurrentLanguage().facts.map { it.label })

        useLanguage(english)
        assertEquals(saved, shown.inCurrentLanguage())
    }
}
