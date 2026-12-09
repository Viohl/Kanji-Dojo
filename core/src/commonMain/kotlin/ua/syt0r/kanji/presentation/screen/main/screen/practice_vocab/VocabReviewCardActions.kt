package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerMode
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticePartAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabQuizAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartAnswer

/**
 * What can be done on a word card before and at grading: revealing, answering parts, stepping back
 * within the card, and grading. Used by vocab practice and by mixed review, so a word card behaves
 * the same in both.
 */
class VocabReviewCardActions(
    private val scope: CoroutineScope,
    private val practicePreferences: PreferencesContract.PracticePreferences,
    private val practiceQueue: PracticeQueue<*, *>,
    private val speech: JapaneseSpeech,
    /** The word card on screen, or null if there is none. */
    private val currentCard: () -> MutableVocabReviewState?
) {

    // Undo also steps back inside the current card, once one of its parts is answered
    private val _hasAnsweredParts = MutableStateFlow(false)
    val hasAnsweredParts: StateFlow<Boolean> = _hasAnsweredParts

    // From grading until the queue shows the next card, the card on screen is no longer undoable by part
    private var gradePending = false

    fun revealFlashcard() {
        // A stray tap can land after the next card, possibly of the other kind, has loaded
        val currentState = currentCard() as? MutableVocabReviewState.Flashcard ?: return
        if (currentState.showAnswer.value) return
        currentState.showAnswer.value = true
        autoPlayWord(currentState.speechText)
    }

    fun submitReadingPickerAnswer(answer: String) {
        val currentState = currentCard() as? MutableVocabReviewState.Reading ?: return
        recordReadingAnswer(currentState, currentState.answerCurrentPart(answer))
    }

    fun submitReadingDontKnow() {
        val currentState = currentCard() as? MutableVocabReviewState.Reading ?: return
        recordReadingAnswer(currentState, currentState.answerCurrentPartDontKnow())
    }

    private fun recordReadingAnswer(
        currentState: MutableVocabReviewState.Reading,
        partAnswer: VocabReadingPartAnswer?
    ) {
        partAnswer ?: return
        _hasAnsweredParts.value = true
        if (currentState.isRevealed.value) autoPlayWord(currentState.speechText)
        practiceQueue.recordPartAnswer(
            PracticePartAnswer(
                testedPart = partAnswer.part.text,
                chosenAnswer = partAnswer.answer.takeUnless { partAnswer.dontKnow },
                correctAnswer = partAnswer.part.correctAnswer,
                partIndex = currentState.partAnswers.value.lastIndex,
                mode = if (currentState.answerByTyping) ReviewAnswerMode.Typed else ReviewAnswerMode.Pick,
                narrowed = partAnswer.narrowed
            )
        )
    }

    fun submitQuizAnswer(answer: String) {
        val currentState = currentCard() as? MutableVocabReviewState.Quiz ?: return
        recordQuizAnswer(currentState, currentState.pick(answer))
    }

    fun submitQuizDontKnow() {
        val currentState = currentCard() as? MutableVocabReviewState.Quiz ?: return
        recordQuizAnswer(currentState, currentState.pickDontKnow())
    }

    private fun recordQuizAnswer(
        currentState: MutableVocabReviewState.Quiz,
        answer: VocabQuizAnswer?
    ) {
        answer ?: return
        _hasAnsweredParts.value = true
        autoPlayWord(currentState.speechText)
        practiceQueue.recordPartAnswer(
            PracticePartAnswer(
                testedPart = currentState.testedWord,
                chosenAnswer = answer.picked,
                correctAnswer = currentState.correctOption,
                partIndex = 0,
                mode = ReviewAnswerMode.Pick
            )
        )
    }

    /** Only called once the card is answered, so the sound never gives the answer away. */
    private fun autoPlayWord(text: String) {
        if (!speech.isAvailable.value) return
        scope.launch {
            if (practicePreferences.vocabAutoPlayAudio.get()) speech.speak(text)
        }
    }

    fun continueToNextReadingPart() {
        val currentState = currentCard() as? MutableVocabReviewState.Reading ?: return
        currentState.continueToNextPart()
    }

    fun next(answer: PracticeAnswer) {
        gradePending = true
        _hasAnsweredParts.value = false
        scope.launch { practiceQueue.submitAnswer(answer) }
    }

    /**
     * Steps back one answered part of the card on screen. False when there is none, and the last
     * grade is to be undone instead.
     */
    fun undoWithinCard(): Boolean {
        val currentCard = currentCard()
        val reading = currentCard as? MutableVocabReviewState.Reading
        if (!gradePending && reading != null && reading.undoLastPart()) {
            practiceQueue.discardLastPartAnswer()
            _hasAnsweredParts.value = reading.partAnswers.value.isNotEmpty()
            return true
        }
        val quiz = currentCard as? MutableVocabReviewState.Quiz
        if (!gradePending && quiz != null && quiz.undoAnswer()) {
            practiceQueue.discardLastPartAnswer()
            _hasAnsweredParts.value = false
            return true
        }
        return false
    }

    /** A card is always shown afresh, whether new, repeated or brought back by undo. */
    fun onCardShown() {
        _hasAnsweredParts.value = false
        gradePending = false
    }

}
