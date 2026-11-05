import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.NoLookalikeKanjiSource
import ua.syt0r.kanji.core.vocab_quiz.AppDataQuizDictionary
import ua.syt0r.kanji.core.vocab_quiz.MeaningQuizDistractors
import ua.syt0r.kanji.core.vocab_quiz.QuizTarget
import ua.syt0r.kanji.core.vocab_quiz.QuizUserWords
import ua.syt0r.kanji.core.vocab_quiz.QuizWord
import ua.syt0r.kanji.core.vocab_quiz.ReverseQuizDistractors
import ua.syt0r.kanji.core.vocab_quiz.firstGloss
import ua.syt0r.kanji.core.vocab_quiz.glossKey
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The quiz distractors for real words, from the bundled dictionary if it has been downloaded. */
class WordQuizDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private val noUserWords = object : QuizUserWords {
        override suspend fun deckWords(withPartOfSpeech: Boolean, limit: Int) = emptyList<QuizWord>()
        override suspend fun wrongMeaningsFor(cardId: Long) = emptyList<String>()
        override suspend fun wrongWrittenFormsFor(cardId: Long) = emptyList<String>()
    }

    private fun repository(): SqlDelightAppDataRepository {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        return SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
    }

    private suspend fun SqlDelightAppDataRepository.target(kanji: String, kana: String): QuizTarget {
        val word = assertNotNull(findWords(null, kanji, kana).firstOrNull(), "$kanji not in the dictionary")
        return QuizTarget(1, word.id, kanji, kana, word.glossary, word.partOfSpeechList)
    }

    @Test
    fun nomuMeaningOptionsIncludeAWordWithAComponentKanjiAndNeverDrinkTwice() = runBlocking {
        val appData = repository()
        val dictionary = AppDataQuizDictionary(appData)
        val target = appData.target("飲む", "のむ")
        val withComponents = (dictionary.wordsContaining("食", 8) + dictionary.wordsContaining("欠", 8))
            .mapNotNull { firstGloss(it.glosses) }.map { glossKey(it) }.toSet()

        repeat(10) {
            val result = assertNotNull(MeaningQuizDistractors(dictionary, noUserWords).build(target))
            val keys = result.options.map { glossKey(it) }
            assertEquals(6, result.options.size, "${result.options}")
            assertEquals(keys.size, keys.toSet().size, "Repeated option in ${result.options}")
            assertEquals(1, keys.count { it == glossKey("to drink") }, "${result.options}")
            assertTrue(keys.any { it in withComponents }, "No 食-word or 欠-word in ${result.options}")
        }
    }

    @Test
    fun hashiReverseOptionsIncludeChopsticksAndEdge() = runBlocking {
        val appData = repository()
        val dictionary = AppDataQuizDictionary(appData)
        val target = appData.target("橋", "はし")

        repeat(10) {
            val result = assertNotNull(
                ReverseQuizDistractors(dictionary, noUserWords, NoLookalikeKanjiSource).build(target)
            )
            assertEquals(6, result.options.size, "${result.options}")
            assertTrue("箸" in result.options && "端" in result.options, "${result.options}")
        }
    }

    @Test
    fun everyValidSpellingOfAWordIsKeptOutOfItsReverseOptions() = runBlocking {
        val appData = repository()
        val dictionary = AppDataQuizDictionary(appData)
        val target = appData.target("嘴", "くちばし")
        val spellings = dictionary.writtenFormsOf(target.entryId!!)
        assertTrue(spellings.size > 1, "Expected several spellings: $spellings")
        repeat(10) {
            val result = assertNotNull(
                ReverseQuizDistractors(dictionary, noUserWords, NoLookalikeKanjiSource).build(target)
            )
            val others = result.options - "嘴"
            assertTrue(others.none { it in spellings }, "$others vs $spellings")
        }
    }
}
