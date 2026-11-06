package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.TimeZone
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.stats.StatsCalculator
import ua.syt0r.kanji.core.stats.StatsReport
import ua.syt0r.kanji.presentation.common.resources.string.StatsStrings
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import kotlin.math.roundToInt

private fun Float?.percent(strings: StatsStrings): String =
    this?.let { "${(it * 100).roundToInt()}%" } ?: strings.noData

private fun Long.asPracticeType(): SrsPracticeType? = SrsPracticeType.entries.find { it.value == this }

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Today's numbers, with arrows and a date picker to see the same for any other day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsDaySection(report: StatsReport) {
    val strings = resolveString { stats }
    var selected by remember(report.today) { mutableStateOf(report.today) }
    var showPicker by remember { mutableStateOf(false) }
    val day = remember(selected, report) { report.dayReport(selected) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(if (selected == report.today) strings.todayTitle else selected.toString())
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { selected = selected.minus(1, DateTimeUnit.DAY) }) {
                Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, null)
            }
            IconButton(
                enabled = selected < report.today,
                onClick = { selected = selected.plus(1, DateTimeUnit.DAY) }
            ) { Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, null) }
            TextButton(onClick = { showPicker = true }) { Text(strings.pickDay) }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (day.reviews == 0) Text(strings.noReviews)
                StatRow(strings.reviewsCountTitle, day.reviews.toString())
                StatRow(strings.passRateTitle, day.passRate.percent(strings))
                StatRow(strings.timeSpentTitle, strings.formattedDuration(day.timeSpent))
                StatRow(strings.newCardsTitle, day.newCards.toString())
                Note(strings.passRateNote)
            }
        }
    }

    if (showPicker) {
        val zone = TimeZone.UTC
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = Instant.fromEpochMilliseconds(0)
                .let { selected.toEpochDays() * 86_400_000L }
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        val date = Instant.fromEpochMilliseconds(it).toLocalDateTime(zone).date
                        selected = if (date > report.today) report.today else date
                    }
                    showPicker = false
                }) { Text(strings.pickDayConfirm) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(strings.pickDayCancel) }
            }
        ) { DatePicker(state = pickerState) }
    }
}

private fun LocalDate.toEpochDays(): Long = this.toEpochDays().toLong()

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatsPassRatesSection(report: StatsReport) {
    val strings = resolveString { stats }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(strings.passRatesSectionTitle)
        Note(strings.passRatesNote)
        if (report.passRates.isEmpty()) Text(strings.noReviews)
        report.passRates.forEach { typeRates ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        typeRates.practiceType.asPracticeType()?.let { strings.typeLabel(it) }
                            ?: typeRates.practiceType.toString(),
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        Spacer(Modifier.weight(1.2f))
                        Text(strings.learningStage, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        Text(strings.reviewStage, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    }
                    listOf(
                        StatsCalculator.Window.Week to strings.last7Days,
                        StatsCalculator.Window.Month to strings.last30Days,
                        StatsCalculator.Window.AllTime to strings.allTime
                    ).forEach { (window, label) ->
                        val (learning, review) = typeRates.rates.getValue(window)
                        Row {
                            Text(label, Modifier.weight(1.2f))
                            Text(rateText(learning, strings), Modifier.weight(1f))
                            Text(rateText(review, strings), Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private fun rateText(rate: StatsCalculator.Rate, strings: StatsStrings): String =
    if (rate.reviews == 0) strings.noData else "${rate.value.percent(strings)} (${rate.reviews})"

@Composable
fun StatsForecastSection(report: StatsReport) {
    val strings = resolveString { stats }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(strings.forecastSectionTitle)
        Note(strings.forecastDayHint)
        report.forecast.forEach { forecast ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        forecast.practiceType.asPracticeType()?.let { strings.typeLabel(it) }
                            ?: forecast.practiceType.toString(),
                        fontWeight = FontWeight.Bold
                    )
                    Text(strings.overdueNow(forecast.overdue))
                    BarChart(forecast.perDay, report.today, strings)
                }
            }
        }
    }
}

@Composable
private fun BarChart(values: List<Int>, today: LocalDate, strings: StatsStrings) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary
    val chartHeight = 80.dp
    Row(
        modifier = Modifier.fillMaxWidth().height(chartHeight + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEachIndexed { index, value ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (value > 0) value.toString() else "",
                    style = MaterialTheme.typography.labelSmall
                )
                Box(
                    Modifier.fillMaxWidth().height(chartHeight * (value.toFloat() / max))
                        .background(barColor, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        values.indices.forEach { index ->
            Text(
                today.plus(index, DateTimeUnit.DAY).dayOfMonth.toString(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatsAnswerTimeSection(report: StatsReport) {
    val strings = resolveString { stats }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(strings.answerTimeSectionTitle)
        Note(strings.answerTimeNote)
        if (report.answerTimes.isEmpty()) Text(strings.noReviews)
        report.answerTimes.forEach { time ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        time.practiceType.asPracticeType()?.let { strings.typeLabel(it) }
                            ?: time.practiceType.toString(),
                        fontWeight = FontWeight.Bold
                    )
                    StatRow(strings.median, strings.answerSeconds(time.median.inWholeMilliseconds))
                    StatRow(strings.percentile90, strings.answerSeconds(time.p90.inWholeMilliseconds))
                    Note(
                        when (time.source) {
                            StatsCalculator.TimeSource.AnswerLog -> strings.answerTimeSourceLog
                            StatsCalculator.TimeSource.ReviewDuration -> strings.answerTimeSourceDuration
                            StatsCalculator.TimeSource.Mixed -> strings.answerTimeSourceMixed
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun StatsLeechesSection(report: StatsReport, onShowList: () -> Unit) {
    val strings = resolveString { stats }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(strings.leechesSectionTitle)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.leechesCount(report.leechCount), fontWeight = FontWeight.Bold)
                Note(strings.leechesDescription)
                if (report.leechCount > 0) {
                    TextButton(onClick = onShowList) { Text(strings.leechesList) }
                }
            }
        }
    }
}

@Composable
fun StatsLettersSection(report: StatsReport) {
    val strings = resolveString { stats }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(strings.lettersSectionTitle)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatRow(strings.kanaReviewed, report.letterCounts.kana.toString())
                StatRow(strings.kanjiReviewed, report.letterCounts.kanji.toString())
            }
        }
    }
}

/** How many graded sentences are hidden, with a way to list and restore them. */
@Composable
fun StatsSuspendedSentencesSection(
    onShowList: () -> Unit,
    repository: ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository =
        org.koin.compose.koinInject()
) {
    val strings = resolveString { sentences }
    val count by androidx.compose.runtime.produceState(0) {
        value = repository.getAll().size
        repository.changesFlow.collect { value = repository.getAll().size }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(strings.hiddenTitle)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.hiddenCount(count), fontWeight = FontWeight.Bold)
                if (count > 0) {
                    TextButton(onClick = onShowList) { Text(strings.hiddenListTitle) }
                }
            }
        }
    }
}
