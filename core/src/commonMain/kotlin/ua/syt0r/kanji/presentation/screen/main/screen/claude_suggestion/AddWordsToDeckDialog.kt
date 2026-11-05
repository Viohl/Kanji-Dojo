package ua.syt0r.kanji.presentation.screen.main.screen.claude_suggestion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.WordReadingOption
import ua.syt0r.kanji.core.app_data.data.formattedVocabStringReading
import ua.syt0r.kanji.core.claude_sets.ResolvedSuggestedWord
import ua.syt0r.kanji.core.claude_sets.SuggestedWordResolver
import ua.syt0r.kanji.core.user_data.database.VocabDeck
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.ui.FilledTextField
import ua.syt0r.kanji.presentation.common.ui.WordReadingChooser

private sealed interface Target {
    data object NewDeck : Target
    data class Existing(val deckId: Long) : Target
}

/**
 * Adds the ticked words to a vocab deck I choose, or to a new one, asking which reading a card
 * tests for a word that has several. Words a deck already has are left as they are.
 */
@Composable
fun AddWordsToDeckDialog(
    words: List<ResolvedSuggestedWord>,
    resolver: SuggestedWordResolver,
    onDismissRequest: () -> Unit,
    onAdded: () -> Unit,
    repository: VocabPracticeRepository = koinInject()
) {
    val strings = resolveString { claudeSets }
    val coroutineScope = rememberCoroutineScope()

    val decks by produceDecks(repository)
    var target by remember { mutableStateOf<Target?>(null) }
    var newDeckTitle by remember { mutableStateOf("") }
    val chosenReadings = remember { mutableStateMapOf<String, WordReadingOption>() }
    var saving by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    if (completed) {
        LaunchedEffect(Unit) {
            delay(600)
            onDismissRequest()
        }
    }

    val canAdd = !saving && words.isNotEmpty() && when (target) {
        Target.NewDeck -> newDeckTitle.isNotBlank()
        is Target.Existing -> true
        null -> false
    }

    MultiplatformDialog(
        onDismissRequest = { if (!saving) onDismissRequest() },
        title = { Text(strings.addDialogTitle(words.size)) },
        paddedContent = false,
        content = {
            if (completed) {
                Text(
                    text = strings.addDialogDone(words.size),
                    modifier = Modifier.padding(24.dp)
                )
            } else Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                words.filter { it.options.size > 1 }.forEach { word ->
                    val reading = word.reading ?: return@forEach
                    Text(
                        text = formattedVocabStringReading(reading.kanaReading, reading.kanjiReading),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                    WordReadingChooser(
                        options = word.options,
                        selected = chosenReadings[word.source.key] ?: reading,
                        onSelected = { chosenReadings[word.source.key] = it },
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                }

                AppListItem(
                    onClick = { target = Target.NewDeck },
                    headlineContent = { Text(strings.addDialogNewDeck) },
                    trailingContent = {
                        if (target == Target.NewDeck) Icon(Icons.Default.Check, null)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (target == Target.NewDeck) {
                    FilledTextField(
                        value = newDeckTitle,
                        onValueChange = { newDeckTitle = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                        hintContent = { Text(strings.addDialogNewDeckHint) }
                    )
                }
                decks.forEach { deck ->
                    AppListItem(
                        onClick = { target = Target.Existing(deck.id) },
                        headlineContent = { Text(deck.title) },
                        trailingContent = {
                            if (target == Target.Existing(deck.id)) Icon(Icons.Default.Check, null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        buttons = {
            if (!completed) {
                TextButton(onClick = onDismissRequest, enabled = !saving) {
                    Text(strings.addDialogCancel)
                }
                TextButton(
                    enabled = canAdd,
                    onClick = {
                        val chosenTarget = target ?: return@TextButton
                        saving = true
                        coroutineScope.launch {
                            val cards = words.mapNotNull { word ->
                                val chosen = chosenReadings[word.source.key] ?: word.reading
                                chosen?.let { resolver.createCardData(word, it) }
                            }
                            when (chosenTarget) {
                                Target.NewDeck -> repository.createDeck(newDeckTitle.trim(), cards)
                                // A word the deck already has is skipped by the repository
                                is Target.Existing -> cards.forEach { repository.addCard(chosenTarget.deckId, it) }
                            }
                            onAdded()
                            completed = true
                        }
                    }
                ) { Text(strings.addDialogAdd) }
            }
        }
    )
}

@Composable
private fun produceDecks(repository: VocabPracticeRepository): State<List<VocabDeck>> =
    produceState(initialValue = emptyList()) {
        value = repository.getDecks()
    }
