package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import ua.syt0r.kanji.core.app_data.data.ENCODED_SYMBOL
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.japanese.OnReadingDisplay
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.isTypedReadingCorrect
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.stroke_evaluator.KanjiStrokeEvaluator
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CharacterWriterConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DefaultCharacterWriterState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import kotlin.time.Duration

sealed interface VocabPracticeQueueState {

    data object Loading : VocabPracticeQueueState

    data class Review(
        val state: MutableVocabReviewState,
        val progress: PracticeQueueProgress,
        val answers: PracticeAnswers,
        val showing: CardShowing
    ) : VocabPracticeQueueState

    data class Summary(
        val sessionStart: kotlinx.datetime.Instant,
        val duration: Duration,
        val items: List<VocabSummaryItem>
    ) : VocabPracticeQueueState

}

data class VocabPracticeQueueItem(
    val descriptor: VocabPracticeQueueItemDescriptor,
    override val srsCardKey: SrsCardKey,
    override val srsCard: SrsCard,
    override val deckId: Long,
    override val repeats: Int,
    override val totalMistakes: Int,
    override val data: Deferred<VocabPracticeItemData>,
    override val showing: CardShowing,
) : PracticeQueueItem<VocabPracticeQueueItem> {

    override fun copyForRepeat(answer: PracticeAnswer, showing: CardShowing): VocabPracticeQueueItem {
        return copy(
            showing = showing,
            srsCard = answer.srsAnswer.card,
            repeats = repeats + 1,
            totalMistakes = totalMistakes + answer.mistakes
        )
    }

}

sealed interface VocabPracticeQueueItemDescriptor {

    val cardId: Long
    val practiceType: ScreenVocabPracticeType
    val deckId: Long

    data class Flashcard(
        override val cardId: Long,
        override val deckId: Long,
        val front: Set<VocabCardPart> = VocabCardSide.FlashcardFront.default,
        val back: Set<VocabCardPart> = VocabCardSide.FlashcardBack.default
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.Flashcard
    }

    data class ReadingPicker(
        override val cardId: Long,
        override val deckId: Long,
        val showMeaning: Boolean,
        /** The deck has "Answer by typing" on: every card is typed. */
        val answerByTyping: Boolean = false,
        /** "Type readings I know well": a well-known card may be typed in a deck that picks. */
        val typedRecallKnown: Boolean = false,
        /** "Narrow the options after a pause", or null when off. */
        val narrowOptionsAfter: Duration? = null
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.ReadingPicker
    }

    data class Writing(
        override val cardId: Long,
        override val deckId: Long,
        val question: Set<VocabCardPart> = VocabCardSide.WritingQuestion.default
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.Writing
    }

    data class MeaningQuiz(
        override val cardId: Long,
        override val deckId: Long,
        /** The deck shows furigana, which goes with the word whenever the question shows that. */
        val showFurigana: Boolean,
        val question: Set<VocabCardPart> = VocabCardSide.MeaningQuizQuestion.default
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.MeaningQuiz
    }

    data class ReverseQuiz(
        override val cardId: Long,
        override val deckId: Long,
        val question: Set<VocabCardPart> = VocabCardSide.ReverseQuizQuestion.default
    ) : VocabPracticeQueueItemDescriptor {
        override val practiceType: ScreenVocabPracticeType = ScreenVocabPracticeType.ReverseQuiz
    }

}

data class CharacterWriterData(
    val strokeEvaluator: KanjiStrokeEvaluator,
    val character: String,
    val strokes: List<Path>,
    val configuration: CharacterWriterConfiguration
)

sealed interface VocabPracticeItemData {

    /**
     * How the readings are shown: everything here stays as stored, and the review state and summary
     * get copies through this.
     */
    val display: OnReadingDisplay

    /**
     * A new state for one showing. [typedRecall] asks a reading card by typing, for the whole card,
     * though its deck picks; other kinds of card ignore it.
     */
    fun toReviewState(coroutineScope: CoroutineScope, typedRecall: Boolean = false): MutableVocabReviewState

    data class Flashcard(
        val reading: FuriganaString,
        val hiddenReading: FuriganaString,
        val meaning: String,
        val exampleSentence: VocabExampleSentence?,
        val speechText: String,
        val kanji: List<VocabWordKanji>,
        val front: Set<VocabCardPart>,
        val back: Set<VocabCardPart>,
        val vocabReference: InfoScreenData.Vocab,
        override val display: OnReadingDisplay = OnReadingDisplay.AsStored
    ) : VocabPracticeItemData {

        override fun toReviewState(
            coroutineScope: CoroutineScope,
            typedRecall: Boolean
        ) = MutableVocabReviewState.Flashcard(
            reading = display.furigana(reading),
            noFuriganaReading = display.furigana(hiddenReading),
            kanaReading = display.kana(speechText),
            meaning = meaning,
            exampleSentence = exampleSentence,
            speechText = speechText,
            kanji = kanji,
            front = front,
            back = back,
            vocabReference = vocabReference
        )

    }

