import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.analysis.TextLookupResolver
import ua.syt0r.kanji.core.japanese.analysis.TextLookupTarget
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Where text from another app opens, with the bundled dictionary if it has been downloaded. */
class TextLookupTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun <T> withResolver(block: suspend (TextLookupResolver) -> T): T {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        try {
            val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
            return runBlocking { block(TextLookupResolver(appData)) }
        } finally {
            driver.close()
        }
    }

    @Test
    fun targets() = withResolver { resolver ->
        val byWritten = assertIs<TextLookupTarget.Word>(resolver.resolve("  友達\n"))
        assertEquals("ともだち", byWritten.word.reading.kanaReading)

        val byReading = assertIs<TextLookupTarget.Word>(resolver.resolve("ともだち"))
        assertEquals("友達", byReading.word.reading.kanjiReading)

        assertEquals(TextLookupTarget.Kanji("味"), resolver.resolve("味"))
        assertEquals(
            TextLookupTarget.Text("私は昨日、駅で友達に会いました。"),
            resolver.resolve("私は昨日、駅で友達に会いました。")
        )
        assertEquals(TextLookupTarget.NoJapanese, resolver.resolve("Hello, world 123"))
        assertEquals(TextLookupTarget.NoJapanese, resolver.resolve("   "))
    }

}
