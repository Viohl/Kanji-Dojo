import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.WordReadingOption
import ua.syt0r.kanji.core.WordReadingOptionsLoader
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.DetailedVocabReading
import ua.syt0r.kanji.core.app_data.data.DetailedVocabSense
import ua.syt0r.kanji.core.app_data.data.VocabReadingInfo
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

class WordReadingOptionsTest {

    private fun reading(id: Long, kanji: String?, kana: String, vararg info: VocabReadingInfo) =
        DetailedVocabReading(id, kanji, kana, null, info.toSet(), kanji == null)

    private var word: DetailedJapaneseWord? = null

    private val appData = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(AppDataRepository::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "getDetailedWord" -> word
            else -> error("Unexpected call: ${method.name}")
        }
    } as AppDataRepository

    private val loader = WordReadingOptionsLoader(appData)

    private fun senses(vararg readings: List<DetailedVocabReading>) = DetailedJapaneseWord(
        id = 1,
        senseList = readings.map { DetailedVocabSense(listOf("today"), emptyList(), it) }
    )

    @Test
    fun readingsAreCollectedAcrossSensesWithoutRepeats() {
        word = senses(
            listOf(reading(1, "今日", "きょう"), reading(2, "今日", "こんにち")),
            listOf(reading(1, "今日", "きょう"))
        )
        assertEquals(
            listOf(WordReadingOption("今日", "きょう"), WordReadingOption("今日", "こんにち")),
            runBlocking { loader.load(1) }
        )
    }

    @Test
    fun searchOnlyFormsAreNotOffered() {
        word = senses(
            listOf(
                reading(1, "今日", "きょう"),
                reading(2, "今日", "こんにち", VocabReadingInfo.SearchOnlyKanaForm)
            )
        )
        assertEquals(
            listOf(WordReadingOption("今日", "きょう")),
            runBlocking { loader.load(1) }
        )
    }

    @Test
    fun theCurrentReadingIsAlwaysThere() {
        word = senses(listOf(reading(1, "今日", "きょう")))
        val current = WordReadingOption("今日", "こんにち")
        assertEquals(
            listOf(current, WordReadingOption("今日", "きょう")),
            runBlocking { loader.load(1, current) }
        )
    }

    @Test
    fun aWordWithoutADictionaryEntryHasNoOptions() {
        assertEquals(emptyList(), runBlocking { loader.load(null) })
    }

}
