import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.app_data.data.withEmptyFurigana
import ua.syt0r.kanji.core.japanese.OnReadingDisplay
import ua.syt0r.kanji.core.japanese.ReadingOrigin.KUN
import ua.syt0r.kanji.core.japanese.ReadingOrigin.ON
import ua.syt0r.kanji.core.japanese.ReadingOrigin.UNKNOWN
import kotlin.test.Test
import kotlin.test.assertEquals

class OnReadingDisplayTest {

    private val juubako = FuriganaString(
        listOf(FuriganaStringCompound("重", "じゅう"), FuriganaStringCompound("箱", "ばこ"))
    )
    private val display = OnReadingDisplay(juubako, listOf(ON, KUN))

    private fun FuriganaString.annotations() = compounds.map { it.annotation }

    @Test
    fun onPartsOfTheFuriganaAreInKatakana() =
        assertEquals(listOf("ジュウ", "ばこ"), display.furigana(juubako).annotations())

    @Test
    fun theOriginalIsLeftAsItIs() {
        display.furigana(juubako)
        assertEquals(listOf("じゅう", "ばこ"), juubako.annotations())
    }

    @Test
    fun answersFollowTheirPart() {
        assertEquals("ジュウ", display.answer(0, "じゅう"))
        assertEquals("オモ", display.answer(0, "おも"))
        assertEquals("ばこ", display.answer(1, "ばこ"))
    }

    @Test
    fun wholeKanaReading() = assertEquals("ジュウばこ", display.kana("じゅうばこ"))

    @Test
    fun anotherKanaReadingIsLeftAlone() = assertEquals("かさねばこ", display.kana("かさねばこ"))

    @Test
    fun furiganaOfAnotherShapeIsLeftAlone() {
        val kana = "じゅうばこ".toFurigana()
        assertEquals(kana, display.furigana(kana))
    }

    @Test
    fun hiddenAndPlaceholderAnnotationsStayEmpty() =
        assertEquals(listOf("", ""), display.furigana(juubako.withEmptyFurigana()).annotations())

    @Test
    fun okuriganaAndUnknownPartsStayInHiragana() {
        val taberu = FuriganaString(listOf(FuriganaStringCompound("食", "た"), FuriganaStringCompound("べる")))
        assertEquals(taberu, OnReadingDisplay(taberu, listOf(KUN, null)).furigana(taberu))
        val kyou = FuriganaString(listOf(FuriganaStringCompound("今日", "きょう")))
        assertEquals(kyou, OnReadingDisplay(kyou, listOf(UNKNOWN)).furigana(kyou))
        assertEquals("きょう", OnReadingDisplay(kyou, listOf(UNKNOWN)).kana("きょう"))
    }

    @Test
    fun asStoredChangesNothing() {
        assertEquals(juubako, OnReadingDisplay.AsStored.furigana(juubako))
        assertEquals("じゅう", OnReadingDisplay.AsStored.answer(0, "じゅう"))
        assertEquals("じゅうばこ", OnReadingDisplay.AsStored.kana("じゅうばこ"))
    }

}
