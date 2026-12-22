package io.github.predmaxim.datebook

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

abstract class DatebookWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    @Composable
    abstract fun Content(s: Screen)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val saved = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val first = withContext(Dispatchers.IO) { loadScreen(context, saved) }
        provideContent {
            // Живая сессия Glance не зовёт provideGlance снова, поэтому новое состояние читаем здесь.
            // Пока идёт чтение, на экране прежняя картинка целиком.
            val prefs = currentState<Preferences>()
            val screen by produceState(first, prefs) { value = withContext(Dispatchers.IO) { loadScreen(context, prefs) } }
            Content(screen)
        }
    }
}

class WeekWidget : DatebookWidget() {
    @Composable
    override fun Content(s: Screen) = WeekContent(s)
}

/** Список дня появляется, когда под шестью строками помещаются дата и три события: 299 + около 180 dp. */
private val WITH_LIST = DpSize(245.dp, 480.dp)

class MonthWidget : DatebookWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(245.dp, 266.dp), WITH_LIST))

    @Composable
    override fun Content(s: Screen) = MonthContent(s, expanded = LocalSize.current.height >= WITH_LIST.height)
}

private fun widget(kind: Step): DatebookWidget = if (kind == Step.WEEK) WeekWidget() else MonthWidget()

private val KIND = ActionParameters.Key<String>("kind")
private val DAY = ActionParameters.Key<Long>("day")
private val DELTA = ActionParameters.Key<Int>("delta")

/** Без дня — сегодня на момент нажатия: картинка могла остаться вчерашней. */
fun pick(kind: Step, day: LocalDate?) = actionRunCallback<SelectDay>(
    if (day == null) actionParametersOf(KIND to kind.name) else actionParametersOf(KIND to kind.name, DAY to day.toEpochDay()),
)

fun stepBy(kind: Step, delta: Int) = actionRunCallback<StepBy>(actionParametersOf(KIND to kind.name, DELTA to delta))

class SelectDay : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val day = parameters[DAY]?.let(LocalDate::ofEpochDay)
        choose(context, glanceId, parameters) { _, today -> day ?: today }
    }
}

class StepBy : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[DELTA] ?: return
        val kind = Step.valueOf(parameters[KIND] ?: return)
        // Шаг — от сохранённого дня, а не от картинки: быстрые нажатия подряд не теряются.
        choose(context, glanceId, parameters) { prefs, today -> step(prefs.selected(today), kind, delta, today) }
    }
}

private suspend fun choose(
    context: Context,
    id: GlanceId,
    parameters: ActionParameters,
    next: (Preferences, LocalDate) -> LocalDate,
) {
    val kind = Step.valueOf(parameters[KIND] ?: return)
    updateAppWidgetState(context, id) {
        val today = LocalDate.now()
        it[Keys.SELECTED] = next(it, today).toEpochDay()
        it[Keys.SET_ON] = today.toEpochDay()
    }
    widget(kind).update(context, id)
}

/** Перерисовать все виджеты: изменились события, настройки или время. Вернёт, есть ли они на экране. */
suspend fun bump(context: Context): Boolean {
    val manager = GlanceAppWidgetManager(context)
    var any = false
    for (widget in listOf(WeekWidget(), MonthWidget())) for (id in manager.getGlanceIds(widget.javaClass)) {
        any = true
        // Сбой одного виджета не должен оставить остальные без обновления, а приложение — без будильника.
        try {
            updateAppWidgetState(context, id) { it[Keys.REVISION] = (it[Keys.REVISION] ?: 0) + 1 }
            widget.update(context, id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Datebook", "виджет не обновлён", e)
        }
    }
    return any
}

abstract class DatebookReceiver : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Updates.enqueue(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Updates.enqueue(context)
    }
}

class WeekReceiver : DatebookReceiver() {
    override val glanceAppWidget = WeekWidget()
}

class MonthReceiver : DatebookReceiver() {
    override val glanceAppWidget = MonthWidget()
}
