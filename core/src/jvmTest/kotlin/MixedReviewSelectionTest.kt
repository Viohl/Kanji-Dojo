import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidateLoader
import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidates
import ua.syt0r.kanji.core.mixed_review.MixedReviewCard
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.mixed_review.countMixedReviewItems
import ua.syt0r.kanji.core.mixed_review.selectMixedReviewCards
import ua.syt0r.kanji.core.srs.DailyLeftover
import ua.syt0r.kanji.core.srs.DailyLimitConfiguration
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.LetterSrsDeck
import ua.syt0r.kanji.core.srs.LetterSrsDecksData
import ua.syt0r.kanji.core.srs.LetterSrsManager
import ua.syt0r.kanji.core.srs.PracticeType
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsDailyProgress
import ua.syt0r.kanji.core.srs.SrsDecksData
import ua.syt0r.kanji.core.srs.SrsDeckProgress
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.VocabSrsDeck
import ua.syt0r.kanji.core.srs.VocabSrsDecksData
import ua.syt0r.kanji.core.srs.VocabSrsManager
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

private val now = Instant.parse("2026-12-09T10:00:00Z")

/** A card with [interval], last reviewed so that it is [overdueBy] past its due time. */
internal fun mixedCard(
    interval: Duration,
    overdueBy: Duration,
    stability: Double = interval.inWholeDays.toDouble().coerceAtLeast(1.0)
) = SrsCard(
    FsrsCard(
        status = FsrsCardStatus.Review,
        params = FsrsCardParams.Existing(
            difficulty = 5.0,
            stability = stability,
            reviewTime = now - interval - overdueBy
        ),
        interval = interval,
        lapses = 0,
        repeats = 3
    )
)

class MixedReviewSelectionTest {

    private fun candidates(vararg cards: MixedReviewCard) = MixedReviewCandidates(
        cards = cards.toList(),
        letterDueLeft = null,
        vocabDueLeft = null
    )

    @Test
    fun anItemWithTwoDueModesAppearsOnceInTheMoreOverdueMode() {
        // 日 writing: 2 days late on a 10-day interval (0.2); reading: 2 days late on 4 days (0.5)
        val writing = MixedReviewCard("日", MixedReviewMode.KanjiWrite, 1, mixedCard(10.days, 2.days))
        val reading = MixedReviewCard("日", MixedReviewMode.KanjiRead, 1, mixedCard(4.days, 2.days))
        val word = MixedReviewCard("7", MixedReviewMode.WordReading, 2, mixedCard(10.days, 1.days))

        val chosen = selectMixedReviewCards(candidates(writing, reading, word), now, size = 20)

        assertEquals(listOf(reading, word), chosen)
        // The writing card is not part of the session at all, so nothing reviews or reschedules it
        assertTrue(chosen.none { it.srsCardKey == writing.srsCardKey })
    }

    @Test
    fun aKanjiAndAWordWithThatKanjiAreDifferentItems() {
        val kanji = MixedReviewCard("日", MixedReviewMode.KanjiRead, 1, mixedCard(4.days, 1.days))
        val word = MixedReviewCard("日", MixedReviewMode.WordReading, 2, mixedCard(4.days, 2.days))
        assertEquals(2, selectMixedReviewCards(candidates(kanji, word), now, size = 20).size)
    }

    @Test
    fun aTieGoesToTheLowerRetrievabilityThenTheLowerPracticeType() {
        // Same ratio (0.5), but the flashcard's lower stability makes it less likely to be recalled
        val flashcard = MixedReviewCard("3", MixedReviewMode.WordFlashcard, 1, mixedCard(4.days, 2.days, stability = 2.0))
        val writing = MixedReviewCard("3", MixedReviewMode.WordWrite, 1, mixedCard(4.days, 2.days, stability = 20.0))
        assertEquals(
            listOf(flashcard),
            selectMixedReviewCards(candidates(writing, flashcard), now, size = 20)
        )

        val reading = MixedReviewCard("4", MixedReviewMode.WordReading, 1, mixedCard(4.days, 2.days))
        val writing2 = MixedReviewCard("4", MixedReviewMode.WordWrite, 1, mixedCard(4.days, 2.days))
        assertEquals(
            listOf(reading),
            selectMixedReviewCards(candidates(writing2, reading), now, size = 20)
        )
    }

