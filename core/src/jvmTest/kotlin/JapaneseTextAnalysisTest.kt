import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.analysis.AnalysedSegment
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTextAnalyzer
import ua.syt0r.kanji.core.japanese.analysis.KuromojiTokenizer
import ua.syt0r.kanji.core.japanese.analysis.TokenGroup
import ua.syt0r.kanji.core.japanese.analysis.WordClass
import ua.syt0r.kanji.core.japanese.analysis.groupTokens
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

/** On-device analysis of real sentences with Kuromoji, and dictionary matching if it's downloaded. */
class JapaneseTextAnalysisTest {

    private val dictionaryFile = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun words(text: String): List<TokenGroup.Word> = runBlocking {
        groupTokens(tokenizer.tokenize(text)).filterIsInstance<TokenGroup.Word>()
    }

    @Test
    fun firstAnalysisTime() {
        // A fresh tokeniser, so this includes loading the dictionary
        val fresh = KuromojiTokenizer()
        val first = measureTime { runBlocking { fresh.tokenize("私は昨日、駅で友達に会いました。") } }
        val second = measureTime { runBlocking { fresh.tokenize("今日は雨が降っています。") } }
        println("[tokeniser] first analysis $first (dictionary load included), second $second")
    }

    @Test
    fun sentenceIsSplitIntoWordsWithConjugationGrouped() {
        val words = words("私は昨日、駅で友達に会いました。")
        assertEquals(
            listOf("私", "は", "昨日", "駅", "で", "友達", "に", "会いました"),
            words.map { it.word.surface }
        )
        assertEquals(
            listOf("私", "は", "昨日", "駅", "で", "友達", "に", "会う"),
            words.map { it.word.baseForm }
        )
        val verb = words.last().word
        assertEquals("あいました", verb.reading)
        assertEquals("あう", verb.baseReading)
        assertEquals(WordClass.Verb, verb.wordClass)
        assertEquals("わたし", words.first().word.reading)
        assertEquals(WordClass.Particle, words[1].word.wordClass)
        assertTrue(!words[1].word.isContentWord)
    }

    @Test
    fun textIsKeptExactly() {
        val text = "東京へ行きたい！\nHello 世界　です。"
        val groups = runBlocking { groupTokens(tokenizer.tokenize(text)) }
        val joined = groups.joinToString("") {
            when (it) {
                is TokenGroup.Plain -> it.text
                is TokenGroup.Word -> it.word.surface
            }
        }
        assertEquals(text, joined)
    }

    @Test
    fun moreConjugations() {
        val words = words("彼は本を読んでいる。昨日は来なかった。もっと食べたければ食べてください。")
        val bySurface = words.associate { it.word.surface to it.word }
        println("[tokeniser] " + words.joinToString(" / ") { "${it.word.surface}(${it.word.baseForm})" })
        assertEquals("読む", bySurface.getValue("読んでいる").baseForm)
        assertEquals("よむ", bySurface.getValue("読んでいる").baseReading)
        assertEquals("来る", bySurface.getValue("来なかった").baseForm)
        assertEquals("食べる", bySurface.getValue("食べたければ").baseForm)
    }

    @Test
    fun baseReadingFollowsTheReadingInContext() = runBlocking {
        val analyzer = JapaneseTextAnalyzer(tokenizer, noDictionary)
        val words = analyzer.analyze("席が空いた。来ない。").segments
            .filterIsInstance<AnalysedSegment.Word>().associate { it.word.surface to it.word }
        // 空く on its own reads すく; here it is あく
        assertEquals("あく", words.getValue("空いた").baseReading)
        assertEquals("くる", words.getValue("来ない").baseReading)
    }

    @Test
    fun contentWordsMatchTheDictionary() {
        assumeTrue(dictionaryFile.isFile) { "No bundled dictionary at $dictionaryFile" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dictionaryFile.absolutePath}?open_mode=1")
        try {
            val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
            val analyzer = JapaneseTextAnalyzer(tokenizer, appData)
            val result = runBlocking { analyzer.analyze("私は昨日、駅で友達に会いました。来なかった。") }
            val words = result.segments.filterIsInstance<AnalysedSegment.Word>()
            words.forEach {
                println("[match] ${it.word.surface} -> ${it.match?.reading} ${it.furigana}")
            }
            val bySurface = words.associateBy { it.word.surface }

            val meet = assertNotNull(bySurface.getValue("会いました").match)
            assertEquals("会う", meet.reading.kanjiReading)
            assertEquals("あう", meet.reading.kanaReading)

            val come = assertNotNull(bySurface.getValue("来なかった").match)
            assertEquals("来る", come.reading.kanjiReading)
            assertEquals("くる", come.reading.kanaReading)

            assertEquals("えき", bySurface.getValue("駅").match?.reading?.kanaReading)
            assertEquals("ともだち", bySurface.getValue("友達").match?.reading?.kanaReading)
            assertEquals("きのう", bySurface.getValue("昨日").match?.reading?.kanaReading)
            assertNotNull(bySurface.getValue("私").match)
            // Particles aren't looked up
            assertNull(bySurface.getValue("は").match)

            val furigana = assertNotNull(bySurface.getValue("会いました").furigana)
            assertEquals("会いました", furigana.compounds.joinToString("") { it.text })
            assertEquals("あ", furigana.compounds.first().annotation)
        } finally {
            driver.close()
        }
    }

    private companion object {
        val tokenizer = KuromojiTokenizer()

        /** Every lookup fails, so only the tokeniser's side is tested. */
        val noDictionary = java.lang.reflect.Proxy.newProxyInstance(
            AppDataRepository::class.java.classLoader, arrayOf(AppDataRepository::class.java)
        ) { _, method, _ -> error("No dictionary: ${method.name}") } as AppDataRepository
    }

}