    data class Reading(
        val revealedReading: FuriganaString,
        val parts: List<VocabReadingPart>,
        val meaning: String,
        val showMeaning: Boolean,
        val answerByTyping: Boolean,
        val exampleSentence: VocabExampleSentence?,
        val speechText: String,
        val kanji: List<VocabWordKanji>,
        val vocabReference: InfoScreenData.Vocab,
        override val display: OnReadingDisplay = OnReadingDisplay.AsStored,
        /** "Narrow the options after a pause", or null when off. Multiple choice only. */
        val narrowOptionsAfter: Duration? = null,
        /** One for each compound of [revealedReading], or empty when they aren't to be told. */
        val readingKinds: List<ReadingOrigin?> = emptyList()
    ) : VocabPracticeItemData {
        override fun toReviewState(
            coroutineScope: CoroutineScope,
            typedRecall: Boolean
        ) = MutableVocabReviewState.Reading(
            revealedReading = revealedReading,
            parts = parts.map { it.copy(answers = it.answers.shuffled()) },
            meaning = meaning,
            showMeaning = showMeaning,
            answerByTyping = answerByTyping || typedRecall,
            isTypedRecall = typedRecall && !answerByTyping,
            narrowOptionsAfter = narrowOptionsAfter.takeUnless { answerByTyping || typedRecall },
            exampleSentence = exampleSentence,
            speechText = speechText,
            kanji = kanji,
            vocabReference = vocabReference,
            display = display,
            readingKinds = readingKinds
        )
    }

    data class Quiz(
        val kind: VocabQuizKind,
        val question: Set<VocabCardPart>,
        val promptReading: FuriganaString,
        val promptKanaReading: String,
        val options: List<String>,
        val correctOption: String,
        /** What the answer is tested on: the word as written. */
        val testedWord: String,
        val revealedReading: FuriganaString,
        val meaning: String,
        val exampleSentence: VocabExampleSentence?,
        val speechText: String,
        val kanji: List<VocabWordKanji>,
        val vocabReference: InfoScreenData.Vocab,
        override val display: OnReadingDisplay = OnReadingDisplay.AsStored
    ) : VocabPracticeItemData {
        override fun toReviewState(
            coroutineScope: CoroutineScope,
            typedRecall: Boolean
        ) = MutableVocabReviewState.Quiz(
            kind = kind,
            question = question,
            promptReading = display.furigana(promptReading),
            promptKanaReading = display.kana(promptKanaReading),
            options = options.shuffled(),
            correctOption = correctOption,
            testedWord = testedWord,
            revealedReading = display.furigana(revealedReading),
            meaning = meaning,
            exampleSentence = exampleSentence,
            speechText = speechText,
            kanji = kanji,
            vocabReference = vocabReference
        )
    }

    data class Writing(
        val meaning: String,
        val summaryReading: FuriganaString,
        val writerData: List<Pair<String, CharacterWriterData?>>,
        val vocabReference: InfoScreenData.Vocab,
        val kanaReading: String,
        val speechText: String,
        val question: Set<VocabCardPart>,
        override val display: OnReadingDisplay = OnReadingDisplay.AsStored
    ) : VocabPracticeItemData {

        override fun toReviewState(
            coroutineScope: CoroutineScope,
            typedRecall: Boolean
        ) = MutableVocabReviewState.Writing(
            meaning = meaning,
            summaryReading = display.furigana(summaryReading),
            charactersData = writerData.map { (character, writerData) ->
                if (writerData == null)
                    return@map VocabCharacterWritingData.NoStrokes(character)

                VocabCharacterWritingData.WithStrokes(
                    character = character,
                    writerState = writerData.run {
                        DefaultCharacterWriterState(
                            coroutineScope = coroutineScope,
                            strokeEvaluator = strokeEvaluator,
                            character = character,
                            strokes = strokes,
                            configuration = configuration
                        )
                    }
                )
            },
            vocabReference = vocabReference,
            kanaReading = display.kana(kanaReading),
            speechText = speechText,
            question = question
        )

    }

}


sealed interface MutableVocabReviewState {

    val asImmutable: VocabReviewState
    val summaryReading: FuriganaString

