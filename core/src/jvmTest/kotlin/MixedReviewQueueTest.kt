import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardSide
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.stroke_evaluator.DefaultKanjiStrokeEvaluator
import ua.syt0r.kanji.presentation.common.Paginateable
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeExampleWord
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeLayoutConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.WritingPracticeInputMode
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueItemDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.DefaultMixedReviewQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewCardQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeItemDataLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeSummaryItemUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQuizDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.hours

/** A mixed review on the real queue and database: a kanji writing card and two word cards. */
class MixedReviewQueueTest {

    private val start = Instant.parse("2026-12-09T10:00:00Z")
    private val fixture = PracticeQueueFixture(start)

    private val queue = DefaultMixedReviewQueue(
        coroutineScope = fixture.scope,
        timeUtils = fixture.timeUtils,
        srsCardRepository = fixture.srsCardRepository,
        srsScheduler = fixture.srsScheduler,
        reviewHistoryRepository = fixture.reviewHistoryRepository,
        analyticsManager = object : AnalyticsManager {
            override fun setAnalyticsEnabled(enabled: Boolean) = Unit
            override fun setScreen(screenName: String) = Unit
            override fun sendEvent(eventName: String, parametersBuilder: MutableMap<String, Any>.() -> Unit) = Unit
        },
        sessionRecorder = PracticeSessionRecorder.NoOp,
        getLetterItemDataUseCase = object : GetLetterPracticeQueueItemDataUseCase {
            override suspend fun invoke(descriptor: LetterPracticeQueueItemDescriptor, coroutineScope: CoroutineScope) =
                LetterPracticeItemData.KanjiWritingData(
                    character = descriptor.character,
                    strokes = emptyList(),
                    examples = NoExamples,
                    radicals = emptyList(),
                    on = listOf("ニチ"),
                    kun = listOf("ひ"),
                    meanings = listOf("day"),
                    variants = null
                )
        },
        vocabItemDataLoader = VocabPracticeItemDataLoader(
            flashcard = object : GetVocabPracticeFlashcardDataUseCase {
                override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor.Flashcard) = flashcardData()
            },
            reading = object : GetVocabPracticeReadingDataUseCase {
                override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker) =
                    twoPartReadingData()
            },
            writing = object : GetVocabPracticeWritingDataUseCase {
                override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor.Writing) = error("Not used")
            },
            quiz = object : GetVocabPracticeQuizDataUseCase {
                override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor) = error("Not used")
            }
        ),
        getVocabSummaryItemUseCase = DefaultGetVocabPracticeSummaryItemUseCase()
    )

    private val kanjiWriting = MixedReviewQueueItemDescriptor.Letter(
        mode = MixedReviewMode.KanjiWrite,
        descriptor = LetterPracticeQueueItemDescriptor.Writing(
            character = "日",
            deckId = 3,
            romajiReading = false,
            layoutConfiguration = LetterPracticeLayoutConfiguration.WritingLayoutConfiguration(
                noTranslationsLayout = false,
                radicalsHighlight = mutableStateOf(false),
                kanaAutoPlay = mutableStateOf(false),
                leftHandedMode = false
            ),
            inputMode = WritingPracticeInputMode.Stroke,
            evaluator = DefaultKanjiStrokeEvaluator(),
            shouldStudy = false
        )
    )

    private val wordReading = MixedReviewQueueItemDescriptor.Vocab(
        mode = MixedReviewMode.WordReading,
        descriptor = VocabPracticeQueueItemDescriptor.ReadingPicker(cardId = 5, deckId = 7, showMeaning = true)
    )

    private val wordFlashcard = MixedReviewQueueItemDescriptor.Vocab(
        mode = MixedReviewMode.WordFlashcard,
        descriptor = VocabPracticeQueueItemDescriptor.Flashcard(cardId = 6, deckId = 8)
    )

    init {
        ensureTestKoinStarted()
        // All due: last reviewed 5 days ago on a 4-day interval
        val lastReview = (start - (5 * 24).hours).toEpochMilliseconds()
        val interval = (4 * 24).hours.inWholeMilliseconds
        listOf("'日', 0", "'日', 1", "'5', 11", "'6', 10").forEach { keyAndType ->
            fixture.driver.execAll(
                """
                INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
                VALUES ($keyAndType, 2, 4.0, 5.0, 0, 3, $lastReview, $interval);
                """
            )
        }
    }

    private fun cardRow(key: String, type: Long): String = fixture.driver.queryList(
        "SELECT status, stability, difficulty, lapses, repeats, last_review, interval FROM fsrs_card WHERE key = '$key' AND practice_type = $type;"
    ) { cursor -> (0..6).joinToString { cursor.getString(it).toString() } }.single()

    private suspend fun review(
        predicate: (MixedReviewQueueState.Review) -> Boolean = { true }
    ): MixedReviewQueueState.Review = withTimeout(5_000) {
        queue.state.first { it is MixedReviewQueueState.Review && predicate(it) } as MixedReviewQueueState.Review
    }

    private val MixedReviewQueueState.Review.answers: PracticeAnswers
        get() = when (val card = card) {
            is MixedReviewCardQueueState.Letter -> card.state.answers
            is MixedReviewCardQueueState.Vocab -> card.state.answers
        }

    private val MixedReviewQueueState.Review.key: String
        get() = when (val card = card) {
            is MixedReviewCardQueueState.Letter -> card.state.descriptor.character
            is MixedReviewCardQueueState.Vocab -> card.state.state.asImmutable.vocabReference.kanjiReading.orEmpty()
        }

    private suspend fun grade(pick: PracticeAnswers.() -> PracticeAnswer) {
        val before = fixture.historyCount()
        delay(520) // the queue ignores answers within 500ms of the last one
        queue.submitAnswer(review().answers.pick())
        fixture.waitUntil { fixture.historyCount() == before + 1 }
    }

    @Test
    fun eachAnswerUpdatesOnlyThatCardInItsOwnPracticeType() = runBlocking {
        val readingCardBefore = cardRow("日", 1)
        val writingCardBefore = cardRow("日", 0)
        queue.initialize(listOf(kanjiWriting, wordReading, wordFlashcard))

        val first = review()
        assertEquals(MixedReviewMode.KanjiWrite, first.mode)
        assertIs<MixedReviewCardQueueState.Letter>(first.card)
        grade { good }

        assertNotEquals(writingCardBefore, cardRow("日", 0))
        // The item's other due card is neither reviewed nor rescheduled
        assertEquals(readingCardBefore, cardRow("日", 1))
        assertEquals(
            listOf("日|0|3|mixed"),
            fixture.driver.queryList("SELECT key, practice_type, deck_id, session_kind FROM review_history;") {
                "${it.getString(0)}|${it.getLong(1)}|${it.getLong(2)}|${it.getString(3)}"
            }
        )

        val wordBefore = cardRow("6", 10)
        assertEquals(MixedReviewMode.WordReading, review().mode)
        grade { good }
        assertEquals(wordBefore, cardRow("6", 10))
        assertEquals(1L, fixture.driver.queryLong("SELECT COUNT(*) FROM review_history WHERE key = '5' AND practice_type = 11 AND deck_id = 7;"))
    }

    @Test
    fun aCardAnsweredAgainComesBackInTheSameMode() = runBlocking {
        queue.initialize(listOf(kanjiWriting, wordReading, wordFlashcard))

        grade { again }
        assertEquals(MixedReviewMode.WordReading, review().mode)
        grade { good }
        assertEquals(MixedReviewMode.WordFlashcard, review().mode)
        fixture.timeUtils.instant = start + 1.hours
        grade { good }

        val repeat = review()
        assertEquals(MixedReviewMode.KanjiWrite, repeat.mode)
        assertEquals("日", repeat.key)
        val letter = assertIs<MixedReviewCardQueueState.Letter>(repeat.card)
        assertEquals(1, letter.state.currentItemRepeat)
    }

    @Test
    fun undoFromAWordCardBringsBackTheKanjiWritingCardAsItWas() = runBlocking {
        val writingCardBefore = cardRow("日", 0)
        queue.initialize(listOf(kanjiWriting, wordReading, wordFlashcard))

        val shown = review()
        grade { good }
        assertIs<MixedReviewCardQueueState.Vocab>(review().card)

        queue.undo()
        val back = review { it.mode == MixedReviewMode.KanjiWrite }
        val letter = assertIs<MixedReviewCardQueueState.Letter>(back.card)
        assertEquals("日", letter.state.descriptor.character)
        assertEquals(0, letter.state.currentItemRepeat)
        assertEquals(shown.answers, back.answers)
        fixture.waitUntil { fixture.historyCount() == 0L }
        assertEquals(writingCardBefore, cardRow("日", 0))

        // And grading it again goes on to the word card, as before
        grade { good }
        assertEquals(MixedReviewMode.WordReading, review().mode)
    }

}

private object NoExamples : Paginateable<LetterPracticeExampleWord> {
    override val total: Int = 0
    override val list = MutableStateFlow(emptyList<LetterPracticeExampleWord>())
    override val canLoadMore = MutableStateFlow(false)
    override fun loadMore() = Unit
}

private fun flashcardData() = VocabPracticeItemData.Flashcard(
    reading = FuriganaString(listOf(FuriganaStringCompound("飯", "めし"))),
    hiddenReading = FuriganaString(listOf(FuriganaStringCompound("飯"))),
    meaning = "meal",
    exampleSentence = null,
    speechText = "めし",
    kanji = emptyList(),
    front = VocabCardSide.FlashcardFront.default,
    back = VocabCardSide.FlashcardBack.default,
    vocabReference = InfoScreenData.Vocab(null, "飯", "めし")
)
