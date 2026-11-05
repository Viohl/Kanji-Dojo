import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.placeKanjiReading
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Words grouped by the reading of a kanji they use, on the bundled dictionary if downloaded. */
class KanjiReadingGroupsDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun grouped(kanji: String): Map<String?, List<String>> {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
        return runBlocking {
            val readings = appData.getReadings(kanji).entries
                .sortedBy { it.value != ua.syt0r.kanji.core.app_data.data.ReadingType.ON }
                .map { it.key }
            appData.getWordsWithText(kanji, 0, 200).groupBy(
                keySelector = { word ->
                    val reading = word.reading
                    var furigana = reading.furigana
                    if (furigana == null || furigana.compounds.none { it.annotation != null }) {
                        furigana = reading.kanjiReading?.let {
                            appData.getAlignedFurigana(it, reading.kanaReading)
                        }
                    }
                    placeKanjiReading(kanji, furigana, readings)
                },
                valueTransform = { it.reading.kanjiReading + "/" + it.reading.kanaReading }
            )
        }
    }

    @Test
    fun mostWordsWithDouArePlaced() {
        val groups = grouped("道")
        groups.forEach { (reading, words) -> println("道 $reading: ${words.take(8)}") }
        val other = groups[null].orEmpty().size
        val total = groups.values.sumOf { it.size }
        assertTrue(total > 0 && other * 2 < total, "$other of $total unplaced")
    }

    @Test
    fun mostWordsWithGakuArePlaced() {
        val groups = grouped("学")
        groups.forEach { (reading, words) -> println("学 $reading: ${words.take(8)}") }
        val other = groups[null].orEmpty().size
        val total = groups.values.sumOf { it.size }
        assertTrue(total > 0 && other * 2 < total, "$other of $total unplaced")
    }
}
