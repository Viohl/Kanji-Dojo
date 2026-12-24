package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import kotlinx.coroutines.Deferred
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.kanji_parts.KanjiPart
import ua.syt0r.kanji.core.tts.toSpokenText
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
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

/** The "Answer by typing" switch. Mixed is when the decks of a practice differ. */
enum class TypingChoice { Off, On, Mixed }

sealed interface VocabPracticeConfiguration {

    data class Flashcard(
        val front: MutableState<Set<VocabCardPart>>,
        val back: MutableState<Set<VocabCardPart>>
    ) : VocabPracticeConfiguration

    data class ReadingPicker(
        val showMeaning: MutableState<Boolean>,
        val typing: MutableState<TypingChoice>,
        val sessionDeckIds: Set<Long>,
        val savedTypedDeckIds: Set<Long>,
        /** "Type readings I know well", from Settings. */
        val typedRecallKnown: Boolean = false,
        /** "Narrow the options after a pause", from Settings; null when off. */
        val narrowOptionsAfter: Duration? = null
    ) : VocabPracticeConfiguration {

        /** Whether the decks of this practice disagree about typing when it is opened. */
        val isMixedSession: Boolean = initialChoice(sessionDeckIds, savedTypedDeckIds) == TypingChoice.Mixed

        /**
         * Typing is saved per deck. A practice can span decks: left as [TypingChoice.Mixed], each
         * deck keeps its own setting, and any other choice is applied to all of them.
         */
        fun updatedTypedDeckIds(): Set<Long> = when (typing.value) {
            TypingChoice.Mixed -> savedTypedDeckIds
            TypingChoice.On -> savedTypedDeckIds + sessionDeckIds
            TypingChoice.Off -> savedTypedDeckIds - sessionDeckIds
        }

        /** The next choice when the switch is tapped. A mixed practice goes round all three. */
        fun toggled(): TypingChoice = when (typing.value) {
            TypingChoice.Mixed -> TypingChoice.On
            TypingChoice.On -> TypingChoice.Off
            TypingChoice.Off -> if (isMixedSession) TypingChoice.Mixed else TypingChoice.On
        }

        companion object {
            fun initialChoice(sessionDeckIds: Set<Long>, typedDeckIds: Set<Long>): TypingChoice {
                val typedCount = sessionDeckIds.count { it in typedDeckIds }
                return when (typedCount) {
                    0 -> TypingChoice.Off
                    sessionDeckIds.size -> TypingChoice.On
                    else -> TypingChoice.Mixed
                }
            }
        }

    }

    data class Writing(
        val question: MutableState<Set<VocabCardPart>>
    ) : VocabPracticeConfiguration

    data class Quiz(
        val question: MutableState<Set<VocabCardPart>>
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
        val kanaReading: String
        val front: Set<VocabCardPart>
        val back: Set<VocabCardPart>
        val showAnswer: State<Boolean>
    }

    interface Reading : VocabReviewState {
        val showMeaning: Boolean
        val partCount: Int
        val answerByTyping: Boolean

        /** Asked by typing because the word is well known, in a deck that doesn't type. */
        val isTypedRecall: Boolean

        /** A typed answer is on show, and the next part waits to be asked for. */
        val isAwaitingNextPart: State<Boolean>

        /** "Narrow the options after a pause": the pause, or null when this card's options never narrow. */
        val narrowOptionsAfter: Duration?

        /**
         * Counts each time a part starts being asked, after an answer or an undo. The part's timer
         * runs from zero for each.
         */
        val partEntry: State<Int>

        /** The options of the part being asked have narrowed: [VocabReadingPart.narrowedAway] are faded. */
        val isCurrentPartNarrowed: State<Boolean>

        /** How long is left before the options of the part asked at [entry] narrow; null if they never will. */
        fun narrowTimeLeft(entry: Int): Duration?

        /** Adds [time] the options of the part asked at [entry] were on show, with the app in front. */
        fun addTimeOnPart(entry: Int, time: Duration)

        /** Narrows the options of the part asked at [entry], if it is still being asked. */
        fun narrowCurrentPart(entry: Int)

        /** The part being asked, or the last one once all are answered. */
        val currentPart: State<VocabReadingPart>
        val currentPartIndex: State<Int>

        /**
         * Whether the part being asked takes an on or a kun reading, to say while it is asked. Null
         * when that is unknown or turned off, and once it is answered.
         */
        val currentReadingKind: State<ReadingOrigin?>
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

