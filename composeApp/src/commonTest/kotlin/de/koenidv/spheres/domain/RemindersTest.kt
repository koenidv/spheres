package de.koenidv.spheres.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class RemindersTest {

    private fun time(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime(2026, 6, day, hour, minute).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    // 3 June 2026 is a Wednesday, so the next Fridays are the 5th, 12th, 19th and 26th
    private val now = time(3, 12)

    /** Someone whose check-in is due on the given day of June at 15:00. */
    private fun dueOn(day: Int, name: String) =
        Person(id = name, name = name, intervalDays = 10, createdAt = time(day, 15) - 10 * DAY)

    private fun schedule(vararg people: Person, at: Long = now) = computeSchedule(people.toList(), emptyList(), at)

    @Test
    fun nothingIsPlannedForThePast() {
        val people = arrayOf(
            dueOn(2, "Ada"),
            dueOn(3, "Ben").copy(followUpAt = time(3, 9), birthday = Birthday(month = 6, day = 3)),
        )
        for (at in listOf(time(3, 9), time(3, 9, 1), now)) {
            assertTrue(schedule(*people, at = at).all { it.at > at })
        }
    }

    @Test
    fun remindsOnTheDueDayAndThenOnFridays() {
        val items = schedule(dueOn(4, "Ada"))
        assertEquals(listOf(time(4, 9), time(12, 9), time(19, 9)), items.take(3).map { it.at })
        assertEquals("Time to catch up with Ada", items[0].title)
        assertEquals("Ada", items[0].personId)
    }

    @Test
    fun fridayReminderSkipsPeopleDueForLessThanThreeDays() {
        // Tuesday the 2nd is three days before Friday the 5th, Wednesday the 3rd only two
        assertEquals(time(5, 9), schedule(dueOn(2, "Ada")).first().at)
        assertEquals(time(12, 9), schedule(dueOn(3, "Ben")).first().at)
    }

    @Test
    fun longOverduePeopleAreStillRemindedOf() {
        val person = Person(id = "p", name = "Ada", intervalDays = 10, createdAt = now - 200 * DAY)
        assertEquals(time(5, 9), schedule(person).first().at)
    }

    @Test
    fun peopleDueOnTheSameDayShareOneNotification() {
        val two = schedule(dueOn(5, "Ada"), dueOn(5, "Ben")).filter { it.at == time(5, 9) }.single()
        assertEquals("2 people would love to hear from you", two.title)
        assertEquals("Ada and Ben", two.body)
        assertNull(two.personId)

        val five = schedule(*listOf("Ada", "Ben", "Cleo", "Dan", "Eve").map { dueOn(5, it) }.toTypedArray())
            .filter { it.at == time(5, 9) }.single()
        assertEquals("Ada, Ben, Cleo and 2 more", five.body)
    }

    @Test
    fun followUpReplacesTheCatchUpOfThatDay() {
        val items = schedule(dueOn(5, "Ada").copy(followUpAt = time(5, 9))).filter { it.at == time(5, 9) }
        assertEquals(listOf("Remember Ada?"), items.map { it.title })
    }

    @Test
    fun birthdayTextMatchesTheDayItArrives() {
        val person = Person(
            id = "p",
            name = "Ada",
            createdAt = now,
            birthday = Birthday(month = 6, day = 20, year = 1996),
            gifts = listOf(Gift(id = "g", text = "Book")),
        )
        val items = schedule(person)
        assertEquals(listOf(time(13, 9), time(20, 9)), items.map { it.at })
        assertEquals(listOf("Ada's birthday is in a week", "Ada's birthday is today"), items.map { it.title })
        assertEquals("They turn 30! Time to send some love.", items[1].body)
    }
}
