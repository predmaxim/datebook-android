package io.github.predmaxim.datebook

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

// Цвета и размеры сняты с виджета-образца: docs/specs/2026-12-22-android-widgets-design.md, «Размеры и цвета».
private val TEXT = Color(0xFFF2F2F2)
private val MUTED = Color(0xFF9A9A9A)
private val WEEKDAY = Color(0xFF858585)
private val WEEKEND = Color(0xFFB4B4B4)
private val OUTSIDE = Color(0xFF6C6C6C)
private val TODAY = Color(0xFF7D9BFF)
private val LINE = Color(0xFF303030)
private const val PAST = 0.5f

private val WEEKDAYS = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")

@Composable
fun WeekContent(s: Screen) = Frame {
    Header(s, Step.WEEK, addOn = s.selected)
    Weekdays()
    Row(GlanceModifier.fillMaxWidth().height(36.dp).padding(horizontal = 5.dp)) {
        weekOf(s.selected).forEach { DayCell(it, s, circle = s.selected, outside = false, pick(Step.WEEK, it)) }
    }
    Line()
    AgendaList(s, titled = false)
}

@Composable
fun MonthContent(s: Screen, expanded: Boolean) = Frame {
    val month = YearMonth.from(s.selected)
    Header(s, Step.MONTH, addOn = if (expanded) s.selected else s.today)
    Weekdays()
    // Недели — в своей колонке: Glance не принимает больше 10 детей в одной.
    val grid = if (expanded) GlanceModifier.fillMaxWidth() else GlanceModifier.fillMaxSize().padding(bottom = 8.dp)
    Column(grid) {
        monthGrid(month).forEach { week ->
            val height = if (expanded) GlanceModifier.height(40.dp) else GlanceModifier.defaultWeight()
            Row(height.fillMaxWidth().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                week.forEach {
                    DayCell(
                        it, s,
                        circle = if (expanded) s.selected else s.today.takeIf { t -> YearMonth.from(t) == month },
                        outside = YearMonth.from(it) != month,
                        if (expanded) pick(Step.MONTH, it) else openDay(it, s),
                    )
                }
            }
        }
    }
    if (expanded) {
        Line()
        AgendaList(s, titled = true)
    }
}

@Composable
private fun Frame(content: @Composable () -> Unit) = Column(
    GlanceModifier.fillMaxSize().appWidgetBackground().background(ColorProvider(R.color.widget)).cornerRadius(12.dp),
) { content() }

@Composable
private fun Header(s: Screen, by: Step, addOn: LocalDate) =
    Box(GlanceModifier.fillMaxWidth().height(34.dp), Alignment.Center) {
        Row(GlanceModifier.fillMaxSize().padding(horizontal = 1.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                GlanceModifier.width(40.dp).fillMaxHeight().clickable(pick(by, null)).semantics { contentDescription = "Сегодня" },
                Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_today), null, GlanceModifier.size(20.dp))
                Text("${s.today.dayOfMonth}", GlanceModifier.padding(top = 5.dp), style(TEXT, 8f, FontWeight.Bold))
            }
            Spacer(GlanceModifier.defaultWeight())
            Icon(R.drawable.ic_add, "Новое событие", newEvent(addOn, s))
            Icon(R.drawable.ic_more, "Настройки", actionStartActivity<MainActivity>(), width = 32)
        }
        Row(GlanceModifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Icon(R.drawable.ic_prev, "Назад", stepBy(by, -1))
            Text(monthTitle(s.selected, s.today), style = style(TEXT, 16f, FontWeight.Bold), maxLines = 1)
            Icon(R.drawable.ic_next, "Вперёд", stepBy(by, 1))
        }
    }

@Composable
private fun Icon(@DrawableRes icon: Int, label: String, action: Action, width: Int = 40) =
    Box(GlanceModifier.width(width.dp).fillMaxHeight().clickable(action).semantics { contentDescription = label }, Alignment.Center) {
        Image(ImageProvider(icon), null, GlanceModifier.size(18.dp))
    }

@Composable
private fun Weekdays() = Row(GlanceModifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 2.dp)) {
    WEEKDAYS.forEach { Text(it, GlanceModifier.defaultWeight(), style(WEEKDAY, 11f, align = TextAlign.Center)) }
}

