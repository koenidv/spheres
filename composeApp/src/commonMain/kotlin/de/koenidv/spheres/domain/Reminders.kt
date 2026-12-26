package de.koenidv.spheres.domain

import de.koenidv.spheres.platform.PlatformNotifications
import de.koenidv.spheres.platform.PlatformReminderItem
import de.koenidv.spheres.platform.currentTimeMillis
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** How far ahead reminders are planned, and so how long they keep coming without opening the app. */
const val REMINDER_HORIZON_DAYS = 60

/** The Friday reminder skips people who became due fewer days ago than this. */
private const val OVERDUE_BUFFER_DAYS = 3

private const val MAX_NAMES = 3

private fun localDate(ts: Long, tz: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(ts).toLocalDateTime(tz).date

private fun LocalDate.at9(tz: TimeZone): Long =
    LocalDateTime(year, monthNumber, dayOfMonth, 9, 0, 0, 0).toInstant(tz).toEpochMilliseconds()

fun at9(ts: Long, tz: TimeZone = systemTimeZone()): Long = localDate(ts, tz).at9(tz)

/**
 * Plans the notifications for the coming days, assuming nothing changes until then. All of them
 * arrive at 9:00, and none are planned for a time that has passed, so syncing never shows one.
 *
 * - Catch-ups: one per day for everyone who becomes due that day. On Fridays it also includes
 *   everyone who has been due for at least [OVERDUE_BUFFER_DAYS] days, so nobody is forgotten
 *   after their first reminder.
 * - Follow-ups: one per person on the chosen day; they are left out of that day's catch-ups.
 * - Birthdays: on the day, and a week ahead if there are open gift ideas.
 * - Other important dates and open things on lists: on the day.
 */
fun computeSchedule(
    people: List<Person>,
    entries: List<Entry>,
    now: Long = currentTimeMillis(),
    dates: List<ImportantDate> = emptyList(),
    listItems: List<ListItem> = emptyList(),
): List<PlatformReminderItem> {
    val tz = systemTimeZone()
    val today = localDate(now, tz)
    val lastDay = today.plus(REMINDER_HORIZON_DAYS, DateTimeUnit.DAY)
    val byPerson = entriesByPerson(entries)
    val items = mutableListOf<PlatformReminderItem>()

    fun add(id: String, day: LocalDate, title: String, body: String, personId: String? = null) {
        val at = day.at9(tz)
        if (at > now && day <= lastDay) items.add(PlatformReminderItem(id, title, body, at, personId))
    }

    val followUpDays = people.mapNotNull { p -> p.followUpAt?.let { p.id to localDate(it, tz) } }.toMap()
    val dueDays = people
        .sortedByDescending { contactScore(it, byPerson[it.id], now)?.priority ?: 0.0 }
        .mapNotNull { p -> dueInfo(p, byPerson[p.id], now)?.let { p to localDate(it.dueAt, tz) } }

    for (offset in 0..REMINDER_HORIZON_DAYS) {
        val day = today.plus(offset, DateTimeUnit.DAY)
        val overdueSince = day.minus(OVERDUE_BUFFER_DAYS, DateTimeUnit.DAY)
        val due = dueDays.filter { (p, dueDay) ->
            (dueDay == day || (day.dayOfWeek == DayOfWeek.FRIDAY && dueDay <= overdueSince)) && followUpDays[p.id] != day
        }.map { it.first }
        when (due.size) {
            0 -> Unit
            1 -> add(
                id = "catchup:$day",
                day = day,
                title = "Time to catch up with ${firstName(due[0].name)}",
                body = "A quick message or call will make their day.",
                personId = due[0].id,
            )
            else -> add(
                id = "catchup:$day",
                day = day,
                title = "${due.size} people would love to hear from you",
                body = joinNames(due.map { firstName(it.name) }),
            )
        }
    }

    for (p in people) {
        val name = firstName(p.name)
        followUpDays[p.id]?.let { day ->
            add("followup:${p.id}:$day", day, "Remember $name?", "You wanted to get back to them today.", p.id)
        }
        if (p.birthday != null) {
            val birthday = nextBirthday(p.birthday, now)
            val day = localDate(birthday.date, tz)
            add(
                id = "bday:${p.id}:${day.year}",
                day = day,
                title = "${name}'s birthday is today",
                body = if (birthday.turns != null) "They turn ${birthday.turns}! Time to send some love." else "Time to send some love.",
            )
            val gifts = p.gifts.filter { !it.done }
            if (gifts.isNotEmpty()) {
                add(
                    id = "gift:${p.id}:${day.year}",
                    day = day.minus(7, DateTimeUnit.DAY),
                    title = "${name}'s birthday is in a week",
                    body = "Your gift ideas: ${gifts.joinToString(", ") { it.text }}",
                )
            }
        }
    }
    val names = people.associate { it.id to firstName(it.name) }
    for (d in dates) {
        val name = names[d.personId] ?: continue
        val next = nextBirthday(d.asBirthday(), now)
        val day = localDate(next.date, tz)
        add(
            id = "date:${d.id}:${day.year}",
            day = day,
            title = "$name: ${d.label}",
            body = if ((next.turns ?: 0) > 0) "That's ${next.turns} ${if (next.turns == 1) "year" else "years"} today! Time to send some love." else "It's today. Time to send some love.",
            personId = d.personId,
        )
    }
    for (item in listItems) {
        val name = names[item.personId] ?: continue
        if (item.done || item.dueAt == null) continue
        val day = localDate(item.dueAt, tz)
        add("item:${item.id}:$day", day, "$name: ${item.text}", "You wanted to think of this today.", item.personId)
    }
    return items.sortedBy { it.at }
}

private fun joinNames(names: List<String>): String {
    val rest = names.size - MAX_NAMES
    return if (rest > 0) {
        "${names.take(MAX_NAMES).joinToString(", ")} and $rest more"
    } else {
        "${names.dropLast(1).joinToString(", ")} and ${names.last()}"
    }
}

fun syncReminderSchedule(
    people: List<Person>,
    entries: List<Entry>,
    dates: List<ImportantDate> = emptyList(),
    listItems: List<ListItem> = emptyList(),
    now: Long = currentTimeMillis(),
) {
    val schedule = computeSchedule(people, entries, now, dates, listItems)
    val byPerson = entriesByPerson(entries)
    val overdue = people.count { p ->
        dueInfo(p, byPerson[p.id], now)?.status == DueStatus.OVERDUE
    }
    PlatformNotifications.syncSchedule(schedule, overdue)
}
