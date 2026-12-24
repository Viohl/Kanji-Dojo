import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.japanese.parseWordSearchQuery
import ua.syt0r.kanji.core.japanese.searchHighlight
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.SearchScreenContract
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SearchHighlightTest {

    /** 食べ物 as a result: 食(た)べ物(もの), then its meaning. */
    private val food = FuriganaString(
        listOf(
            FuriganaStringCompound("食", "た"),
            FuriganaStringCompound("べ", null),
            FuriganaStringCompound("物", "もの"),
            FuriganaStringCompound(" - food, treat to eat", null)
        )
    )
    private val text = food.compounds.joinToString("") { it.text }

    private fun highlighted(input: String): String? =
        food.searchHighlight(parseWordSearchQuery(input))?.let { text.substring(it) }

    @Test
    fun writtenTextIsHighlighted() {
        assertEquals("食べ", highlighted("食べ"))
        assertEquals("物", highlighted("物"))
    }

    @Test
    fun aReadingHighlightsTheKanjiReadThatWay() {
        assertEquals("食べ", highlighted("たべ"))
        assertEquals("べ物", highlighted("ベモ"))
        assertEquals("食べ物", highlighted("tabemono"))
    }

    @Test
    fun aMeaningIsHighlightedFromTheStartOfAWord() {
        assertEquals("food", highlighted("Food"))
        // Not the end of "treat"
        assertEquals(text.length - 3, food.searchHighlight(parseWordSearchQuery("eat"))?.first)
    }

    @Test
    fun nothingSeenIsNotHighlighted() {
        assertNull(highlighted("drink"))
        assertNull(highlighted("飲"))
    }

    @Test
    fun aRepeatedSearchMovesToTheTopOfTheHistory() {
        val history = SearchScreenContract.withSearched(listOf("水", "eat"), " eat ")
        assertEquals(listOf("eat", "水"), history)
        assertEquals(history, SearchScreenContract.withSearched(history, "  "))
        val many = (1..30).fold(emptyList<String>()) { it, n -> SearchScreenContract.withSearched(it, "$n") }
        assertEquals(SearchScreenContract.HistorySize, many.size)
        assertEquals("30", many.first())
    }

}
