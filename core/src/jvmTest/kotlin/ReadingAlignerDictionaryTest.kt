import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.japanese.alignReading
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Runs the aligner over the bundled dictionary, if it has been downloaded into the source tree. */
class ReadingAlignerDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun <T> withDictionary(block: (SqlDriver, (String) -> List<String>) -> T): T {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val readings = driver.queryList("SELECT kanji, reading FROM kanji_reading;") {
            it.getString(0)!! to it.getString(1)!!
        }.groupBy({ it.first }, { it.second })
        return driver.use { block(it) { kanji -> readings[kanji].orEmpty() } }
    }

    @Test
    fun everyWordWithoutFuriganaGetsAPartAndKeepsItsText() = withDictionary { driver, readings ->
        val words = driver.queryList(
            """
            SELECT DISTINCT k.reading, r.reading
            FROM vocab_kanji_element k
            JOIN vocab_kana_element r ON r.entry_id = k.entry_id
            LEFT JOIN vocab_furigana f ON f.text = k.reading AND f.reading = r.reading
            WHERE f.text IS NULL;
            """.trimIndent()
        ) { it.getString(0)!! to it.getString(1)!! }

        val perKanji = words.count { (written, reading) ->
            val aligned = alignReading(written, reading, readings)
            assertEquals(written, aligned.compounds.joinToString("") { it.text })
            assertTrue(aligned.compounds.any { it.annotation != null }, "No part in $written")
            aligned.compounds.count { it.annotation != null } > 1
        }
        println("[aligner] ${words.size} words without furigana, $perKanji split into several parts")
    }

    @Test
    fun agreesWithTheDictionaryWhereItHasFurigana() = withDictionary { driver, readings ->
        val rows = driver.queryList("SELECT text, reading, furigana FROM vocab_furigana;") {
            Triple(it.getString(0)!!, it.getString(1)!!, it.getString(2)!!)
        }
        var finerThanDictionary = 0
        var disagreeing = 0
        val examples = mutableListOf<String>()
        rows.forEach { (written, reading, json) ->
            val expected = Json.parseToJsonElement(json).jsonArray.mapNotNull { element ->
                val compound = element.jsonObject
                compound["a"]?.let { compound.getValue("t").jsonPrimitive.content to it.jsonPrimitive.content }
            }
            val aligned = alignReading(written, reading, readings).compounds
                .mapNotNull { compound -> compound.annotation?.let { compound.text to it } }
            if (aligned != expected) {
                // Coarser is the designed fallback: only a different split is wrong
                val expectedBoundaries = expected.runningFold(0) { sum, part -> sum + part.second.length }.toSet()
                val alignedBoundaries = aligned.runningFold(0) { sum, part -> sum + part.second.length }.toSet()
                if (aligned.size > expected.size) finerThanDictionary++
                if (aligned.size >= expected.size && !expectedBoundaries.containsAll(alignedBoundaries)) {
                    disagreeing++
                    if (examples.size < 25) examples.add("$written $reading dict=$expected ours=$aligned")
                }
            }
        }
        println("[aligner] ${rows.size} words: $disagreeing disagree, $finerThanDictionary finer than the dictionary")
        examples.forEach { println("[aligner]   $it") }
        assertTrue(disagreeing < rows.size / 100, "Too many wrong splits: $disagreeing of ${rows.size}")
    }

}
