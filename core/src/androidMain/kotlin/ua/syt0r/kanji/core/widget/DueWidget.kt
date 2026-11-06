package ua.syt0r.kanji.core.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.LocalSize
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.presentation.common.resources.string.getStrings
import ua.syt0r.kanji.presentation.screen.main.features.PracticeLink
import ua.syt0r.kanji.presentation.screen.main.features.PracticeLinks
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.StudyTarget
import ua.syt0r.kanji.study_category_letter
import ua.syt0r.kanji.study_category_vocab

/**
 * Cards due per practice type in use, today's reviews against the daily target and the streak.
 * Tapping a practice type starts its due-only review; anywhere else opens the app. Colours follow
 * the system theme, and the wallpaper's where the system offers it (Android 12 and later).
 */
class DueWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DueWidgetLayout.Small, DueWidgetLayout.Wide, DueWidgetLayout.Large)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val summary = runCatching {
            GlobalContext.get().get<DueSummaryProvider>().load()
        }.onFailure { Logger.d("Widget data failed: $it") }.getOrNull()

        val labels = StudyTarget.entries.associateWith { target ->
            val category = getString(
                if (target.practiceType is ua.syt0r.kanji.core.srs.LetterPracticeType) {
                    Res.string.study_category_letter
                } else {
                    Res.string.study_category_vocab
                }
            )
            category + "\n" + getString(target.typeTitleRes)
        }
        val strings = getStrings()

        provideContent {
            GlanceTheme {
                DueWidgetContent(context, summary, labels, strings.widget.nothingDue, strings)
            }
        }
    }

}

/** Sizes the widget is drawn for: about 2x1, 4x1 and 4x2 cells */
object DueWidgetLayout {
    val Small = DpSize(110.dp, 40.dp)
    val Wide = DpSize(250.dp, 40.dp)
    val Large = DpSize(250.dp, 110.dp)

    /** How many practice types fit by width, and whether there is a second row, by height */
    fun typesThatFit(width: androidx.compose.ui.unit.Dp): Int = if (width < 200.dp) 2 else 5
    fun showsSecondRow(height: androidx.compose.ui.unit.Dp): Boolean = height >= 100.dp
}

@Composable
private fun DueWidgetContent(
    context: Context,
    summary: DueSummary?,
    labels: Map<StudyTarget, String>,
    nothingDue: String,
    strings: ua.syt0r.kanji.presentation.common.resources.string.Strings
) {
    val size = LocalSize.current
    val openApp = actionStartActivity(
        context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
    )

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(8.dp)
            .clickable(openApp)
    ) {
        if (summary == null || (summary.types.isEmpty() && summary.sentences == null)) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = nothingDue,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp)
                )
            }
            return@Column
        }

        val showSecondRow = DueWidgetLayout.showsSecondRow(size.height)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val fit = DueWidgetLayout.typesThatFit(size.width)
            // Graded sentences take a cell like a practice type does, and keep it when there are many
            val sentences = summary.sentences
            summary.types.take(if (sentences != null) fit - 1 else fit).forEach { due ->
                TypeCell(
                    count = due.dueCount,
                    label = labels.getValue(due.target),
                    action = actionStartActivity(practiceIntent(context, due.target)),
                    modifier = GlanceModifier.defaultWeight()
                )
            }
            if (sentences != null) {
                TypeCell(
                    count = sentences.dueCount + sentences.newCount,
                    label = strings.sentences.widgetLabel,
                    action = actionStartActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(PracticeLinks.toUri(PracticeLink.Sentences))
                        ).setPackage(context.packageName)
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }

        if (showSecondRow) {
            Spacer(GlanceModifier.height(6.dp))
            val progress = ua.syt0r.kanji.core.user_data.preferences.DailyReviewTarget
                .progress(summary.reviewsToday, summary.dailyTarget)
            Text(
                text = strings.home.dailyTargetProgress(summary.reviewsToday, summary.dailyTarget) +
                        "  ·  " + strings.widget.streakDays(summary.currentStreak),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp)
            )
            Spacer(GlanceModifier.height(4.dp))
            LinearProgressIndicator(
                progress = progress,
                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                color = GlanceTheme.colors.primary,
                backgroundColor = GlanceTheme.colors.secondaryContainer
            )
        }
    }
}

@Composable
private fun TypeCell(
    count: Int,
    label: String,
    action: Action,
    modifier: GlanceModifier
) {
    Column(
        modifier = modifier.clickable(action).padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = label,
            maxLines = 2,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 10.sp)
        )
    }
}

private fun practiceIntent(context: Context, target: StudyTarget): Intent {
    return Intent(
        Intent.ACTION_VIEW,
        Uri.parse(PracticeLinks.toUri(PracticeLink.Due(target)))
    ).setPackage(context.packageName)
}
