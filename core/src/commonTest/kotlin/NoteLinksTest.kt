import ua.syt0r.kanji.core.notes.NoteSegment.Kanji
import ua.syt0r.kanji.core.notes.NoteSegment.Plain
import ua.syt0r.kanji.core.notes.NoteSegment.WordLink
import ua.syt0r.kanji.core.notes.parseNoteSegments
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteLinksTest {

    @Test
    fun plainTextStaysAsItIs() {
        assertEquals(listOf(Plain("just text, かな and カナ")), parseNoteSegments("just text, かな and カナ"))
        assertEquals(emptyList(), parseNoteSegments(""))
    }

    @Test
    fun everyKanjiIsItsOwnLink() {
        assertEquals(
            listOf(Plain("see "), Kanji("味"), Kanji("見"), Plain("る!")),
            parseNoteSegments("see 味見る!")
        )
    }

    @Test
    fun wordLinkLosesItsBracketsAndItsKanjiAreNotSeparateLinks() {
        assertEquals(
            listOf(Plain("as in "), WordLink("飲む"), Plain(", or "), Kanji("飲"), Plain(" itself")),
            parseNoteSegments("as in [[飲む]], or 飲 itself")
        )
    }

    @Test
    fun severalAndKanaLinks() {
        assertEquals(
            listOf(WordLink("おいしい"), Plain(" "), WordLink("美味しい")),
            parseNoteSegments("[[おいしい]] [[美味しい]]")
        )
    }

    @Test
    fun rarerKanjiAreLinksToo() {
        assertEquals(
            listOf(Kanji("\uD842\uDF9F"), Plain("る "), Kanji("㐂"), Plain(" \uD83D\uDE00")),
            parseNoteSegments("\uD842\uDF9Fる 㐂 \uD83D\uDE00")
        )
    }

    @Test
    fun brokenBracketsStayLiteral() {
        assertEquals(listOf(Plain("[[open")), parseNoteSegments("[[open"))
        assertEquals(listOf(Plain("closed]]")), parseNoteSegments("closed]]"))
        assertEquals(listOf(Plain("[[]]")), parseNoteSegments("[[]]"))
        assertEquals(listOf(Plain("[[  ]]")), parseNoteSegments("[[  ]]"))
        assertEquals(listOf(Plain("[[two\nlines]]")), parseNoteSegments("[[two\nlines]]"))
    }

}
