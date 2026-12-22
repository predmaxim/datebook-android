package io.github.predmaxim.datebook

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters.previousOrSame
import java.util.Locale

val RU: Locale = Locale.forLanguageTag("ru")

private val MONTH = DateTimeFormatter.ofPattern("LLLL", RU)
private val DAY = DateTimeFormatter.ofPattern("d MMMM", RU)

fun weekOf(day: LocalDate): List<LocalDate> {
    val monday = day.with(previousOrSame(DayOfWeek.MONDAY))
    return List(7) { monday.plusDays(it.toLong()) }
}

fun monthGrid(month: YearMonth): List<List<LocalDate>> =
    generateSequence(month.atDay(1).with(previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
        .takeWhile { it <= month.atEndOfMonth() }
        .map(::weekOf)
        .toList()

enum class Step { WEEK, MONTH }

fun step(day: LocalDate, by: Step, delta: Int, today: LocalDate): LocalDate = when (by) {
    Step.WEEK -> day.plusWeeks(delta.toLong())
    Step.MONTH -> YearMonth.from(day).plusMonths(delta.toLong())
        .let { if (it == YearMonth.from(today)) today else it.atDay(1) }
}

/** Выбор действует только в тот день, когда сделан: после полуночи виджет снова показывает сегодня. */
fun selectedDay(epochDay: Long?, setOn: Long?, today: LocalDate): LocalDate =
    if (epochDay != null && setOn == today.toEpochDay()) LocalDate.ofEpochDay(epochDay) else today

fun monthTitle(day: LocalDate, today: LocalDate): String {
    val name = MONTH.format(day).replaceFirstChar { it.titlecase(RU) }
    return if (day.year == today.year) name else "$name ${day.year}"
}

fun dayTitle(day: LocalDate, today: LocalDate): String =
    if (day == today) "Сегодня, ${DAY.format(day)}" else DAY.format(day)
