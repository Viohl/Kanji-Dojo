package ua.syt0r.kanji.core.widget

import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder

/** Asks the platform to redraw the home-screen widget. Bound on Android only. */
interface WidgetRefresher {
    fun requestRefresh()
}

/** Passes the session events on to every recorder; a finished session also refreshes the widget. */
class WidgetAwareSessionRecorder(
    private val delegate: PracticeSessionRecorder,
    private val widgetRefresher: WidgetRefresher?
) : PracticeSessionRecorder {

    override fun onReviewStarted(sessionStart: Instant) = delegate.onReviewStarted(sessionStart)

    override fun onSessionEnded(sessionStart: Instant, endedAt: Instant) {
        delegate.onSessionEnded(sessionStart, endedAt)
        widgetRefresher?.requestRefresh()
    }

    override fun onSessionReopened(sessionStart: Instant) {
        delegate.onSessionReopened(sessionStart)
    }

}
