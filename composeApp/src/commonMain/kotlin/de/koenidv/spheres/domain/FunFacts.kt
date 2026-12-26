package de.koenidv.spheres.domain

import de.koenidv.spheres.platform.currentTimeMillis
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime

private const val PI_PER_DEGREE = kotlin.math.PI / 180

private fun String.capitalized() = lowercase().replaceFirstChar { it.uppercase() }

/**
 * Everything worth telling about someone's people, as whole sentences. Each one only shows up once there's
 * enough behind it. A birthday within the week comes first, the rest starts at another one every day.
 */
fun funFacts(
    people: List<Person>,
    entries: List<Entry>,
    events: List<SocialEvent>,
    now: Long = currentTimeMillis()
): List<String> {
    val tz = systemTimeZone()
    fun dateOf(ts: Long): LocalDate = Instant.fromEpochMilliseconds(ts).toLocalDateTime(tz).date
    val today = dateOf(now)
    val byId = people.associateBy { it.id }
    val first = { p: Person -> firstName(p.name) }
    val talks = entries.filter { !it.kind.isNote && it.personId in byId && it.at <= now }
    val facts = mutableListOf<String>()

    // Birthdays
    val birthdays = people.mapNotNull { p -> p.birthday?.let { p to nextBirthday(it, now) } }.sortedBy { it.second.inDays }
    val soon = birthdays.firstOrNull()?.let { (p, next) ->
        val whenText = when (next.inDays) {
            0 -> "today"
            1 -> "tomorrow"
            else -> "in ${next.inDays} days"
        }
        next.inDays to "Next birthday: ${first(p)}, $whenText."
    }
    if (soon != null && soon.first > 7) facts += soon.second
    birthdays.groupBy { (p, _) -> p.birthday!!.month to p.birthday.day }.values.firstOrNull { it.size >= 2 }?.let {
        facts += "${first(it[0].first)} and ${first(it[1].first)} share a birthday!"
    }
    birthdays.groupingBy { (p, _) -> p.birthday!!.month }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 3 }?.let {
        facts += "${it.value} of your people have their birthday in ${LocalDate(2000, it.key, 1).month.name.capitalized()}."
    }
    val years = people.mapNotNull { it.birthday?.year }
    if (years.size >= 2 && years.max() - years.min() >= 20) {
        facts += "There are ${years.max() - years.min()} years between your oldest and youngest person."
    }

    // Names
    people.filter { first(it).isNotEmpty() }.groupBy { first(it).lowercase() }.values.maxByOrNull { it.size }?.takeIf { it.size >= 2 }?.let {
        facts += "You know ${it.size} people called ${first(it[0])}."
    }
    people.mapNotNull { first(it).firstOrNull()?.uppercaseChar()?.takeIf(Char::isLetter) }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 4 }?.let {
            facts += "${it.value} of your people have a name starting with ${it.key}."
        }

    // Places
    val cities = people.mapNotNull { it.city?.trim()?.ifEmpty { null } }.groupBy { it.lowercase() }
    if (cities.size >= 3) facts += "Your people are spread over ${cities.size} cities."
    cities.values.maxByOrNull { it.size }?.takeIf { it.size >= 3 }?.let { facts += "${it.size} of your people live in ${it[0]}." }
    val countries = people.mapNotNull { it.country?.trim()?.lowercase()?.ifEmpty { null } }.distinct().size
    if (countries >= 3) facts += "You have people in $countries countries."
    val located = people.filter { it.lat != null && it.lng != null }.distinctBy { it.lat to it.lng }.take(150)
    var far: Triple<Person, Person, Double>? = null
    for (i in located.indices) for (j in i + 1 until located.size) {
        val km = distanceKm(located[i], located[j])
        if (km > (far?.third ?: 500.0)) far = Triple(located[i], located[j], km)
    }
    far?.let { (a, b, km) -> facts += "${first(a)} and ${first(b)} live about ${(km / 100).roundToInt() * 100} km apart." }

    // Interactions
    val month = talks.filter { it.at > now - 30 * DAY }
    month.groupingBy { it.personId }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 3 }?.let {
        facts += "You've talked to ${first(byId.getValue(it.key))} the most lately, ${it.value} times in a month."
    }
    val monthPeople = month.map { it.personId }.distinct().size
    if (monthPeople >= 4) facts += "You were in touch with $monthPeople people in the last month."
    val thisYear = talks.count { dateOf(it.at).year == today.year }
    if (thisYear >= 10) facts += "You've logged $thisYear interactions this year."
    if (talks.size >= 10) {
        val (day, count) = talks.groupingBy { dateOf(it.at).dayOfWeek }.eachCount().maxBy { it.value }
        if (count * 4 >= talks.size) facts += "${day.name.capitalized()} is your favourite day to catch up."
    }
    val kinds = talks.filter { it.kind == EntryKind.MEET || it.kind == EntryKind.CALL || it.kind == EntryKind.MESSAGE }
    if (kinds.size >= 8) {
        val (kind, count) = kinds.groupingBy { it.kind }.eachCount().maxBy { it.value }
        if (count * 2 >= kinds.size) facts += when (kind) {
            EntryKind.MEET -> "You mostly catch up in person."
            EntryKind.CALL -> "You mostly catch up on the phone."
            else -> "You mostly catch up by chat."
        }
    }
    val rated = talks.filter { it.quality != null }.sortedByDescending { it.at }.take(10)
    val great = rated.count { it.quality == Quality.GOOD || it.quality == Quality.AMAZING }
    if (rated.size == 10 && great >= 6) facts += "$great of your last 10 rated catch-ups were good or amazing."
    val weeks = talks.map { weekOf(dateOf(it.at)) }.toSet()
    // The current week may still get its first one
    var week = weekOf(today).let { if (it in weeks) it else it - 1 }
    var streak = 0
    while (week in weeks) {
        streak++
        week--
    }
    if (streak >= 3) facts += "You've been in touch with someone $streak weeks in a row!"

    // Events and gifts
    events.map { e -> e to people.count { e.id in it.eventIds } }.maxByOrNull { it.second }?.takeIf { it.second >= 3 }?.let { (e, n) ->
        if (e.name.isNotBlank()) facts += "You met $n of your people at ${e.name}."
    }
    val ideas = people.sumOf { p -> p.gifts.count { !it.done } }
    if (ideas >= 2) facts += "You have $ideas gift ideas up your sleeve."

    val start = if (facts.isEmpty()) 0 else today.toEpochDays().toInt().mod(facts.size)
    val rotated = facts.drop(start) + facts.take(start)
    return listOfNotNull(soon?.takeIf { it.first <= 7 }?.second) + rotated
}

private fun weekOf(date: LocalDate): Int = (date.toEpochDays().toInt() - (date.dayOfWeek.isoDayNumber - 1)).floorDiv(7)

private fun distanceKm(a: Person, b: Person): Double {
    val lat1 = a.lat!! * PI_PER_DEGREE
    val lat2 = b.lat!! * PI_PER_DEGREE
    val dLng = (b.lng!! - a.lng!!) * PI_PER_DEGREE
    val h = sin((lat2 - lat1) / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLng / 2).pow(2)
    return 2 * 6371 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}