    class Flashcard(
        override val reading: FuriganaString,
        override val noFuriganaReading: FuriganaString,
        override val kanaReading: String,
        override val meaning: String,
        override val exampleSentence: VocabExampleSentence?,
        override val speechText: String,
        override val kanji: List<VocabWordKanji>,
        override val front: Set<VocabCardPart>,
        override val back: Set<VocabCardPart>,
        override val vocabReference: InfoScreenData.Vocab,
    ) : MutableVocabReviewState, VocabReviewState.Flashcard {

        override val showAnswer: MutableState<Boolean> = mutableStateOf(false)

        override val summaryReading: FuriganaString = reading
        override val asImmutable: VocabReviewState.Flashcard = this

    }

    class Reading(
        val revealedReading: FuriganaString,
        val parts: List<VocabReadingPart>,
        override val meaning: String,
        override val showMeaning: Boolean,
        override val answerByTyping: Boolean,
        override val isTypedRecall: Boolean = false,
        override val exampleSentence: VocabExampleSentence?,
        override val speechText: String,
        override val kanji: List<VocabWordKanji>,
        override val vocabReference: InfoScreenData.Vocab,
        private val display: OnReadingDisplay = OnReadingDisplay.AsStored,
        override val narrowOptionsAfter: Duration? = null,
        private val readingKinds: List<ReadingOrigin?> = emptyList()
    ) : MutableVocabReviewState, VocabReviewState.Reading {

        override val asImmutable: VocabReviewState.Reading = this

        override val summaryReading: FuriganaString = display.furigana(revealedReading)

        override fun shownAnswer(part: VocabReadingPart, answer: String): String =
            display.answer(part.compoundIndex, answer)
        override val partCount: Int = parts.size

        override val partAnswers = mutableStateOf<List<VocabReadingPartAnswer>>(emptyList())
        override val isAwaitingNextPart = mutableStateOf(false)

        override val isRevealed = derivedStateOf { partAnswers.value.size == parts.size }
        override val currentPartIndex = derivedStateOf {
            val answeredCount = partAnswers.value.size
            if (isAwaitingNextPart.value) answeredCount - 1
            else answeredCount.coerceAtMost(parts.lastIndex)
        }
        override val currentPart = derivedStateOf { parts[currentPartIndex.value] }

        override val currentReadingKind = derivedStateOf {
            if (isRevealed.value || isAwaitingNextPart.value) return@derivedStateOf null
            readingKinds.getOrNull(currentPart.value.compoundIndex)
                ?.takeIf { it != ReadingOrigin.UNKNOWN }
        }

        override val selectedAnswer = derivedStateOf {
            partAnswers.value.takeIf { isRevealed.value }?.last()
                ?.let { SelectedReadingAnswer(it.answer, it.part.correctAnswer) }
        }

        override val partMarks = derivedStateOf {
            val answers = partAnswers.value
            // A word asked as a whole is marked by its options alone
            if (parts.size == 1) return@derivedStateOf emptyMap()
            buildMap {
                answers.forEach {
                    put(
                        it.part.compoundIndex,
                        if (it.isCorrect) VocabReadingPartMark.Right else VocabReadingPartMark.Wrong
                    )
                }
                if (!isAwaitingNextPart.value) {
                    parts.getOrNull(answers.size)?.let {
                        put(it.compoundIndex, VocabReadingPartMark.Current)
                    }
                }
            }
        }

        override val displayReading = derivedStateOf {
            val answeredCount = partAnswers.value.size
            val shown = display.furigana(revealedReading)
            FuriganaString(
                shown.compounds.mapIndexed { compoundIndex, compound ->
                    val partIndex = parts.indexOfFirst { it.compoundIndex == compoundIndex }
                    when {
                        partIndex == -1 || partIndex < answeredCount -> compound
                        partIndex == answeredCount && !isAwaitingNextPart.value ->
                            compound.copy(annotation = ENCODED_SYMBOL)

                        else -> compound.copy(annotation = "")
                    }
                }
            )
        }

        private val _partEntry = mutableStateOf(0)
        override val partEntry: State<Int> = _partEntry
        private val _isCurrentPartNarrowed = mutableStateOf(false)
        override val isCurrentPartNarrowed: State<Boolean> = _isCurrentPartNarrowed
        private var timeOnCurrentPart: Duration = Duration.ZERO

        private fun isAsking(entry: Int): Boolean =
            entry == _partEntry.value && !isRevealed.value && !isAwaitingNextPart.value

        override fun narrowTimeLeft(entry: Int): Duration? {
            val after = narrowOptionsAfter ?: return null
            if (!isAsking(entry) || _isCurrentPartNarrowed.value) return null
            return (after - timeOnCurrentPart).coerceAtLeast(Duration.ZERO)
        }

        override fun addTimeOnPart(entry: Int, time: Duration) {
            if (entry == _partEntry.value) timeOnCurrentPart += time
        }

        override fun narrowCurrentPart(entry: Int) {
            if (narrowOptionsAfter == null || !isAsking(entry)) return
            // Nothing would fade with a single wrong option, so nothing counts as narrowed
            if (currentPart.value.narrowedAway.isEmpty()) return
            _isCurrentPartNarrowed.value = true
        }

        /** The next part (or the same one, after an undo) is asked from scratch, with every option. */
        private fun startPartTimer() {
            timeOnCurrentPart = Duration.ZERO
            _isCurrentPartNarrowed.value = false
            _partEntry.value += 1
        }

        /** Answers the part being asked. Returns the answer, or null if none is being asked. */
        fun answerCurrentPart(answer: String): VocabReadingPartAnswer? {
            if (isRevealed.value || isAwaitingNextPart.value) return null
            val part = currentPart.value
            val isCorrect =
                if (answerByTyping) isTypedReadingCorrect(answer, part.correctAnswer)
                else answer == part.correctAnswer
            return addAnswer(VocabReadingPartAnswer(part, answer, isCorrect))
        }

        /** Counts the part being asked as wrong, without an answer. */
        fun answerCurrentPartDontKnow(): VocabReadingPartAnswer? {
            if (isRevealed.value || isAwaitingNextPart.value) return null
            return addAnswer(VocabReadingPartAnswer(currentPart.value, "", false, dontKnow = true))
        }

        private fun addAnswer(answer: VocabReadingPartAnswer): VocabReadingPartAnswer {
            val partAnswer = answer.copy(narrowed = _isCurrentPartNarrowed.value)
            partAnswers.value += partAnswer
            isAwaitingNextPart.value = answerByTyping && !isRevealed.value
            // The last part's options stay as they were, faded ones included, once revealed
            if (!isRevealed.value) startPartTimer()
            return partAnswer
        }

        /** Takes back the last answered part, which is asked again. False if none is answered. */
        fun undoLastPart(): Boolean {
            if (partAnswers.value.isEmpty()) return false
            partAnswers.value = partAnswers.value.dropLast(1)
            isAwaitingNextPart.value = false
            startPartTimer()
            return true
        }

        fun continueToNextPart() {
            isAwaitingNextPart.value = false
        }

    }

