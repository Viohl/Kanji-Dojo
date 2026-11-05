import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.isHiraganaReading
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.database.WrongReviewAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPart
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeReadingDataUseCase
import java.io.File
import java.lang.reflect.Proxy
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The reading picker's data for real words, from the bundled dictionary if it has been downloaded. */
class ReadingPickerDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun card(id: Long, kanji: String, kana: String) =
        SavedVocabCard(id, 1, VocabCardData(kanji, kana, "meaning", null))

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private fun parts(kanji: String, kana: String): List<VocabReadingPart> {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))

        val vocab = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(VocabPracticeRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getChangesFlow" -> MutableSharedFlow<Unit>()
                "getAllCards" -> listOf(card(1, kanji, kana))
                else -> error("Unexpected call: ${method.name}")
            }
        } as VocabPracticeRepository

        val history = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(ReviewHistoryRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getWrongAnswers" -> emptyList<WrongReviewAnswer>()
                else -> error("Unexpected call: ${method.name}")
            }
        } as ReviewHistoryRepository

        val useCase = DefaultGetVocabPracticeReadingDataUseCase(
            vocabCardResolver = VocabCardResolver(vocab, appData),
            appDataRepository = appData,
            reviewHistoryRepository = history
        )
        val data = runBlocking { useCase(VocabPracticeQueueItemDescriptor.ReadingPicker(1, 1, false)) }
        val parts = assertIs<VocabPracticeItemData.Reading>(data).parts
        driver.close()

        parts.forEach { part ->
            println("[picker] $kanji ${part.text}=${part.correctAnswer}: ${part.answers.sorted()}")
            assertEquals(8, part.answers.size, "$part")
            assertEquals(part.answers.distinct(), part.answers)
            assertTrue(part.answers.contains(part.correctAnswer))
            assertTrue(part.answers.all { it.isHiraganaReading() }, "$part")
        }
        return parts
    }

    @Test
    fun gozen() {
        val parts = parts("午前", "ごぜん")
        assertEquals(listOf("午", "前"), parts.map { it.text })
        assertTrue(parts[1].answers.containsAll(listOf("ぜ", "せん", "まえ")), "${parts[1]}")
    }

    @Test
    fun kesu() {
        val part = parts("消す", "けす").single()
        assertEquals("け", part.correctAnswer)
        assertTrue(part.answers.containsAll(listOf("き", "しょう")), "$part")
    }

    @Test
    fun jikan() {
        val part = parts("時間", "じかん").first()
        assertEquals("じ", part.correctAnswer)
        assertTrue(part.answers.containsAll(listOf("し", "とき")), "$part")
    }

    @Test
    fun shitsumonHasTwoParts() {
        assertEquals(listOf("質", "問"), parts("質問", "しつもん").map { it.text })
    }

    @Test
    fun kobeWithoutAFuriganaRow() {
        assertEquals("こうべ", parts("神戸", "こうべ").joinToString("") { it.correctAnswer })
    }

    @Test
    fun otherReadingsOfTheWordAreLeftOut() {
        val parts = parts("一月", "いちがつ")
        assertEquals(listOf("いち", "がつ"), parts.map { it.correctAnswer })
        assertFalse(parts[1].answers.contains("げつ"), "いちげつ is also right: ${parts[1]}")
    }

    @Test
    fun wordWithOneWholePart() {
        assertEquals("きょう", parts("今日", "きょう").single().correctAnswer)
    }

}
