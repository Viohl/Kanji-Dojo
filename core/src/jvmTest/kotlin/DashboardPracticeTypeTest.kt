import ua.syt0r.kanji.core.claude_sets.ClaudePracticeSetItem
import ua.syt0r.kanji.core.claude_sets.MatchedSetCard
import ua.syt0r.kanji.core.claude_sets.matchPracticeSetItems
import ua.syt0r.kanji.core.srs.RecentlyLearntCard
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui.createPracticeOption
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui.recentlyLearntOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Every practice type, including the quizzes and sentences, must be safe on the home dashboard. */
class DashboardPracticeTypeTest {

    private fun SrsPracticeType.isLetter() = this == SrsPracticeType.LetterWriting || this == SrsPracticeType.LetterReading

    private fun matched(type: SrsPracticeType) =
        if (type.isLetter()) MatchedSetCard(type, cardId = null, letter = "飲", deckId = 1)
        else MatchedSetCard(type, cardId = 7, letter = null, deckId = 1)

    @Test
    fun everyTypeGivesAnOptionExceptSentencesWhichGiveNone() {
        SrsPracticeType.entries.forEach { type ->
            val option = createPracticeOption(type, listOf(matched(type)))
            if (type == SrsPracticeType.SentenceReading) assertNull(option, type.name)
            else assertEquals(1, assertNotNull(option, type.name).count)
        }
    }

    @Test
    fun recentlyLearntBuildsFromEveryTypeAndLeavesSentencesOut() {
        val cards = SrsPracticeType.entries.associateWith { type ->
            listOf(RecentlyLearntCard(if (type.isLetter()) "飲" else "7", 1))
        }
        val options = recentlyLearntOptions(cards)
        assertEquals(SrsPracticeType.entries - SrsPracticeType.SentenceReading, options.map { it.first })
    }

    @Test
    fun claudeSetItemsOfEveryTypeNeverMatchSentencesAndAreCountedAsSkipped() {
        val items = SrsPracticeType.entries.flatMap { type ->
            listOf(
                ClaudePracticeSetItem("word", "7", type.value),
                ClaudePracticeSetItem("letter", "飲", type.value)
            )
        }
        val matches = matchPracticeSetItems(items, vocabCards = emptyList(), letterDecks = listOf(1L to listOf("飲")))
        assertEquals(false, matches.cards.any { it.practiceType == SrsPracticeType.SentenceReading })
        assertEquals(items.size, matches.matchedItemCount + matches.skippedItemCount)
        // Every card that did match can be turned into an option
        matches.cards.groupBy { it.practiceType }.forEach { (type, cards) ->
            assertNotNull(createPracticeOption(type, cards))
        }
    }
}
