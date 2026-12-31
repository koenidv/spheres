package de.koenidv.spheres.domain

import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.useLanguage
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FunFactsTest {
    @BeforeTest
    fun inEnglish() = useLanguage(Strings())

    private val now = 1_700_049_600_000L // Wednesday, 15 November 2023, midday

    private fun person(id: String, name: String, birthday: Birthday? = null, lat: Double? = null, lng: Double? = null) =
        Person(id = id, name = name, birthday = birthday, lat = lat, lng = lng, createdAt = 0)

    private fun talk(id: String, at: Long) = Entry(id = id, personId = "a", kind = EntryKind.MEET, at = at, createdAt = at)

    @Test
    fun nothingToTellWithoutData() {
        assertEquals(emptyList(), funFacts(emptyList(), emptyList(), emptyList(), now))
        assertEquals(emptyList(), funFacts(listOf(person("a", "Anna")), emptyList(), emptyList(), now))
    }

    @Test
    fun aBirthdayThisWeekComesFirst() {
        val people = listOf(person("a", "Anna Lee", Birthday(month = 11, day = 17)), person("b", "Ben"), person("c", "Ben Ode"))
        val facts = funFacts(people, emptyList(), emptyList(), now)
        assertEquals("Next birthday: Anna, in 2 days.", facts.first())
        assertTrue("You know 2 people called Ben." in facts)
    }

    @Test
    fun countsWeeksInARowEvenBeforeTheFirstOneThisWeek() {
        val week = 7 * DAY
        val facts = funFacts(listOf(person("a", "Anna")), (1..4).map { talk("$it", now - it * week) }, emptyList(), now)
        assertTrue("You've been in touch with someone 4 weeks in a row!" in facts, facts.toString())
    }

    @Test
    fun measuresTheLongestDistance() {
        val people = listOf(person("a", "Anna", lat = 48.13, lng = 11.57), person("b", "Ben", lat = 40.71, lng = -74.0), person("c", "Cleo", lat = 48.2, lng = 16.37))
        assertTrue(funFacts(people, emptyList(), emptyList(), now).any { it.startsWith("Ben and Cleo live about 6800") })
    }
}
