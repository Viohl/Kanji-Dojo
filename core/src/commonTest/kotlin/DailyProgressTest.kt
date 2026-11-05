import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.srs.DeckLimit
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.PracticeLimit
import ua.syt0r.kanji.core.srs.SrsCardData
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsDeckData
import ua.syt0r.kanji.core.srs.SrsDeckProgress
import ua.syt0r.kanji.core.srs.SrsItemStatus
import ua.syt0r.kanji.core.srs.calculateDailyProgress
import kotlin.test.Test
import kotlin.test.assertEquals

class DailyProgressTest {

    private class FakeDeck(
        override val progressMap: Map<LetterPracticeType, SrsDeckProgress<String>>
    ) : SrsDeckData<LetterPracticeType, String> {
        override val id = 1L
        override val title = "deck"
        override val position = 0
        override val items: List<String> = emptyList()
        override val lastReview: Instant? = null
    }

    private fun progress(dailyNew: Int) = SrsDeckProgress(
        itemsData = emptyMap<String, SrsCardData>(),
        done = emptyList(),
        due = emptyList(),
        new = emptyList(),
        dailyNew = List(dailyNew) { "n$it" },
        dailyDue = emptyList()
    )

    private fun reviewed(type: LetterPracticeType, count: Int): Map<SrsCardKey, SrsCardData> =
        (0 until count).associate {
            val key = SrsCardKey("r$it", type.srsPracticeType.value)
            key to SrsCardData(
                key = key, card = null, status = SrsItemStatus.Done, lapses = 0, repeats = 1,
                firstReview = null, firstReviewSrsDate = null, lastReview = null,
                lastReviewSrsDate = null, expectedReviewDate = null
            )
        }

    private fun calculate(
        limit: DeckLimit,
        writingNewLeft: Int,
        readingNewLeft: Int,
        newDone: Map<SrsCardKey, SrsCardData>
    ) = calculateDailyProgress(
        practiceTypes = LetterPracticeType.entries,
        newCardsReviewedToday = newDone,
        dueCardsReviewedToday = emptyMap(),
        decks = listOf(
            FakeDeck(
                mapOf(
                    LetterPracticeType.Writing to progress(writingNewLeft),
                    LetterPracticeType.Reading to progress(readingNewLeft)
                )
            )
        ),
        deckLimit = limit
    )

    @Test
    fun combinedLimitIsSharedBetweenPracticeTypes() {
        // 3 of 4 new cards were done in writing, so reading must not offer a fresh allowance of 4
        val done = reviewed(LetterPracticeType.Writing, 3)
        val limit = DeckLimit.Combined(PracticeLimit(new = 4, due = 60), newDone = 3, dueDone = 0)
        val result = calculate(limit, writingNewLeft = 1, readingNewLeft = 1, newDone = done)

        assertEquals(1, result.leftoversByPracticeTypeMap.getValue(LetterPracticeType.Reading).new)
        assertEquals(1, result.totalLeftover.new)
    }

    @Test
    fun raisingTheLimitAfterReachingItShowsOnlyTheExtraCards() {
        val done = reviewed(LetterPracticeType.Writing, 4)
        // Limit raised from 4 to 10: six more are allowed, with plenty of new cards available
        val limit = DeckLimit.Combined(PracticeLimit(new = 10, due = 60), newDone = 4, dueDone = 0)
        val result = calculate(limit, writingNewLeft = 6, readingNewLeft = 6, newDone = done)

        assertEquals(6, result.leftoversByPracticeTypeMap.getValue(LetterPracticeType.Writing).new)
        assertEquals(6, result.leftoversByPracticeTypeMap.getValue(LetterPracticeType.Reading).new)
        assertEquals(6, result.totalLeftover.new)
    }

    @Test
    fun limitReachedLeavesNothing() {
        val done = reviewed(LetterPracticeType.Writing, 4)
        val limit = DeckLimit.Combined(PracticeLimit(new = 4, due = 60), newDone = 4, dueDone = 0)
        val result = calculate(limit, writingNewLeft = 0, readingNewLeft = 0, newDone = done)

        assertEquals(0, result.totalLeftover.new)
    }

    @Test
    fun separateLimitsAreCountedPerPracticeType() {
        val done = reviewed(LetterPracticeType.Writing, 4)
        val limit = DeckLimit.Separate(
            LetterPracticeType.entries.associateWith { PracticeLimit(new = 4, due = 60) }
        )
        val result = calculate(limit, writingNewLeft = 0, readingNewLeft = 4, newDone = done)

        assertEquals(0, result.leftoversByPracticeTypeMap.getValue(LetterPracticeType.Writing).new)
        assertEquals(4, result.leftoversByPracticeTypeMap.getValue(LetterPracticeType.Reading).new)
        assertEquals(4, result.totalLeftover.new)
    }
}
