package io.github.predmaxim.datebook

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** Когда перерисовывать виджеты: по будильнику, по изменению календаря, по системным сообщениям. */
object Updates {
    private const val WATCH = "calendar-watch"
    private const val REFRESH = "refresh"

    fun enqueue(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(REFRESH, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<RefreshWorker>().build())
    }

    /** [watched] — вызов из самой слежки: она одноразовая, следующую ставим за ней. */
    suspend fun refresh(context: Context, watched: Boolean = false) {
        val shown = bump(context)
        val store = CalendarStore(context)
        alarm(context, if (shown) boundary(store) else null)
        val work = WorkManager.getInstance(context)
        if (shown && store.allowed()) {
            work.enqueueUniqueWork(WATCH, if (watched) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, watch())
        } else {
            work.cancelUniqueWork(WATCH)
        }
    }

    private fun watch() = OneTimeWorkRequestBuilder<WatchWorker>().setConstraints(
        Constraints.Builder()
            .addContentUriTrigger(CalendarContract.CONTENT_URI, true)
            .setTriggerContentUpdateDelay(Duration.ofSeconds(1))
            .setTriggerContentMaxDelay(Duration.ofSeconds(10))
            .build(),
    ).build()

    private fun boundary(store: CalendarStore): Long {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val events = try {
            if (store.allowed()) store.events(today, today, zone, store.calendars()) else emptyList()
        } catch (_: Exception) {
            emptyList() // без событий граница — полночь
        }
        return nextBoundary(events, System.currentTimeMillis(), zone)
    }

    private fun alarm(context: Context, at: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, SystemReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        when {
            at == null -> alarms.cancel(intent)
            // RTC без WAKEUP: спящий телефон не будим, сработает при пробуждении.
            alarms.canScheduleExactAlarms() -> alarms.setExact(AlarmManager.RTC, at, intent)
            else -> alarms.set(AlarmManager.RTC, at, intent)
        }
    }
}

class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = Result.success().also { Updates.refresh(applicationContext) }
}

class WatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = Result.success().also { Updates.refresh(applicationContext, watched = true) }
}

/** Будильник, перезагрузка, смена времени, пояса и языка, обновление приложения. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                Updates.refresh(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