    @Test
    fun theSizeCapTakesTheMostOverdue() {
        val cards = (1..10).map { n ->
            // n days late on a 10-day interval
            MixedReviewCard("$n", MixedReviewMode.WordReading, 1, mixedCard(10.days, n.days))
        }
        val chosen = selectMixedReviewCards(candidates(*cards.shuffled().toTypedArray()), now, size = 3)
        assertEquals(listOf("10", "9", "8"), chosen.map { it.itemKey })
    }

    @Test
    fun fewerDueThanTheSizeTakesThemAll() {
        val cards = (1..4).map { MixedReviewCard("$it", MixedReviewMode.KanjiRead, 1, mixedCard(5.days, it.days)) }
        assertEquals(4, selectMixedReviewCards(candidates(*cards.toTypedArray()), now, size = 20).size)
    }

    @Test
    fun theDailyLimitsCapLetterAndWordCardsSeparately() {
        val letters = (1..5).map { MixedReviewCard("L$it", MixedReviewMode.KanjiRead, 1, mixedCard(5.days, it.days)) }
        val words = (1..5).map { MixedReviewCard("$it", MixedReviewMode.WordReading, 2, mixedCard(5.days, it.days)) }
        val limited = MixedReviewCandidates(letters + words, letterDueLeft = 2, vocabDueLeft = 0)

        val chosen = selectMixedReviewCards(limited, now, size = 20)
        assertEquals(listOf("L5", "L4"), chosen.map { it.itemKey })
        assertEquals(2, countMixedReviewItems(limited))
    }

    @Test
    fun nothingDueGivesAnEmptyQueue() {
        assertEquals(emptyList(), selectMixedReviewCards(candidates(), now, size = 20))
        assertEquals(0, countMixedReviewItems(candidates()))
    }

    @Test
    fun anItemWhoseMostOverdueModeIsUntickedComesUpInItsNextMostOverdueTickedMode() {
        val writing = MixedReviewCard("日", MixedReviewMode.KanjiWrite, 1, mixedCard(10.days, 2.days))
        val reading = MixedReviewCard("日", MixedReviewMode.KanjiRead, 1, mixedCard(4.days, 2.days))

        val chosen = selectMixedReviewCards(
            candidates(writing, reading), now, size = 20, modes = setOf(MixedReviewMode.KanjiWrite)
        )

        assertEquals(listOf(writing), chosen)
    }

    @Test
    fun anItemDueOnlyInUntickedTypesIsLeftOutAndNotCounted() {
        val reading = MixedReviewCard("日", MixedReviewMode.KanjiRead, 1, mixedCard(4.days, 2.days))
        val word = MixedReviewCard("7", MixedReviewMode.WordReading, 2, mixedCard(10.days, 1.days))
        val modes = setOf(MixedReviewMode.WordReading)

        assertEquals(listOf(word), selectMixedReviewCards(candidates(reading, word), now, 20, modes))
        assertEquals(1, countMixedReviewItems(candidates(reading, word), modes))
        assertEquals(
            emptyList(),
            selectMixedReviewCards(candidates(reading), now, 20, setOf(MixedReviewMode.WordWrite))
        )
        assertEquals(0, countMixedReviewItems(candidates(reading), emptySet()))
    }

    @Test
    fun theCountTakesEachItemOnce() {
        val writing = MixedReviewCard("日", MixedReviewMode.KanjiWrite, 1, mixedCard(10.days, 2.days))
        val reading = MixedReviewCard("日", MixedReviewMode.KanjiRead, 1, mixedCard(4.days, 2.days))
        assertEquals(1, countMixedReviewItems(candidates(writing, reading)))
    }

