package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CharacterWriterState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationCard
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import kotlin.time.Duration

@Serializable
data class VocabPracticeScreenConfiguration(
    val cards: List<Card>,
    val practiceType: ScreenVocabPracticeType
) {

    @Serializable
    data class Card(
        val cardId: Long,
        val deckId: Long
    ) : PracticeConfigurationCard

}

data class VocabPracticeCardConfigurationData(
    val cardId: Long,
    val deckId: Long,
    val srsCardKey: SrsCardKey,
    val isNew: Boolean
)

sealed interface VocabPracticeConfiguration {

    data class Flashcard(
        val translationInFront: MutableState<Boolean>
    ) : VocabPracticeConfiguration

    data class ReadingPicker(
        val showMeaning: MutableState<Boolean>,
        val answerByTyping: MutableState<Boolean>,
        val sessionDeckIds: Set<Long>,
        val savedTypedDeckIds: Set<Long>
    ) : VocabPracticeConfiguration {

        /**
         * Typing is saved per deck. A practice can span decks, and the switch then only speaks for
         * them all if it's changed: left alone, each deck keeps its own setting.
         */
        fun updatedTypedDeckIds(): Set<Long> {
            val initialValue = isTypedForAllDecks(sessionDeckIds, savedTypedDeckIds)
            return when {
                answerByTyping.value == initialValue -> savedTypedDeckIds
                answerByTyping.value -> savedTypedDeckIds + sessionDeckIds
                else -> savedTypedDeckIds - sessionDeckIds
            }
        }

        companion object {
            fun isTypedForAllDecks(sessionDeckIds: Set<Long>, typedDeckIds: Set<Long>): Boolean =
                sessionDeckIds.isNotEmpty() && typedDeckIds.containsAll(sessionDeckIds)
        }

    }

    data class Writing(
        val showKanaReading: MutableState<Boolean>
    ) : VocabPracticeConfiguration

}

sealed interface VocabReviewState {

    val meaning: String
    val vocabReference: InfoScreenData.Vocab

    interface Flashcard : VocabReviewState {
        val reading: FuriganaString
        val noFuriganaReading: FuriganaString
        val exampleSentence: VocabExampleSentence?
        val speechText: String
        val kanji: List<VocabWordKanji>
        val showMeaningInFront: Boolean
        val showAnswer: State<Boolean>
    }

    interface Reading : VocabReviewState {
        val showMeaning: Boolean
        val partCount: Int
        val answerByTyping: Boolean

        /** A typed answer is on show, and the next part waits to be asked for. */
        val isAwaitingNextPart: State<Boolean>

        /** The part being asked, or the last one once all are answered. */
        val currentPart: State<VocabReadingPart>
        val currentPartIndex: State<Int>
        val displayReading: State<FuriganaString>
        val partMarks: State<Map<Int, VocabReadingPartMark>>
        val partAnswers: State<List<VocabReadingPartAnswer>>
        val isRevealed: State<Boolean>

        /** Only for showing once [isRevealed]. */
        val exampleSentence: VocabExampleSentence?
        val speechText: String
        val kanji: List<VocabWordKanji>

        /** The answer given for [currentPart], for marking its options after the last part. */
        val selectedAnswer: State<SelectedReadingAnswer?>
    }

    interface Writing : VocabReviewState {
        val charactersData: List<VocabCharacterWritingData>
        val selected: MutableState<VocabCharacterWritingData>
        val kanaReading: String
        val showKanaReading: Boolean
    }

}

sealed interface VocabCharacterWritingData {

    val character: String

    data class NoStrokes(
        override val character: String
    ) : VocabCharacterWritingData

    data class WithStrokes(
        override val character: String,
        val writerState: CharacterWriterState
    ) : VocabCharacterWritingData

}

/** One annotated part of a word, asked about on its own. */
data class VocabReadingPart(
    val compoundIndex: Int,
    val text: String,
    val correctAnswer: String,
    val answers: List<String>
)

data class VocabReadingPartAnswer(
    val part: VocabReadingPart,
    val answer: String,
    val isCorrect: Boolean
)

enum class VocabReadingPartMark { Current, Right, Wrong }

data class SelectedReadingAnswer(
    val selected: String,
    val correct: String
) {
    val isCorrect = selected == correct
}

/** A kanji of the word, with the radicals it is made of. */
data class VocabWordKanji(
    val character: String,
    val radicals: List<String>
)

data class VocabExampleSentence(
    val text: String,
    val furigana: FuriganaString,
    val translation: String,
    /** Where the word is in [text], when it can be told. */
    val highlight: IntRange? = null
)

data class VocabPracticeReviewState(
    val progress: PracticeQueueProgress,
    val reviewState: VocabReviewState,
    val answers: PracticeAnswers
)

data class VocabSummaryItem(
    val reading: FuriganaString,
    val vocabReference: InfoScreenData.Vocab,
    override val totalReviews: Deferred<Int>,
    override val nextInterval: Duration
) : PracticeSummaryItem
