import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.parseWordSearchQuery
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The search field against the bundled dictionary, if it has been downloaded. */
class WordSearchDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun search(input: String, limit: Int = 40): Pair<Int, List<JapaneseWord>> {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
        val query = parseWordSearchQuery(input)
        return runBlocking {
            val started = System.nanoTime()
            val words = appData.searchWords(query, 0, limit)
            val count = appData.getSearchWordsCount(query)
            println("'$input': $count results in ${(System.nanoTime() - started) / 1_000_000} ms: " +
                    words.take(12).joinToString { (it.reading.kanjiReading ?: it.reading.kanaReading) })
            count to words
        }
    }

    private fun List<JapaneseWord>.written() = map { it.reading.kanjiReading ?: it.reading.kanaReading }

    @Test
    fun douFindsKanjiRead道and同and動AtTheTop() {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
        for (input in listOf("どう", "dou", "ドウ")) {
            val kana = parseWordSearchQuery(input).kana
            val kanji = runBlocking { appData.searchKanjiByReading(kana, 30) }
            println("'$input' kanji: $kanji")
            assertTrue(kanji.take(5).containsAll(listOf("道", "同", "動")), "$input: $kanji")
        }
    }

    @Test
    fun douFindsWordsReadDouNearTheTop() {
        for (input in listOf("どう", "dou")) {
            val top = search(input).second.written().take(10)
            assertTrue("動" in top && "同" in top, "$input: $top")
        }
    }

    @Test
    fun exactWrittenFormComesFirst() {
        val first = search("学校").second.first()
        assertTrue(first.reading.kanjiReading == "学校", first.toString())
    }

    @Test
    fun kanjiFindsCompoundsWithItInside() {
        val written = search("学", limit = 200).second.written()
        assertTrue(written.any { it == "大学" }, written.take(30).toString())
        assertTrue(written.first() == "学", written.take(5).toString())
    }

    @Test
    fun englishMeaningsAreFound() {
        val written = search("water").second.written()
        assertTrue("水" in written.take(10), written.take(10).toString())
    }

    @Test
    fun romajiAlsoSearchesEnglish() {
        val (count, words) = search("go")
        assertTrue(count > 0)
        // ご readings first, then meanings that start with "go"
        assertTrue(words.first().reading.kanaReading == "ご" || words.first().reading.kanjiReading != null)
    }

    @Test
    fun wildcardsInTheInputAreLiteral() {
        assertTrue(search("%").first == 0)
        assertTrue(search("a_c").first < 50)
    }
}