        /**
         * A reading of [part] (an option, the answer given, the correct answer) as shown on the card.
         * Display only: answers are submitted and compared as stored.
         */
        fun shownAnswer(part: VocabReadingPart, answer: String): String
    }

    interface Quiz : VocabReviewState {
        val kind: VocabQuizKind

        /** What the question shows, before it is answered. */
        val question: Set<VocabCardPart>

        /** The word as the meaning quiz asks about it, when the question shows it. */
        val promptReading: FuriganaString
        val promptKanaReading: String

        /** The word with its furigana, shown once answered. */
        val revealedReading: FuriganaString
        val options: List<String>
        val correctOption: String
        val answer: State<VocabQuizAnswer?>
        val isRevealed: State<Boolean>

        /** Only for showing once [isRevealed]. */
        val exampleSentence: VocabExampleSentence?
        val speechText: String
        val kanji: List<VocabWordKanji>
    }

    interface Writing : VocabReviewState {
        val charactersData: List<VocabCharacterWritingData>
        val selected: MutableState<VocabCharacterWritingData>
        val kanaReading: String
        val speechText: String
        val question: Set<VocabCardPart>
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

enum class VocabQuizKind { Meaning, Reverse }

/** What was picked in a quiz; null when "Don't know" was. */
data class VocabQuizAnswer(
    val picked: String?,
    val isCorrect: Boolean
)

/** One annotated part of a word, asked about on its own. */
data class VocabReadingPart(
    val compoundIndex: Int,
    val text: String,
    val correctAnswer: String,
    /** The options, in the order shown. */
    val answers: List<String>,
    /** The wrong options, most believable first, as the distractors were chosen. */
    val rankedDistractors: List<String> = answers.filter { it != correctAnswer }
) {

    /**
     * The options that fade when the options narrow: half the wrong ones, rounded down, taken from
     * the least believable end, so the most believable stay. Never the correct one.
     */
    val narrowedAway: Set<String> by lazy {
        val wrong = answers.filter { it != correctAnswer }.distinct()
        val ranked = wrong.sortedBy { option ->
            rankedDistractors.indexOf(option).let { if (it == -1) Int.MAX_VALUE else it }
        }
        narrowedAwayOptions(ranked)
    }

}

/** Half of [rankedWrong], rounded down, from its end: the least believable wrong options. */
fun narrowedAwayOptions(rankedWrong: List<String>): Set<String> =
    rankedWrong.takeLast(rankedWrong.size / 2).toSet()

/**
 * The grade to suggest on reveal: Hard, when every part was answered correctly and at least one
 * only after its options had narrowed. Only a highlight: nothing is pressed or held back.
 */
fun suggestsHardAfterNarrowing(answers: List<VocabReadingPartAnswer>): Boolean =
    answers.isNotEmpty() && answers.all { it.isCorrect } && answers.any { it.narrowed }

data class VocabReadingPartAnswer(
    val part: VocabReadingPart,
    /** What was picked or typed; empty when [dontKnow]. */
    val answer: String,
    val isCorrect: Boolean,
    val dontKnow: Boolean = false,
    /** Some of the part's options had faded before it was answered. */
    val narrowed: Boolean = false
)

enum class VocabReadingPartMark { Current, Right, Wrong }

data class SelectedReadingAnswer(
    val selected: String,
    val correct: String
) {
    val isCorrect = selected == correct
}

/** A kanji of the word, with the main parts it is made of. */
data class VocabWordKanji(
    val character: String,
    val parts: List<KanjiPart>
)

data class VocabExampleSentence(
    val text: String,
    val furigana: FuriganaString,
    val translation: String,
    /** Where the word is in [text], when it can be told. */
    val highlight: IntRange? = null,
    /** What the speech engine gets: the readings shown as furigana, not the written text. */
    val speechText: String = furigana.toSpokenText()
)

data class VocabPracticeReviewState(
    val progress: PracticeQueueProgress,
    val reviewState: VocabReviewState,
    val answers: PracticeAnswers,
    val showing: CardShowing
)

data class VocabSummaryItem(
    val reading: FuriganaString,
    val vocabReference: InfoScreenData.Vocab,
    override val totalReviews: Deferred<Int>,
    override val nextInterval: Duration
) : PracticeSummaryItem