    @Test
    fun practiceTypesOutsideTheFiveNeverAppear() = runBlocking {
        val due = mixedCard(5.days, 1.days)
        val vocabTypes = VocabPracticeType.entries
        val cards = mutableMapOf<SrsCardKey, SrsCard>()
        LetterPracticeType.entries.forEach { cards[it.toSrsKey("日")] = due }
        vocabTypes.forEach { cards[it.toSrsKey(5)] = due }

        val loader = MixedReviewCandidateLoader(
            letterSrsManager = FakeLetterSrsManager(
                decksData(LetterPracticeType.entries) { id, types ->
                    LetterSrsDeck(id, "L", 0, listOf("日"), null, types.associateWith { dueProgress("日") })
                }
            ),
            vocabSrsManager = FakeVocabSrsManager(
                decksData(vocabTypes) { id, types ->
                    VocabSrsDeck(id, "V", 0, listOf(5L), null, types.associateWith { dueProgress(5L) })
                }
            ),
            srsCardRepository = FakeSrsCardRepository(cards)
        )

        val loaded = loader.load()
        val types = loaded.cards.map { it.mode.practiceTypeValue }.toSet()
        assertEquals(setOf(0L, 1L, 10L, 11L, 12L), types)
        // Meaning quiz (13) and reverse quiz (14) are left out, from the session as from the count
        assertTrue(MixedReviewMode.of(13) == null && MixedReviewMode.of(14) == null && MixedReviewMode.of(20) == null)
        assertEquals(2, countMixedReviewItems(loaded))
    }

    @Test
    fun aCardInSeveralLetterDecksIsLoggedToTheLastOneLikeTheDailyReview() = runBlocking {
        val card = mixedCard(5.days, 1.days)
        val loader = MixedReviewCandidateLoader(
            letterSrsManager = FakeLetterSrsManager(
                SrsDecksData(
                    decks = listOf(3L, 1L).map { id ->
                        LetterSrsDeck(id, "L", 0, listOf("日"), null,
                            LetterPracticeType.entries.associateWith { dueProgress("日") })
                    },
                    dailyLimitEnabled = false,
                    dailyLimitConfiguration = DailyLimitConfiguration(),
                    dailyProgress = progress(LetterPracticeType.entries),
                    uniqueCardsCount = 1
                )
            ),
            vocabSrsManager = FakeVocabSrsManager(decksData(VocabPracticeType.entries) { _, _ -> null }),
            srsCardRepository = FakeSrsCardRepository(mapOf(LetterPracticeType.Reading.toSrsKey("日") to card))
        )
        assertEquals(listOf(1L), loader.load().cards.map { it.deckId })
    }

}

private fun <T> dueProgress(item: T) = SrsDeckProgress(
    itemsData = emptyMap(),
    done = emptyList(),
    due = listOf(item),
    new = emptyList(),
    dailyNew = emptyList(),
    dailyDue = listOf(item)
)

private fun <P : PracticeType> progress(types: List<P>) = SrsDailyProgress(
    newReviewed = 0,
    dueReviewed = 0,
    leftoversByPracticeTypeMap = types.associateWith { DailyLeftover(new = 0, due = 100) },
    totalLeftover = DailyLeftover(new = 0, due = 100)
)

private fun <D, P : PracticeType> decksData(types: List<P>, deck: (Long, List<P>) -> D?) = SrsDecksData(
    decks = listOfNotNull(deck(1L, types)),
    dailyLimitEnabled = false,
    dailyLimitConfiguration = DailyLimitConfiguration(),
    dailyProgress = progress(types),
    uniqueCardsCount = 1
)

private class FakeLetterSrsManager(private val data: LetterSrsDecksData) : LetterSrsManager {
    override val dataChangeFlow: SharedFlow<Unit> = MutableSharedFlow()
    override suspend fun getDecks() = data
    override suspend fun refreshIfDayChanged() = Unit
    override suspend fun getDeck(deckId: Long) = data.decks.first { it.id == deckId }
}

private class FakeVocabSrsManager(private val data: VocabSrsDecksData) : VocabSrsManager {
    override val dataChangeFlow: SharedFlow<Unit> = MutableSharedFlow()
    override suspend fun getDecks() = data
    override suspend fun refreshIfDayChanged() = Unit
    override suspend fun getDeck(deckId: Long) = data.decks.first { it.id == deckId }
}

private class FakeSrsCardRepository(private val cards: Map<SrsCardKey, SrsCard>) : SrsCardRepository {
    override val changesFlow: SharedFlow<Unit> = MutableSharedFlow()
    override suspend fun get(key: SrsCardKey) = cards[key]
    override suspend fun getAll() = cards
    override suspend fun update(key: SrsCardKey, card: SrsCard) = error("Not used")
    override suspend fun undoReview(key: SrsCardKey, previousCard: SrsCard, reviewTimestamp: Instant) =
        error("Not used")
}
