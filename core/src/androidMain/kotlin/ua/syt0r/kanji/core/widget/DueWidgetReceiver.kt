package ua.syt0r.kanji.core.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.nextStudyDayStart
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

class DueWidgetReceiver : GlanceAppWidgetReceiver(), KoinComponent {

    override val glanceAppWidget: GlanceAppWidget = DueWidget()

    private val scheduler: DueWidgetScheduler by inject()
    private val appPreferences: PreferencesContract.AppPreferences by inject()
    private val timeUtils: TimeUtils by inject()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduler.schedulePeriodic()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = timeUtils.now()
                val next = nextStudyDayStart(now, appPreferences.getDayStart())
                scheduler.scheduleRollover((next - now).inWholeMilliseconds + 60_000L)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        scheduler.cancelPeriodic()
    }

}
