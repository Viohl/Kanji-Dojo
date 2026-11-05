import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.japanese.placeKanjiReading
import kotlin.test.Test
import kotlin.test.assertEquals

class KanjiReadingPlacementTest {

    private fun furigana(vararg parts: Pair<String, String?>) =
        FuriganaString(parts.map { FuriganaStringCompound(it.first, it.second) })

    @Test
    fun placesReadingsUsedByWords() {
        val readings = listOf("ガク", "ガッ", "まな.ぶ")
        assertEquals("ガク", placeKanjiReading("学", furigana("学" to "がく", "生" to "せい"), readings))
        assertEquals("ガッ", placeKanjiReading("学", furigana("学" to "がっ", "校" to "こう"), readings))
        assertEquals("まな.ぶ", placeKanjiReading("学", furigana("学" to "まな", "ぶ" to null), readings))
    }

    @Test
    fun soundChangesAreAcceptedButExactMatchesWin() {
        // が for か
        assertEquals("カ", placeKanjiReading("家", furigana("家" to "が"), listOf("カ", "ケ", "いえ")))
        // 道 in 柔道: どう, while the readings have ドウ and みち
        assertEquals("ドウ", placeKanjiReading("道", furigana("柔" to "じゅう", "道" to "どう"), listOf("ドウ", "みち")))
    }

    @Test
    fun unplaceableWordsGetNull() {
        val readings = listOf("ニチ", "ジツ", "ひ", "か")
        assertEquals(null, placeKanjiReading("日", null, readings))
        // the kanji is part of a run read as a whole
        assertEquals(null, placeKanjiReading("日", furigana("今日" to "きょう"), readings))
        // none of the readings
        assertEquals(null, placeKanjiReading("日", furigana("日" to "にゃ"), readings))
    }
}
