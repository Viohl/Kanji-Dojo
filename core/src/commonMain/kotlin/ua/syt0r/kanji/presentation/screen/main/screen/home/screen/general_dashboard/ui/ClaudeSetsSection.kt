package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.claude_sets.ClaudeSetsManager
import ua.syt0r.kanji.core.claude_sets.ClaudeSuggestion
import ua.syt0r.kanji.core.claude_sets.MatchedSetCard
import ua.syt0r.kanji.core.claude_sets.PracticeSetSummary
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.ScreenLetterPracticeType
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration

/** One way of practising a set: its matched cards of a single practice type. */
data class SetPracticeOption(
    val titleResolver: StringResolveScope<String>,
    val count: Int,
    val destination: MainDestination
)

/** The sessions a set can start, one per practice type among its matched cards. */
fun PracticeSetSummary.toPracticeOptions(): List<SetPracticeOption> {
    return matches.cards.groupBy { it.practiceType }
        .toList()
        .sortedBy { it.first.value }
        .mapNotNull { (type, cards) -> createPracticeOption(type, cards) }
}

/** Null for a sentence card, which no set or recent list can practise; the caller leaves it out. */
internal fun createPracticeOption(type: SrsPracticeType, cards: List<MatchedSetCard>): SetPracticeOption? {
    return when (type) {
        SrsPracticeType.LetterWriting, SrsPracticeType.LetterReading -> {
            val screenType = ScreenLetterPracticeType.entries.first { it.dataType.srsPracticeType == type }
            SetPracticeOption(
                titleResolver = screenType.titleResolver,
                count = cards.size,
                destination = MainDestination.LetterPractice(
                    LetterPracticeScreenConfiguration(
                        practiceType = screenType,
                        cards = cards.map { LetterPracticeScreenConfiguration.Card(it.letter!!, it.deckId) }
                    )
                )
            )
        }

        SrsPracticeType.VocabFlashcard,
        SrsPracticeType.VocabReadingPicker,
        SrsPracticeType.VocabWriting,
        SrsPracticeType.VocabMeaningQuiz,
        SrsPracticeType.VocabReverseQuiz -> {
            val screenType = ScreenVocabPracticeType.entries.first { it.dataType.srsPracticeType == type }
            SetPracticeOption(
                titleResolver = screenType.titleResolver,
                count = cards.size,
                destination = MainDestination.VocabPractice(
                    VocabPracticeScreenConfiguration(
                        cards = cards.map { VocabPracticeScreenConfiguration.Card(it.cardId!!, it.deckId) },
                        practiceType = screenType
                    )
                )
            )
        }

        SrsPracticeType.SentenceReading -> null
    }
}

/** Practice sets from Claude; nothing is drawn when the file has none. */
@Composable
fun ClaudeSetsSection(
    navigate: (MainDestination) -> Unit,
    manager: ClaudeSetsManager = koinInject()
) {
    val sets by produceState(initialValue = emptyList<PracticeSetSummary>()) {
        manager.observePracticeSets().collect { value = it }
    }
    val suggestions by produceState(initialValue = emptyList<ClaudeSuggestion>()) {
        manager.observeSuggestions().collect { value = it }
    }
    if (sets.isEmpty() && suggestions.isEmpty()) return

    val strings = resolveString { claudeSets }
    var optionsToChoose by remember { mutableStateOf<List<SetPracticeOption>?>(null) }

    optionsToChoose?.let { options ->
        MultiplatformDialog(
            onDismissRequest = { optionsToChoose = null },
            title = { Text(strings.chooseTypeTitle) },
            paddedContent = false,
            content = {
                options.forEach { option ->
                    AppListItem(
                        onClick = {
                            optionsToChoose = null
                            navigate(option.destination)
                        },
                        headlineContent = {
                            Text(strings.chooseTypeOption(resolveString(option.titleResolver), option.count))
                        }
                    )
                }
            },
            buttons = {
                TextButton(onClick = { optionsToChoose = null }) { Text(strings.chooseTypeCancel) }
            }
        )
    }

    Text(
        text = strings.sectionTitle,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    )

    sets.forEach { summary ->
        val options = summary.toPracticeOptions()
        AppListItem(
            onClick = when {
                options.isEmpty() -> null
                options.size == 1 -> { { navigate(options.single().destination) } }
                else -> { { optionsToChoose = options } }
            },
            headlineContent = { Text(summary.set.title) },
            supportingContent = {
                val total = summary.matchedItemCount + summary.skippedItemCount
                val description = summary.set.description?.takeIf { it.isNotBlank() }
                val counts = if (summary.matchedItemCount == 0) strings.setNothingMatched(total)
                else strings.setSummary(summary.matchedItemCount, total, summary.dueCount)
                Text(listOfNotNull(description, counts).joinToString("\n"))
            },
            trailingContent = if (options.isEmpty()) null else {
                { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
            }
        )
    }

    suggestions.forEach { suggestion ->
        AppListItem(
            onClick = { navigate(MainDestination.ClaudeSuggestion(suggestion.id)) },
            headlineContent = { Text(suggestion.title) },
            supportingContent = {
                val description = suggestion.description?.takeIf { it.isNotBlank() }
                Text(listOfNotNull(description, strings.suggestionSummary(suggestion.words.size)).joinToString("\n"))
            },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
        )
    }
}
