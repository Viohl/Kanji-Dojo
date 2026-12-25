import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.parseKnownLookalikeGroups
import ua.syt0r.kanji.core.japanese.parseLookalikeShapes
import ua.syt0r.kanji.core.japanese.rankLookalikes
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Lookalikes from the bundled dictionary's component data, if it has been downloaded. */
class LookalikesDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    private fun lookalikes(kanji: String, useKnownPairs: Boolean): List<String> {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
        val known = if (useKnownPairs) parseKnownLookalikeGroups(
            File("src/commonMain/composeResources/files/lookalike-kanji.txt").readText()
        ) else emptyList()
        return runBlocking {
            rankLookalikes(
                kanji = kanji,
                kanjiStrokes = appData.getStrokeCount(kanji).takeIf { it > 0 },
                components = appData.getLookalikeCandidates(kanji),
                knownGroups = known
            )
        }
    }

    @Test
    fun mochiIncludes待and特FromComponentsAlone() {
        val result = lookalikes("持", useKnownPairs = false)
        println("持 lookalikes from components: $result")
        assertTrue("待" in result && "特" in result, result.toString())
    }

    @Test
    fun mochiIncludes待and特WithKnownPairs() {
        val result = lookalikes("持", useKnownPairs = true)
        assertTrue("待" in result && "特" in result && "侍" in result, result.toString())
    }

    @Test
    fun drawnShapesFindTheUsualMixUps() {
        val shapes = parseLookalikeShapes(
            File("src/commonMain/composeResources/files/lookalike-shapes.txt").readText()
        )
        // Most of these share fewer than two components, so components alone miss them
        listOf(
            "木本", "水氷", "氷永", "貸貨", "綱網", "午年", "午牛", "土士", "名各", "休体", "買員", "目自",
            "掃帰", "曜濯", "右石", "推堆", "遺遣", "徹撤", "衰哀", "緑縁", "持待", "未末", "太犬"
        ).forEach { pair ->
            val (a, b) = pair.toList()
            assertTrue("$b" in shapes.getValue("$a"), "$a: ${shapes["$a"]}")
            assertTrue("$a" in shapes.getValue("$b"), "$b: ${shapes["$b"]}")
        }
        assertTrue(shapes.all { (kanji, others) -> kanji !in others && others.size <= 8 && others.distinct() == others })
        assertTrue(shapes.size > 2900)
    }
}