    class Quiz(
        override val kind: VocabQuizKind,
        override val question: Set<VocabCardPart>,
        override val promptReading: FuriganaString,
        override val promptKanaReading: String,
        override val options: List<String>,
        override val correctOption: String,
        val testedWord: String,
        override val revealedReading: FuriganaString,
        override val meaning: String,
        override val exampleSentence: VocabExampleSentence?,
        override val speechText: String,
        override val kanji: List<VocabWordKanji>,
        override val vocabReference: InfoScreenData.Vocab
    ) : MutableVocabReviewState, VocabReviewState.Quiz {

        override val asImmutable: VocabReviewState.Quiz = this
        override val summaryReading: FuriganaString = revealedReading

        override val answer = mutableStateOf<VocabQuizAnswer?>(null)
        override val isRevealed = derivedStateOf { answer.value != null }

        /** Answers the question. Null if it is already answered. */
        fun pick(option: String): VocabQuizAnswer? {
            if (answer.value != null) return null
            return VocabQuizAnswer(option, option == correctOption).also { answer.value = it }
        }

        /** Counts the question as wrong, without an answer. */
        fun pickDontKnow(): VocabQuizAnswer? {
            if (answer.value != null) return null
            return VocabQuizAnswer(null, false).also { answer.value = it }
        }

        /** Takes the answer back, so the question is asked again. False if it is not answered. */
        fun undoAnswer(): Boolean {
            if (answer.value == null) return false
            answer.value = null
            return true
        }

    }

    class Writing(
        override val summaryReading: FuriganaString,
        override val charactersData: List<VocabCharacterWritingData>,
        override val meaning: String,
        override val vocabReference: InfoScreenData.Vocab,
        override val kanaReading: String,
        override val speechText: String,
        override val question: Set<VocabCardPart>
    ) : MutableVocabReviewState, VocabReviewState.Writing {
        override val asImmutable: VocabReviewState.Writing = this
        override val selected: MutableState<VocabCharacterWritingData> = mutableStateOf(
            value = charactersData.firstOrNull { it is VocabCharacterWritingData.WithStrokes }
                ?: charactersData.first()
        )
    }

}