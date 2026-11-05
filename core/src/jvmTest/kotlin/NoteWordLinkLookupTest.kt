import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.VocabReading
import ua.syt0r.kanji.presentation.screen.main.findWordForNoteLink
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NoteWordLinkLookupTest {

    private fun word(id: Long) = JapaneseWord(
        id = id,
        reading = VocabReading(kanjiReading = null, kanaReading = "かな", furigana = null),
        glossary = emptyList(),
        partOfSpeechList = emptyList()
    )

    /** Only findWords is called; it answers by (kanji, kana). */
    private fun repository(answers: Map<Pair<String?, String?>, List<JapaneseWord>>): AppDataRepository {
        return Proxy.newProxyInstance(
            AppDataRepository::class.java.classLoader,
            arrayOf(AppDataRepository::class.java)
        ) { _, method, args ->
            check(method.name == "findWords")
            answers[(args[1] as String?) to (args[2] as String?)].orEmpty()
        } as AppDataRepository
    }

    @Test
    fun oneMatchOpensThatWord() = runBlocking {
        val repository = repository(mapOf(("飲む" to null) to listOf(word(1))))
        assertEquals(1, findWordForNoteLink("飲む", repository)?.id)
    }

    @Test
    fun severalMatchesOrNoneGoToSearch() = runBlocking {
        val repository = repository(mapOf(("生" to null) to listOf(word(1), word(2))))
        assertNull(findWordForNoteLink("生", repository))
        assertNull(findWordForNoteLink("ない", repository))
    }

    @Test
    fun kanaTextMatchesKanaReadings() = runBlocking {
        val repository = repository(mapOf((null to "ねこ") to listOf(word(5))))
        assertEquals(5, findWordForNoteLink("ねこ", repository)?.id)
    }

    @Test
    fun sameWordFoundBothWaysCountsOnce() = runBlocking {
        val repository = repository(
            mapOf(("ねこ" to null) to listOf(word(5)), (null to "ねこ") to listOf(word(5)))
        )
        assertEquals(5, findWordForNoteLink("ねこ", repository)?.id)
    }

}
