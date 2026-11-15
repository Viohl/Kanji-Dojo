import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.ReadingOrigin.KUN
import ua.syt0r.kanji.core.japanese.ReadingOrigin.ON
import ua.syt0r.kanji.core.japanese.ReadingOrigin.UNKNOWN
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** On and kun labels for real words, from the bundled dictionary if it has been downloaded. */
class ReadingOriginDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private fun origins(kanji: String, kana: String): List<ReadingOrigin?> = runBlocking {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        driver.use {
            val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
            val furigana = appData.findWords(id = null, kanjiReading = kanji, kanaReading = kana)
                .firstOrNull()?.reading?.furigana
                ?: appData.getAlignedFurigana(kanji, kana)
            appData.getReadingOrigins(furigana)
        }
    }

    @Test
    fun wordsFromTheBrief() {
        assertEquals(listOf(ON, ON), origins("授業", "じゅぎょう"))
        assertEquals(listOf(ON, ON), origins("学校", "がっこう"))
        assertEquals(listOf(ON, ON), origins("一月", "いちがつ"))
        assertEquals(listOf(ON, ON), origins("毎日", "まいにち"))
        assertEquals(listOf(KUN, KUN), origins("手紙", "てがみ"))
        assertEquals(listOf(ON, KUN), origins("重箱", "じゅうばこ"))
        assertEquals(listOf(KUN, ON), origins("湯桶", "ゆとう"))
        assertEquals(listOf(KUN, KUN), origins("人々", "ひとびと"))
        assertEquals(listOf(UNKNOWN), origins("今日", "きょう"))
        assertEquals(listOf(UNKNOWN), origins("大人", "おとな"))
        assertEquals(listOf(KUN, null), origins("食べる", "たべる"))
        assertEquals(listOf(ON), origins("本", "ほん"))
        assertEquals(listOf(ON), origins("茶", "ちゃ"))
    }

}
