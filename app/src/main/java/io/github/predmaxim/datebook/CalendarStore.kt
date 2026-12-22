package io.github.predmaxim.datebook

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Instances
import java.time.LocalDate
import java.time.ZoneId

data class Cal(val id: Long, val name: String, val account: String, val color: Int, val visible: Boolean, val shown: Boolean)

/** Календари телефона, только чтение. Методы бросают SecurityException, если доступ отозван. */
class CalendarStore(private val context: Context) {
    // Только отличия от видимости в календаре телефона: новый календарь появляется в виджете сам.
    private val choices = context.getSharedPreferences("calendars", Context.MODE_PRIVATE)

    fun allowed(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun setShown(cal: Cal, shown: Boolean) = choices.edit().run {
        if (shown == cal.visible) remove("${cal.id}") else putBoolean("${cal.id}", shown)
    }.apply()

    fun calendars(): List<Cal> = query(
        Calendars.CONTENT_URI,
        arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.CALENDAR_COLOR, Calendars.VISIBLE),
        order = "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}",
    ) {
        val id = getLong(0)
        val visible = getInt(4) == 1
        Cal(id, getString(1).orEmpty(), getString(2).orEmpty(), opaque(getInt(3)), visible, choices.getBoolean("$id", visible))
    }

    /** События выбранных календарей вокруг [from]..[to]; точный день отбирает [ofDay]. */
    fun events(from: LocalDate, to: LocalDate, zone: ZoneId, calendars: List<Cal>): List<Event> {
        // Сутки запаса: события на весь день лежат в UTC.
        val uri = Instances.CONTENT_URI.buildUpon().let {
            ContentUris.appendId(it, from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            ContentUris.appendId(it, to.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli())
        }.build()
        val shown = calendars.filter { it.shown }.associateBy { it.id }
        return query(
            uri,
            arrayOf(
                Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.CALENDAR_ID,
                Instances.STATUS, Instances.SELF_ATTENDEE_STATUS, Instances.EVENT_LOCATION, Instances.DESCRIPTION,
            ),
        ) {
            val cal = shown[getLong(5)] ?: return@query null
            if (getInt(6) == Instances.STATUS_CANCELED) return@query null
            Event(
                id = getLong(0),
                title = getString(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty().ifEmpty { "Без названия" },
                begin = getLong(2),
                end = getLong(3),
                allDay = getInt(4) == 1,
                color = cal.color,
                calendar = cal.name,
                declined = getInt(7) == Attendees.ATTENDEE_STATUS_DECLINED,
                join = findJoin(getString(8), getString(9)),
            )
        }
    }

    private fun opaque(color: Int) = color or 0xFF000000.toInt()

    private fun <T : Any> query(
        uri: android.net.Uri,
        columns: Array<String>,
        order: String? = null,
        row: Cursor.() -> T?,
    ): List<T> {
        val cursor = context.contentResolver.query(uri, columns, null, null, order)
            ?: throw IllegalStateException("хранилище календарей не ответило: $uri")
        return cursor.use { c -> buildList { while (c.moveToNext()) c.row()?.let(::add) } }
    }
}
