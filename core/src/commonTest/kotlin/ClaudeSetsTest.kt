import ua.syt0r.kanji.core.claude_sets.ClaudePracticeSetItem
import ua.syt0r.kanji.core.claude_sets.ClaudeSetsFileFormat
import ua.syt0r.kanji.core.claude_sets.matchPracticeSetItems
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClaudeSetsTest {

    private fun card(id: Long, deck: Long, wordId: Long?, kanji: String?, kana: String) =
        SavedVocabCard(id, deck, VocabCardData(kanji, kana, null, wordId))

    private val cards = listOf(
        card(1, 10, 1169870, "飲む", "のむ"),
        card(2, 11, 1169870, "飲む", "のむ"),
        card(3, 10, null, null, "ごはん"),
        card(4, 10, 5, "見る", "みる")
    )
    private val letterDecks = listOf(7L to setOf("後", "味"), 8L to setOf("後"))

    @Test
    fun wordMatchesEveryCardWithTheWordInAnyDeck() {
        val result = matchPracticeSetItems(
            listOf(ClaudePracticeSetItem("word", "1169870", 11)), cards, letterDecks
        )
        assertEquals(listOf(1L, 2L), result.cards.map { it.cardId })
        assertEquals(1, result.matchedItemCount)
        assertEquals(0, result.skippedItemCount)
    }

    @Test
    fun wordWithoutIdMatchesByKanjiAndKana() {
        val result = matchPracticeSetItems(
            listOf(ClaudePracticeSetItem("word", "|ごはん", 10)), cards, letterDecks
        )
        assertEquals(listOf(3L), result.cards.map { it.cardId })
    }

    @Test
    fun letterMatchesOnceUsingTheFirstDeck() {
        val result = matchPracticeSetItems(
            listOf(ClaudePracticeSetItem("letter", "後", 1)), cards, letterDecks
        )
        assertEquals(1, result.cards.size)
        assertEquals(7L, result.cards.single().deckId)
        assertEquals(SrsPracticeType.LetterReading, result.cards.single().practiceType)
    }

    @Test
    fun unmatchedAndMismatchedItemsAreSkippedAndCounted() {
        val result = matchPracticeSetItems(
            listOf(
                ClaudePracticeSetItem("word", "999", 11),
                ClaudePracticeSetItem("word", "5", 1), // letter practice type for a word
                ClaudePracticeSetItem("letter", "猫", 0),
                ClaudePracticeSetItem("other", "x", 0),
                ClaudePracticeSetItem("word", "5", 12)
            ), cards, letterDecks
        )
        assertEquals(listOf(4L), result.cards.map { it.cardId })
        assertEquals(1, result.matchedItemCount)
        assertEquals(4, result.skippedItemCount)
    }

    @Test
    fun parsesTheContractExample() {
        val file = ClaudeSetsFileFormat.parse(
            """{"version":1,"generated_at":"x","unknown":1,
            "practice_sets":[{"id":"leeches","title":"Leeches","items":[{"type":"word","key":"1","practice_type":11}]}],
            "suggestions":[{"id":"a","title":"A","words":[{"key":"1259290","written":"見る","kana":"みる","meaning":"to see"}]}]}"""
        ).getOrThrow()
        assertEquals("leeches", file.practiceSets.single().id)
        assertEquals("見る", file.suggestions.single().words.single().written)
    }

    @Test
    fun rejectsBadFiles() {
        assertTrue(ClaudeSetsFileFormat.parse("nope").isFailure)
        assertTrue(ClaudeSetsFileFormat.parse("""{"version":2}""").isFailure)
        assertTrue(ClaudeSetsFileFormat.parse("""{"version":1,"practice_sets":[{"id":"","title":"t"}]}""").isFailure)
    }
}