@Composable
private fun androidx.glance.layout.RowScope.DayCell(day: LocalDate, s: Screen, circle: LocalDate?, outside: Boolean, action: Action) =
    Box(
        GlanceModifier.defaultWeight().fillMaxHeight().clickable(action)
            .semantics { contentDescription = dayTitle(day, s.today) + if (day == circle) ", выбран" else "" },
        Alignment.Center,
    ) {
        val style = when {
            day == circle -> style(Color.White, 15f)
            day == s.today -> style(TODAY, 15f, FontWeight.Bold)
            outside -> style(OUTSIDE, 15f)
            day.dayOfWeek >= DayOfWeek.SATURDAY -> style(WEEKEND, 15f)
            else -> style(TEXT, 15f)
        }
        val round = GlanceModifier.size(33.dp)
        Box(if (day == circle) round.background(ImageProvider(R.drawable.circle)) else round, Alignment.Center) {
            Text("${day.dayOfMonth}", style = style, maxLines = 1)
        }
    }

@Composable
private fun Line() = Box(GlanceModifier.fillMaxWidth().padding(start = 11.dp, end = 11.dp, top = 4.dp)) {
    Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(LINE))
}

@Composable
private fun AgendaList(s: Screen, titled: Boolean) = when (val agenda = s.agenda) {
    Agenda.NoAccess -> Notice("Нет доступа к календарю", actionStartActivity<MainActivity>())
    Agenda.NoCalendars -> Notice("Календари не выбраны", actionStartActivity<MainActivity>())
    is Agenda.Day -> if (agenda.events.isEmpty()) Notice("Нет событий", null) else
        LazyColumn(GlanceModifier.fillMaxSize().padding(horizontal = 11.dp)) {
            item {
                if (titled) Text(dayTitle(s.selected, s.today), GlanceModifier.padding(top = 8.dp, bottom = 4.dp), style(MUTED, 12f))
                else Spacer(GlanceModifier.height(8.dp))
            }
            items(agenda.events) { EventRow(it, s) }
        }
}

@Composable
private fun Notice(text: String, action: Action?) =
    Box(GlanceModifier.fillMaxSize().let { if (action != null) it.clickable(action) else it }, Alignment.Center) {
        Text(text, style = style(TEXT, 14.5f))
    }

@Composable
private fun EventRow(e: Event, s: Screen) {
    val past = e.isPast(s.now, s.zone)
    val alpha = if (e.declined || past) PAST else 1f
    val about = listOfNotNull(e.title, e.time(s.zone), e.calendar, "отклонено".takeIf { e.declined }, "прошло".takeIf { past }).joinToString()
    // Высоту задаёт текст: при крупном шрифте телефона фиксированная обрезала бы вторую строку.
    Row(
        GlanceModifier.fillMaxWidth().padding(top = 5.dp, bottom = 9.dp).clickable(openEvent(e))
            .semantics { contentDescription = about },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(GlanceModifier.width(3.dp).height(36.dp).background(Color(e.color).copy(alpha = alpha)).cornerRadius(2.dp))
        Column(GlanceModifier.defaultWeight().padding(start = 10.dp)) {
            Text(e.title, maxLines = 1, style = style(TEXT.copy(alpha = alpha), 14.5f, strike = e.declined))
            Text("${e.time(s.zone)} · ${e.calendar}", maxLines = 1, style = style(MUTED.copy(alpha = alpha), 12f))
        }
        if (e.join != null) {
            Box(
                GlanceModifier.width(40.dp).height(36.dp).clickable(actionStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(e.join))))
                    .semantics { contentDescription = "Войти во встречу" },
                Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_join), null, modifier = GlanceModifier.size(18.dp), alpha = alpha)
            }
        }
    }
}

private fun style(
    color: Color,
    size: Float,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign? = null,
    strike: Boolean = false,
) = TextStyle(
    color = ColorProvider(color),
    fontSize = size.sp,
    fontWeight = weight,
    textAlign = align,
    textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None,
)

private fun millis(day: LocalDate, hour: Int, s: Screen) = day.atTime(LocalTime.of(hour, 0)).atZone(s.zone).toInstant().toEpochMilli()

private fun openDay(day: LocalDate, s: Screen) = actionStartActivity(
    Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath("${millis(day, 12, s)}").build()),
)

private fun openEvent(e: Event) = actionStartActivity(
    Intent(Intent.ACTION_VIEW, CalendarContract.Events.CONTENT_URI.buildUpon().appendPath("${e.id}").build())
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end),
)

/** Для сегодня время не передаём: календарь сам предложит ближайший час, а виджет мог бы отстать. */
private fun newEvent(day: LocalDate, s: Screen): Action {
    val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        // Без своего идентификатора Android считает все «+» одним намерением, и дата берётся от последнего нарисованного.
        .setIdentifier("$day")
    if (day != s.today) intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, millis(day, 9, s))
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, millis(day, 10, s))
    return actionStartActivity(intent)
}
