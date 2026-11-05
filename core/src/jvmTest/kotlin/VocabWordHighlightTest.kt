import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.findWordRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VocabWordHighlightTest {

    @Test
    fun exactFormIsMarked() {
        assertEquals(0..0, findWordRange("橋を渡る。", listOf("橋", "はし")))
    }

    @Test
    fun kanaFormIsTriedWhenKanjiFormIsAbsent() {
        assertEquals(3..5, findWordRange("これはごはんです。", listOf("御飯", "ごはん")))
    }

    @Test
    fun changedEndingMatchesTheStem() {
        // 食べる appears as 食べた
        assertEquals(2..3, findWordRange("昨日食べた。", listOf("食べる", "たべる")))
    }

    @Test
    fun shortWordsAreNotShortenedToASingleCharacter() {
        assertNull(findWordRange("あした", listOf("ある")))
    }

    @Test
    fun missingWordMarksNothing() {
        assertNull(findWordRange("犬が走る。", listOf("猫", "ねこ")))
    }

}

class VocabWordHighlightShortKanaTest {
    @Test
    fun aShortKanaFormIsNotMatchedAgainstUnrelatedText() {
        assertNull(findWordRange("犬がいる。", listOf("意", "い")))
    }
}
