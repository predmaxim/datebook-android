package io.github.predmaxim.datebook

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val TIME = DateTimeFormatter.ofPattern("HH:mm")

/** Одно вхождение события. [begin] и [end] — миллисекунды эпохи; конец не включается. */
data class Event(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val color: Int,
    val calendar: String,
    val declined: Boolean,
    val join: String?,
) {
    // Android хранит события на весь день в UTC: в поясе телефона они съехали бы на соседнюю дату.
    private fun date(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(if (allDay) ZoneOffset.UTC else zone).toLocalDate()

    private fun lastDay(zone: ZoneId) = date(if (end > begin) end - 1 else begin, zone)

    fun isOn(day: LocalDate, zone: ZoneId): Boolean = day in date(begin, zone)..lastDay(zone)

    fun isPast(now: Long, zone: ZoneId): Boolean =
        if (allDay) lastDay(zone) < Instant.ofEpochMilli(now).atZone(zone).toLocalDate() else end <= now

    fun time(zone: ZoneId): String {
        fun clock(millis: Long) = TIME.format(Instant.ofEpochMilli(millis).atZone(zone))
        return if (allDay) "Весь день" else "${clock(begin)} – ${clock(end)}"
    }
}

fun List<Event>.ofDay(day: LocalDate, zone: ZoneId): List<Event> =
    filter { it.isOn(day, zone) }.sortedWith(compareBy({ !it.allDay }, { it.begin }, { it.title }))

/** Когда картинка устареет сама: кончится ближайшее событие или наступит полночь. */
fun nextBoundary(events: List<Event>, now: Long, zone: ZoneId): Long {
    val midnight = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
        .atStartOfDay(zone).toInstant().toEpochMilli()
    return events.filter { !it.allDay && it.end > now }.minOfOrNull { it.end }?.coerceAtMost(midnight) ?: midnight
}
