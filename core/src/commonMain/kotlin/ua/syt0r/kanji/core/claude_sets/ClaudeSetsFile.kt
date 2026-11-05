package ua.syt0r.kanji.core.claude_sets

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard

/** Format of `claude-sets.json`, which Io writes; see `briefs/PHASE-4-FOLDER-CONTRACT.md`. */
@Serializable
data class ClaudeSetsFile(
    val version: Int,
    @SerialName("generated_at")
    val generatedAt: String? = null,
    @SerialName("practice_sets")
    val practiceSets: List<ClaudePracticeSet> = emptyList(),
    val suggestions: List<ClaudeSuggestion> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 1
        const val FILE_NAME = "claude-sets.json"
    }
}

@Serializable
data class ClaudePracticeSet(
    val id: String,
    val title: String,
    val description: String? = null,
    val items: List<ClaudePracticeSetItem> = emptyList()
)

@Serializable
data class ClaudePracticeSetItem(
    val type: String,
    val key: String,
    @SerialName("practice_type")
    val practiceType: Long
) {
    val itemType: NoteItemType? get() = NoteItemType.fromValue(type)
}

@Serializable
data class ClaudeSuggestion(
    val id: String,
    val title: String,
    val description: String? = null,
    val words: List<ClaudeSuggestedWord> = emptyList()
)

@Serializable
data class ClaudeSuggestedWord(
    /** The dictionary `word_id` as text, or `kanji|kana`. */
    val key: String,
    val written: String? = null,
    val kana: String? = null,
    val meaning: String? = null
)

object ClaudeSetsFileFormat {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    /** Fails on malformed JSON, an unknown version, or blank or repeated ids. */
    fun parse(content: String): Result<ClaudeSetsFile> = runCatching {
        val file = json.decodeFromString(ClaudeSetsFile.serializer(), content)
        require(file.version == ClaudeSetsFile.CURRENT_VERSION) {
            "Unsupported sets file version ${file.version}"
        }
        require(file.practiceSets.all { it.id.isNotBlank() }) { "A practice set has no id" }
        require(file.suggestions.all { it.id.isNotBlank() }) { "A suggestion has no id" }
        file.copy(
            // The first of a repeated id wins
            practiceSets = file.practiceSets.distinctBy { it.id },
            suggestions = file.suggestions.distinctBy { it.id }
                .map { suggestion -> suggestion.copy(words = suggestion.words.distinctBy { it.key }) }
        )
    }

}

/** A card of mine that a practice set item points at. */
data class MatchedSetCard(
    val practiceType: SrsPracticeType,
    /** Vocab cards only. */
    val cardId: Long?,
    /** Letter cards only. */
    val letter: String?,
    val deckId: Long
)

data class PracticeSetMatches(
    val cards: List<MatchedSetCard>,
    val matchedItemCount: Int,
    val skippedItemCount: Int
)

/**
 * Finds my cards for a practice set's items. A word item takes every card of the given vocab
 * practice type whose deck entry has that word; a letter item takes the character from the first
 * deck that has it (a letter has one card per practice type, however many decks hold it).
 */
fun matchPracticeSetItems(
    items: List<ClaudePracticeSetItem>,
    vocabCards: List<SavedVocabCard>,
    letterDecks: List<Pair<Long, Collection<String>>>
): PracticeSetMatches {
    val matched = mutableListOf<MatchedSetCard>()
    var matchedItems = 0

    items.distinct().forEach { item ->
        val practiceType = SrsPracticeType.entries.find { it.value == item.practiceType }
        val found: List<MatchedSetCard> = when (item.itemType) {
            NoteItemType.Word -> when (practiceType) {
                SrsPracticeType.VocabFlashcard,
                SrsPracticeType.VocabReadingPicker,
                SrsPracticeType.VocabWriting,
                SrsPracticeType.VocabMeaningQuiz,
                SrsPracticeType.VocabReverseQuiz -> vocabCards
                    .filter { it.matchesWordKey(item.key) }
                    .map { MatchedSetCard(practiceType, it.cardId, null, it.deckId) }

                else -> emptyList()
            }

            NoteItemType.Letter -> when (practiceType) {
                SrsPracticeType.LetterWriting, SrsPracticeType.LetterReading -> {
                    val deckId = letterDecks.firstOrNull { item.key in it.second }?.first
                    listOfNotNull(deckId?.let { MatchedSetCard(practiceType, null, item.key, it) })
                }

                else -> emptyList()
            }

            null -> emptyList()
        }
        if (found.isNotEmpty()) matchedItems++
        matched.addAll(found)
    }

    return PracticeSetMatches(
        cards = matched.distinct(),
        matchedItemCount = matchedItems,
        skippedItemCount = items.distinct().size - matchedItems
    )
}

fun SavedVocabCard.matchesWordKey(key: String): Boolean {
    val separatorIndex = key.indexOf('|')
    return if (separatorIndex == -1) {
        data.dictionaryId != null && data.dictionaryId.toString() == key
    } else {
        val kanji = key.substring(0, separatorIndex)
        val kana = key.substring(separatorIndex + 1)
        (data.kanjiReading ?: "") == kanji && data.kanaReading == kana
    }
}
