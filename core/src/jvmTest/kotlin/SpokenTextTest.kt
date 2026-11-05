import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.analysis.TokenizerToken
import ua.syt0r.kanji.core.tts.spokenSentence
import ua.syt0r.kanji.core.tts.toSpokenText
import kotlin.test.Test
import kotlin.test.assertEquals

class SpokenTextTest {

    private val sentence = buildFuriganaString {
        append("君", "きみ")
        append("は")
        append("違", "ちが")
        append("う")
        append("方", "ほう")
        append("に")
        append("行", "い")
        append("きますよ。")
    }

    @Test
    fun furiganaReadingsReplaceKanji() {
        assertEquals("きみはちがうほうにいきますよ。", sentence.toSpokenText())
    }

    @Test
    fun punctuationIsKept() {
        val text = buildFuriganaString { append("今日", "きょう"); append("、"); append("雨", "あめ"); append("。") }
        assertEquals("きょう、あめ。", text.toSpokenText())
    }

    @Test
    fun katakanaAnnotationBecomesHiragana() {
        assertEquals("ほう", buildFuriganaString { append("方", "ホウ") }.toSpokenText())
    }

    private class FakeTokenizer : JapaneseTokenizer {
        override val isAvailable = true
        override suspend fun tokenize(text: String) = listOf(TokenizerToken(text, null, "ホウ", listOf("名詞")))
    }

    @Test
    fun unannotatedKanjiUseTokeniserReading() = runBlocking {
        val text = buildFuriganaString { append("方"); append("に") }
        assertEquals("ほうに", spokenSentence(text, FakeTokenizer()))
        assertEquals("きみはちがうほうにいきますよ。", spokenSentence(sentence, FakeTokenizer()))
    }
}
