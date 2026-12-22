package io.github.predmaxim.datebook

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class DatesTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test fun `в сетке столько строк, сколько нужно месяцу`() {
        assertEquals(4, monthGrid(YearMonth.of(2027, 2)).size)
        assertEquals(5, monthGrid(YearMonth.of(2026, 12)).size)
        assertEquals(6, monthGrid(YearMonth.of(2026, 8)).size)
    }

    @Test fun `сетка начинается с понедельника и захватывает соседние месяцы`() {
        val grid = monthGrid(YearMonth.of(2026, 12))
        assertEquals(LocalDate.of(2026, 11, 30), grid.first().first())
        assertEquals(LocalDate.of(2027, 1, 3), grid.last().last())
        grid.forEach { assertEquals(DayOfWeek.MONDAY, it.first().dayOfWeek); assertEquals(7, it.size) }
    }

    @Test fun `неделя выбранного дня`() {
        assertEquals(LocalDate.of(2026, 12, 21), weekOf(today).first())
        assertEquals(LocalDate.of(2026, 12, 14), weekOf(LocalDate.of(2026, 12, 20)).first())
    }

    @Test fun `шаг недели сохраняет день недели`() {
        assertEquals(LocalDate.of(2027, 1, 7), step(LocalDate.of(2026, 12, 31), Step.WEEK, 1, today))
        assertEquals(LocalDate.of(2026, 12, 15), step(today, Step.WEEK, -1, today))
    }

    @Test fun `шаг месяца выбирает первое число, а в текущем месяце — сегодня`() {
        assertEquals(LocalDate.of(2027, 1, 1), step(today, Step.MONTH, 1, today))
        assertEquals(today, step(LocalDate.of(2027, 1, 1), Step.MONTH, -1, today))
    }

    @Test fun `выбор живёт до полуночи`() {
        val picked = LocalDate.of(2026, 12, 15).toEpochDay()
        assertEquals(LocalDate.of(2026, 12, 15), selectedDay(picked, today.toEpochDay(), today))
        assertEquals(today, selectedDay(picked, today.minusDays(1).toEpochDay(), today))
        assertEquals(today, selectedDay(null, null, today))
    }

    @Test fun `названия месяца и дня`() {
        assertEquals("Декабрь", monthTitle(today, today))
        assertEquals("Январь 2027", monthTitle(LocalDate.of(2027, 1, 1), today))
        assertEquals("Сегодня, 22 декабря", dayTitle(today, today))
        assertEquals("24 декабря", dayTitle(LocalDate.of(2026, 12, 24), today))
    }
}
