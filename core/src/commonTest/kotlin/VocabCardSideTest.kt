import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart.Kana
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart.Meaning
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart.Romaji
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart.Word
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardSide
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.toSavedNames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VocabCardSideTest {

    @Test
    fun everySideStartsWithPartsItOffers() {
        VocabCardSide.entries.forEach {
            assertTrue(it.default.isNotEmpty() && it.choices.containsAll(it.default), "$it")
        }
    }

    @Test
    fun aSavedChoiceComesBack() {
        val chosen = setOf(Romaji, Meaning)
        assertEquals(chosen, VocabCardSide.FlashcardFront.read(chosen.toSavedNames()))
    }

    @Test
    fun beforeTheFirstChoiceTheOldSwitchCounts() {
        assertEquals(setOf(Word), VocabCardSide.FlashcardFront.read(emptySet()))
        assertEquals(setOf(Meaning), VocabCardSide.FlashcardFront.read(emptySet(), initial = setOf(Meaning)))
        assertEquals(setOf(Word), VocabCardSide.FlashcardFront.read(setOf("Word"), initial = setOf(Meaning)))
    }

    @Test
    fun partsASideDoesNotOfferAreDropped() {
        // The answer of a reverse quiz is the word, whatever a restored backup says
        assertEquals(setOf(Kana), VocabCardSide.ReverseQuizQuestion.read(setOf("Word", "Kana", "Nonsense")))
        assertEquals(VocabCardSide.ReverseQuizQuestion.default, VocabCardSide.ReverseQuizQuestion.read(setOf("Word")))
    }

    @Test
    fun theLastPartOfASideStays() {
        val side = VocabCardSide.FlashcardFront
        assertEquals(setOf(Word, Kana), side.toggled(setOf(Word), Kana))
        assertEquals(setOf(Kana), side.toggled(setOf(Word, Kana), Word))
        assertEquals(setOf(Kana), side.toggled(setOf(Kana), Kana))
    }

}
