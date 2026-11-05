import ua.syt0r.kanji.core.japanese.diffTypedReading
import ua.syt0r.kanji.core.japanese.isTypedReadingCorrect
import ua.syt0r.kanji.core.japanese.normalizeTypedReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TypedReadingAnswerTest {

    @Test
    fun normalisation() {
        assertEquals("しつ", normalizeTypedReading("  しつ　"))
        assertEquals("しつ", normalizeTypedReading("シツ"))
        assertEquals("がっこう", normalizeTypedReading("ｶﾞｯｺｳ"))
        assertEquals("ぱん", normalizeTypedReading("ﾊﾟﾝ"))
        assertEquals("abc1", normalizeTypedReading("ａｂｃ１"))
    }

    @Test
    fun comparisonIsOtherwiseExact() {
        assertTrue(isTypedReadingCorrect("シツ", "しつ"))
        assertFalse(isTypedReadingCorrect("しち", "しつ"))
        assertFalse(isTypedReadingCorrect("しつう", "しつ"))
        assertFalse(isTypedReadingCorrect("じつ", "しつ"))
        assertFalse(isTypedReadingCorrect("shitsu", "しつ"))
    }

    private fun List<ua.syt0r.kanji.core.japanese.ReadingDiffCharacter>.shown() =
        joinToString("") { if (it.differs) "[${it.character}]" else "${it.character}" }

    @Test
    fun differingCharactersAreMarked() {
        val substituted = diffTypedReading("しち", "しつ")
        assertEquals("し[ち]", substituted.typed.shown())
        assertEquals("し[つ]", substituted.correct.shown())

        val missing = diffTypedReading("こ", "こう")
        assertEquals("こ", missing.typed.shown())
        assertEquals("こ[う]", missing.correct.shown())

        val extra = diffTypedReading("こうう", "こう")
        assertEquals("こう[う]", extra.typed.shown())
        assertEquals("こう", extra.correct.shown())

        val same = diffTypedReading("シツ", "しつ")
        assertTrue(same.typed.none { it.differs } && same.correct.none { it.differs })

        val different = diffTypedReading("あ", "か")
        assertEquals("[あ]", different.typed.shown())
        assertEquals("[か]", different.correct.shown())
    }

}
