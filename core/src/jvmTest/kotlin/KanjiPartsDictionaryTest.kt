import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.katakanaToHiraganaText
import ua.syt0r.kanji.core.kanji_parts.KanjiPart
import ua.syt0r.kanji.core.kanji_parts.KanjiPartSound
import ua.syt0r.kanji.core.kanji_parts.KanjiPartsSource
import ua.syt0r.kanji.core.kanji_parts.parseSoundParts
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bundled part names and sound parts, against the dictionary if it has been downloaded. */
class KanjiPartsDictionaryTest {

    private val files = File("src/commonMain/composeResources/files")
    private val dictionary = File(files, "kanji-dojo-data-base-v15.sql")

    private fun withSource(block: suspend (KanjiPartsSource, SqlDelightAppDataRepository) -> Unit) {
        assumeTrue(dictionary.isFile) { "No bundled dictionary at $dictionary" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dictionary.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
        val source = KanjiPartsSource(
            appDataRepository = appData,
            namesText = { File(files, "component-names.txt").readText() },
            soundsText = { File(files, "component-sounds.txt").readText() }
        )
        runBlocking { block(source, appData) }
        driver.close()
    }

    private fun List<KanjiPart>.main() = filter { it.isMain }.map { it.part to it.names.first() }

    @Test
    fun knownKanji() = withSource { source, _ ->
        val accept = source.getParts("授")
        assertEquals(listOf("扌" to "hand", "受" to "accept"), accept.main())
        assertEquals(KanjiPartSound("じゅ", "じゅ"), accept.single { it.sound != null }.sound)
        assertEquals("受", accept.single { it.sound != null }.part)

        assertEquals(listOf("亡", "心"), source.getParts("忘").main().map { it.first })
        assertEquals(listOf("貝", "才"), source.getParts("財").main().map { it.first })
        assertEquals(KanjiPartSound("しょう", "じょう"), source.getParts("常").firstNotNullOf { it.sound })
        // Its reading has nothing to do with a part
        assertTrue(source.getParts("休").none { it.sound != null })
    }

    @Test
    fun everyPartOfEveryKanjiHasAName() = withSource { source, appData ->
        val labels = Regex("""radical|katakana \w+ rad""")
        val bad = gradedKanji(appData).flatMap { kanji ->
            source.getParts(kanji)
                .filter { it.names.isEmpty() || labels.containsMatchIn(it.names.first()) }
                .map { "$kanji ${it.part} ${it.names.firstOrNull()}" }
        }
        assertEquals(emptyList(), bad)
    }

    @Test
    fun everySoundPartIsInItsKanjiAndGivesOneOfItsReadings() = withSource { source, appData ->
        val sounds = parseSoundParts(File(files, "component-sounds.txt").readText())
        assertTrue(sounds.size > 1000)
        val bad = sounds.filter { (kanji, soundPart) ->
            val onReadings = appData.getReadings(kanji)
                .filterValues { it == ReadingType.ON }.keys.map { it.katakanaToHiraganaText() }
            source.getParts(kanji).none { it.part == soundPart.part && it.sound == soundPart.sound } ||
                    soundPart.sound.kanjiReading !in onReadings
        }
        assertEquals(emptyMap(), bad)
    }

    private suspend fun gradedKanji(appData: SqlDelightAppDataRepository): List<String> =
        listOf("g1", "g2", "g3", "g4", "g5", "g6", "g8", "g9", "g10", "n1")
            .flatMap { appData.getKanjiForClassification(it) }.distinct()

}
