import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.DefaultVocabPracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPart
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeSummaryItemUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQuizDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase
import kotlin.random.Random

/** A two-part reading card, 質問, picked from options. */
fun twoPartReadingData(answerByTyping: Boolean = false) = VocabPracticeItemData.Reading(
    revealedReading = FuriganaString(
        listOf(FuriganaStringCompound("質", "しつ"), FuriganaStringCompound("問", "もん"))
    ),
    parts = listOf(
        VocabReadingPart(0, "質", "しつ", listOf("しつ", "しち", "ひつ", "じつ")),
        VocabReadingPart(1, "問", "もん", listOf("もん", "ぶん", "とん", "もう"))
    ),
    meaning = "question",
    showMeaning = true,
    answerByTyping = answerByTyping,
    exampleSentence = null,
    speechText = "しつもん",
    kanji = emptyList(),
    vocabReference = InfoScreenData.Vocab(null, "質問", "しつもん")
)

/** A Random whose every draw is 0, so any chance above 0 is taken. */
object ZeroRandom : Random() {
    override fun nextBits(bitCount: Int): Int = 0
}

/** The real vocab queue on [fixture], giving [readingData] for every reading card. */
fun vocabReadingQueue(
    fixture: PracticeQueueFixture,
    readingData: (VocabPracticeQueueItemDescriptor.ReadingPicker) -> VocabPracticeItemData,
    random: Random
) = DefaultVocabPracticeQueue(
    coroutineScope = fixture.scope,
    timeUtils = fixture.timeUtils,
    srsCardRepository = fixture.srsCardRepository,
    srsScheduler = fixture.srsScheduler,
    getFlashcardReviewStateUseCase = object : GetVocabPracticeFlashcardDataUseCase {
        override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor.Flashcard) =
            error("Not used")
    },
    getReadingReviewStateUseCase = object : GetVocabPracticeReadingDataUseCase {
        override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker) =
            readingData(descriptor)
    },
    getWritingReviewStateUseCase = object : GetVocabPracticeWritingDataUseCase {
        override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor.Writing) =
            error("Not used")
    },
    getQuizReviewStateUseCase = object : GetVocabPracticeQuizDataUseCase {
        override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor) = error("Not used")
    },
    getSummaryItemUseCase = DefaultGetVocabPracticeSummaryItemUseCase(),
    reviewHistoryRepository = fixture.reviewHistoryRepository,
    sessionRecorder = PracticeSessionRecorder.NoOp,
    analyticsManager = object : AnalyticsManager {
        override fun setAnalyticsEnabled(enabled: Boolean) = Unit
        override fun setScreen(screenName: String) = Unit
        override fun sendEvent(eventName: String, parametersBuilder: MutableMap<String, Any>.() -> Unit) = Unit
    },
    random = random
)

suspend fun DefaultVocabPracticeQueue.review(): VocabPracticeQueueState.Review = withTimeout(5_000) {
    state.first { it is VocabPracticeQueueState.Review } as VocabPracticeQueueState.Review
}

/** A reading-picker card of word [wordId] in review, with [stabilityDays] of stability. */
fun PracticeQueueFixture.insertReadingCardInReview(wordId: Long, stabilityDays: Double) = driver.execAll(
    """
    INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
    VALUES ('$wordId', 11, 2, $stabilityDays, 5.0, 0, 6,
            ${timeUtils.instant.toEpochMilliseconds() - 86_400_000}, ${(stabilityDays * 86_400_000).toLong()});
    """
)
