import ua.syt0r.kanji.core.japanese.romajiToHiragana
import kotlin.test.Test
import kotlin.test.assertEquals

class RomajiTest {

    @Test
    fun convertsTheBriefExamples() {
        assertEquals("ご", romajiToHiragana("go"))
        assertEquals("がっこう", romajiToHiragana("gakkou"))
        assertEquals("しつ", romajiToHiragana("shitsu"))
        assertEquals("きにゅう", romajiToHiragana("kinyuu"))
        assertEquals("きんゆう", romajiToHiragana("kin'yuu"))
        assertEquals("こんにちは", romajiToHiragana("konnnichiha"))
    }

    @Test
    fun nBecomesNBeforeAConsonantAndAtTheEnd() {
        assertEquals("きんこ", romajiToHiragana("kinko"))
        assertEquals("ほん", romajiToHiragana("hon"))
        assertEquals("ほん", romajiToHiragana("honn"))
        assertEquals("ほんや", romajiToHiragana("hon'ya"))
    }

    @Test
    fun aTrailingNWaitsWhileTyping() {
        assertEquals("ほn", romajiToHiragana("hon", isFinal = false))
        assertEquals("ほな", romajiToHiragana("hona", isFinal = false))
        assertEquals("ほん", romajiToHiragana("honn", isFinal = false))
    }

    @Test
    fun smallKanaDoubledConsonantsAndTheLongMark() {
        assertEquals("っ", romajiToHiragana("xtu"))
        assertEquals("あっ", romajiToHiragana("altu"))
        assertEquals("ゃ", romajiToHiragana("xya"))
        assertEquals("ぃ", romajiToHiragana("li"))
        assertEquals("まっちゃ", romajiToHiragana("matcha"))
        assertEquals("らーめん", romajiToHiragana("ra-men"))
        assertEquals("ちょ", romajiToHiragana("cho"))
        assertEquals("じゃ", romajiToHiragana("ja"))
    }

    @Test
    fun kanaAndUnfinishedLettersStayAsTyped() {
        assertEquals("ごはん", romajiToHiragana("ごはん"))
        assertEquals("カタカナ", romajiToHiragana("カタカナ"))
        assertEquals("かsh", romajiToHiragana("kash", isFinal = false))
        assertEquals("ごk", romajiToHiragana("gok"))
    }

    @Test
    fun convertingAgainDoesNotChangeTheResult() {
        listOf("konnnichiha", "gakkou", "kin'yuu").forEach {
            val once = romajiToHiragana(it, isFinal = false)
            assertEquals(once, romajiToHiragana(once, isFinal = false))
        }
    }

}
