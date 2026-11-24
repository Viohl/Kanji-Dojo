package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Deferred
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import kotlin.time.Duration

/** A word of the sentence with a dictionary entry, tappable to its info screen. */
data class SentenceWordRef(
    val surface: String,
    val reading: String,
    val meaning: String,
    val reference: InfoScreenData.Vocab
)

/** The one word of the sentence the learner has no card for. [entry] is null if it isn't in the dictionary. */
data class SentenceNewWord(
    val surface: String,
    val reading: String,
    val meaning: String,
    val entry: JapaneseWord?,
    val reference: InfoScreenData.Vocab?,
    /** Where it is in the sentence text, when that can be told. */
    val highlight: IntRange?
)

data class SentencePracticeItemData(
    val tatoebaId: Long,
    val text: String,
    val translation: String,
    val furigana: FuriganaString,
    val speechText: String,
    val newWord: SentenceNewWord?,
    val words: List<SentenceWordRef>
)

/** What is on screen for one showing of a sentence; the reveal is the only thing that changes. */
class SentenceReviewState(val data: SentencePracticeItemData) {
    val revealed = mutableStateOf(false)
}

sealed interface SentenceQueueState {

    data object Loading : SentenceQueueState

    data class Review(
        val state: SentenceReviewState,
        val progress: PracticeQueueProgress,
        val answers: PracticeAnswers
    ) : SentenceQueueState

    data class Summary(
        val sessionStart: Instant,
        val duration: Duration,
        val items: List<SentenceSummaryItem>
    ) : SentenceQueueState

}

data class SentenceQueueItem(
    val tatoebaId: Long,
    override val srsCardKey: SrsCardKey,
    override val srsCard: SrsCard,
    override val deckId: Long,
    override val repeats: Int,
    override val totalMistakes: Int,
    override val data: Deferred<SentencePracticeItemData>,
    override val showing: CardShowing
) : PracticeQueueItem<SentenceQueueItem> {

    override fun copyForRepeat(answer: PracticeAnswer, showing: CardShowing): SentenceQueueItem = copy(
        showing = showing,
        srsCard = answer.srsAnswer.card,
        repeats = repeats + 1,
        totalMistakes = totalMistakes + answer.mistakes
    )

}

data class SentenceSummaryItem(
    val text: String,
    val translation: String,
    override val totalReviews: Deferred<Int>,
    override val nextInterval: Duration
) : PracticeSummaryItem
