package io.github.predmaxim.datebook

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.LocalDate
import java.time.ZoneId

/** Состояние одного виджета на экране. */
object Keys {
    val SELECTED = longPreferencesKey("selected")
    val SET_ON = longPreferencesKey("set_on")

    /** Растёт, когда меняется что-то снаружи: события, настройки, время. */
    val REVISION = intPreferencesKey("revision")
}

sealed interface Agenda {
    data object NoAccess : Agenda
    data object NoCalendars : Agenda
    data class Day(val events: List<Event>) : Agenda
}

/** Всё, что рисует виджет. Собирается целиком, чтобы выбранный день и список не расходились. */
data class Screen(val today: LocalDate, val now: Long, val zone: ZoneId, val selected: LocalDate, val agenda: Agenda)

fun Preferences.selected(today: LocalDate): LocalDate = selectedDay(this[Keys.SELECTED], this[Keys.SET_ON], today)

fun loadScreen(context: Context, prefs: Preferences): Screen {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val selected = prefs.selected(today)
    return Screen(today, System.currentTimeMillis(), zone, selected, loadAgenda(CalendarStore(context), selected, zone))
}

private fun loadAgenda(store: CalendarStore, day: LocalDate, zone: ZoneId): Agenda {
    if (!store.allowed()) return Agenda.NoAccess
    return try {
        val calendars = store.calendars()
        if (calendars.none { it.shown }) Agenda.NoCalendars
        else Agenda.Day(store.events(day, day, zone, calendars).ofDay(day, zone))
    } catch (e: Exception) {
        // Доступ отозвали между проверкой и чтением или хранилище не ответило: «Нет событий» было бы неправдой.
        Log.w("Datebook", "календарь не прочитан", e)
        Agenda.NoAccess
    }
}
