package io.github.predmaxim.datebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class EventTest {
    private val zone = ZoneId.of("Asia/Yekaterinburg")
    private val d22 = LocalDate.of(2026, 12, 22)

    private fun at(day: Int, hour: Int, minute: Int = 0, z: ZoneId = zone) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(z).toInstant().toEpochMilli()

    private fun timed(begin: Long, end: Long, title: String = "x") =
        Event(1, title, begin, end, allDay = false, color = 0, calendar = "Работа", declined = false, join = null)

    /** Конец не включается, как в хранилище Android. */
    private fun allDay(first: Int, next: Int, title: String = "x") = timed(
        LocalDate.of(2026, 12, first).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        LocalDate.of(2026, 12, next).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        title,
    ).copy(allDay = true)

    private fun Event.days(z: ZoneId = zone) = (20..30).filter { isOn(LocalDate.of(2026, 12, it), z) }

    @Test fun `весь день остаётся на своей дате в любом поясе`() {
        assertEquals(listOf(25), allDay(25, 26).days(ZoneId.of("America/New_York")))
        assertEquals(listOf(25), allDay(25, 26).days(ZoneId.of("Asia/Yekaterinburg")))
        assertEquals(listOf(25, 26, 27), allDay(25, 28).days())
    }

    @Test fun `событие через полночь видно в обоих днях`() {
        assertEquals(listOf(22, 23), timed(at(22, 23), at(23, 1)).days())
    }

    @Test fun `конец ровно в полночь не задевает следующий день`() {
        assertEquals(listOf(22), timed(at(22, 22), at(23, 0)).days())
    }

    @Test fun `событие нулевой длины видно`() {
        assertEquals(listOf(22), timed(at(22, 9), at(22, 9)).days())
        assertEquals(listOf(22), timed(at(22, 0), at(22, 0)).days())
    }

    @Test fun `сначала весь день, потом по времени`() {
        val list = listOf(timed(at(22, 15), at(22, 16), "в"), timed(at(22, 10), at(22, 11), "б"), allDay(22, 23, "а"), timed(at(23, 9), at(23, 10), "г"))
        assertEquals(listOf("а", "б", "в"), list.ofDay(d22, zone).map { it.title })
    }

    @Test fun `прошедшие`() {
        val e = timed(at(22, 10), at(22, 11))
        assertFalse(e.isPast(at(22, 10, 59), zone))
        assertTrue(e.isPast(at(22, 11), zone))
        assertFalse(allDay(22, 23).isPast(at(22, 23, 59), zone))
        assertTrue(allDay(22, 23).isPast(at(23, 0), zone))
    }

    @Test fun `время события`() {
        assertEquals("10:00 – 10:15", timed(at(22, 10), at(22, 10, 15)).time(zone))
        assertEquals("Весь день", allDay(22, 23).time(zone))
    }

    @Test fun `граница — ближайший конец, иначе полночь`() {
        val events = listOf(timed(at(22, 10), at(22, 11)), timed(at(22, 15), at(22, 16)), allDay(22, 23))
        assertEquals(at(22, 16), nextBoundary(events, at(22, 11), zone))
        assertEquals(at(23, 0), nextBoundary(events, at(22, 16), zone))
        assertEquals(at(23, 0), nextBoundary(listOf(timed(at(22, 23), at(23, 1))), at(22, 23, 30), zone))
    }

    @Test fun `полночь в день перевода часов`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val noon = LocalDateTime.of(2026, 10, 25, 1, 0).atZone(berlin).toInstant().toEpochMilli()
        val midnight = LocalDate.of(2026, 10, 26).atStartOfDay(berlin).toInstant().toEpochMilli()
        assertEquals(midnight, nextBoundary(emptyList(), noon, berlin))
        assertEquals(24 * 3600_000L, midnight - noon) // в этих сутках 25 часов
    }
}
