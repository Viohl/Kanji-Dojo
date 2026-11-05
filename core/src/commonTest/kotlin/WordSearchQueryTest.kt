import ua.syt0r.kanji.core.japanese.WordSearchQuery
import ua.syt0r.kanji.core.japanese.hiraganaToKatakanaText
import ua.syt0r.kanji.core.japanese.parseWordSearchQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordSearchQueryTest {

    @Test
    fun emptyInputSearchesForNothing() {
        assertTrue(parseWordSearchQuery("").isEmpty)
        assertTrue(parseWordSearchQuery("   ").isEmpty)
    }

    @Test
    fun romajiIsSearchedAsKanaAndAsEnglish() {
        assertEquals(WordSearchQuery("dou", "どう", "dou", false), parseWordSearchQuery("dou"))
        assertEquals(WordSearchQuery("gakkou", "がっこう", "gakkou", false), parseWordSearchQuery("gakkou"))
        assertEquals("ご", parseWordSearchQuery("go").kana)
        assertEquals("go", parseWordSearchQuery("go").meaning)
        assertEquals("かんじ", parseWordSearchQuery("Kanji").kana)
    }

    @Test
    fun romajiThatIsNotAllKanaIsOnlyEnglish() {
        val query = parseWordSearchQuery("water")
        assertEquals("", query.kana)
        assertEquals("water", query.meaning)
        assertEquals("", parseWordSearchQuery("l").kana)
    }

    @Test
    fun englishPhrasesKeepTheirSpaces() {
        val query = parseWordSearchQuery("  to   eat ")
        assertEquals("to eat", query.meaning)
        assertEquals("to eat", query.written)
    }

    @Test
    fun kanaIsReadAsHiraganaWhateverTheScript() {
        assertEquals("どう", parseWordSearchQuery("どう").kana)
        assertEquals("こーひー", parseWordSearchQuery("コーヒー").kana)
        assertEquals("コーヒー", parseWordSearchQuery("コーヒー").written)
        assertEquals("", parseWordSearchQuery("どう").meaning)
        assertEquals("ドウ", "どう".hiraganaToKatakanaText())
    }

    @Test
    fun kanjiIsFoundInsideWordsToo() {
        val query = parseWordSearchQuery("学")
        assertTrue(query.containedInWritten)
        assertEquals("", query.kana)
        assertEquals("", query.meaning)
        assertEquals(false, parseWordSearchQuery("がく").containedInWritten)
    }

    @Test
    fun mixedTextIsOnlyLookedUpAsWritten() {
        val query = parseWordSearchQuery("食べる")
        assertEquals("食べる", query.written)
        assertEquals("", query.kana)
        assertEquals("", query.meaning)
    }
}
