package ua.syt0r.kanji.core.pitch

import kotlin.test.Test
import kotlin.test.assertEquals

class PitchAccentTest {

    private fun shape(reading: String, accent: Int): String {
        val morae = PitchAccent.morae(reading)
        val high = PitchAccent.highMorae(morae.size, accent)
        val drop = PitchAccent.dropAfter(morae.size, accent)
        return morae.indices.joinToString("") { (if (high[it]) "H" else "L") + if (drop == it + 1) "\\" else "" }
    }

    @Test
    fun hashiHasThreeAccents() {
        assertEquals("LH", shape("はし", 0))   // 端
        assertEquals("H\\L", shape("はし", 1).let { it })   // 箸 is [1] in this notation
        assertEquals("LH\\", shape("はし", 2)) // 橋
    }

    @Test
    fun inu() = assertEquals("LH\\", shape("いぬ", 2))

    @Test
    fun tomodachiIsFlat() = assertEquals("LHHH", shape("ともだち", 0))

    @Test
    fun kyouIsOneMora() {
        assertEquals(listOf("きょ", "う"), PitchAccent.morae("きょう"))
        assertEquals("H\\L", shape("きょう", 1))
    }

    @Test
    fun specialMorae() {
        assertEquals(listOf("が", "っ", "こ", "う"), PitchAccent.morae("がっこう"))
        assertEquals(listOf("ほ", "ん"), PitchAccent.morae("ほん"))
        assertEquals(listOf("コ", "ー", "ヒ", "ー"), PitchAccent.morae("コーヒー"))
        assertEquals(listOf("ファ", "イ", "ル"), PitchAccent.morae("ファイル"))
    }

    @Test
    fun accentFieldsIgnorePartOfSpeechTags() {
        assertEquals(listOf(2, 0), PitchAccentDictionary.parseAccents("(名)2,(代)2,0"))
        assertEquals(listOf(0, 2), PitchAccentDictionary.parseAccents("0,2"))
    }
}
