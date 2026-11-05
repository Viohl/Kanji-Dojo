package ua.syt0r.kanji.core.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.nextStudyDayStart
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import java.util.concurrent.TimeUnit

/**
 * Keeps the home-screen widget and app shortcuts current. The widget is redrawn when a session
 * ends or the app is left, when the study day rolls over, and every 30 minutes otherwise.
 */
class DueWidgetScheduler(
    private val context: Context,
    private val workManager: WorkManager
) : WidgetRefresher {

    /** Redraws the widget and refreshes the shortcuts soon, once however often it is asked. */
    override fun requestRefresh() {
        workManager.enqueueUniqueWork(
            NowWorkName,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DueWidgetWorker>().build()
        )
    }

    /** From when a widget is first placed. Does nothing if it is already scheduled. */
    fun schedulePeriodic() {
        workManager.enqueueUniquePeriodicWork(
            PeriodicWorkName,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DueWidgetWorker>(PeriodMinutes, TimeUnit.MINUTES).build()
        )
    }

    fun scheduleRollover(delayMillis: Long) {
        workManager.enqueueUniqueWork(
            RolloverWorkName,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DueWidgetWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(RolloverKey to true))
                .build()
        )
    }

    fun cancelPeriodic() {
        workManager.cancelUniqueWork(PeriodicWorkName)
        workManager.cancelUniqueWork(RolloverWorkName)
    }

    companion object {
        /** WorkManager does not run periodic work more often than every 15 minutes anyway */
        const val PeriodMinutes = 30L
        const val RolloverKey = "rollover"
        private const val NowWorkName = "due_widget_now"
        private const val PeriodicWorkName = "due_widget_periodic"
        private const val RolloverWorkName = "due_widget_rollover"
    }

}

class DueWidgetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params), KoinComponent {

    private val scheduler: DueWidgetScheduler by inject()
    private val appPreferences: PreferencesContract.AppPreferences by inject()
    private val timeUtils: TimeUtils by inject()
    private val shortcuts: AppShortcuts by inject()

    override suspend fun doWork(): Result {
        Logger.d("Due widget worker")
        runCatching { shortcuts.update() }.onFailure { Logger.d("Shortcuts failed: $it") }

        val hasWidgets = GlanceAppWidgetManager(applicationContext)
            .getGlanceIds(DueWidget::class.java).isNotEmpty()
        if (!hasWidgets) {
            // The last widget was removed, so there is nothing to keep fresh
            scheduler.cancelPeriodic()
            return Result.success()
        }

        DueWidget().updateAll(applicationContext)

        if (inputData.getBoolean(DueWidgetScheduler.RolloverKey, false)) {
            scheduleNextRollover()
        }
        return Result.success()
    }

    private suspend fun scheduleNextRollover() {
        val now = timeUtils.now()
        val next = nextStudyDayStart(now, appPreferences.getDayStart())
        // A minute past, so that the day has certainly changed
        val delay = (next - now).inWholeMilliseconds + 60_000L
        scheduler.scheduleRollover(delay)
    }

}
