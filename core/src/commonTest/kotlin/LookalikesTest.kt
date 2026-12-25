import ua.syt0r.kanji.core.app_data.LookalikeCandidate
import ua.syt0r.kanji.core.japanese.MAX_LOOKALIKES
import ua.syt0r.kanji.core.japanese.countConfusions
import ua.syt0r.kanji.core.japanese.parseKnownLookalikeGroups
import ua.syt0r.kanji.core.japanese.parseLookalikeShapes
import ua.syt0r.kanji.core.japanese.rankLookalikes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LookalikesTest {

    private fun candidate(kanji: String, shared: Int, strokes: Int, frequency: Int? = null) =
        LookalikeCandidate(kanji, shared, strokes, frequency)

    // 持 (9 strokes) is 扌 + 寺, and 寺 is 土 + 寸, so what it shares with others is mostly 土, 寸, 寺
    private val candidatesFor持 = listOf(
        candidate("待", 3, 9, 340),
        candidate("特", 3, 10, 300),
        candidate("時", 3, 10, 40),
        candidate("侍", 3, 8, 1500),
        candidate("詩", 3, 13, 900),
        candidate("寺", 2, 6, 700),
        candidate("封", 2, 9, 1200),
        candidate("排", 2, 11, 800),
        candidate("鬱", 2, 29, 1500), // too many strokes
        candidate("拝", 1, 8, 1000)   // only one component
    )

    @Test
    fun componentsAloneFind待and特ForMochi() {
        val result = rankLookalikes("持", 9, candidatesFor持)
        assertTrue("待" in result, result.toString())
        assertTrue("特" in result, result.toString())
        assertFalse("鬱" in result, "stroke count is more than 3 away")
        assertFalse("拝" in result, "shares only one component")
        assertFalse("持" in result)
        assertTrue(result.size <= MAX_LOOKALIKES)
    }

    @Test
    fun moreComponentsRankFirstThenCloserStrokesThenCommoner() {
        val result = rankLookalikes("持", 9, candidatesFor持)
        // Three components shared: the same size first, then within that the commoner kanji.
        // 詩 has the components too but is 4 strokes away.
        assertEquals(listOf("待", "時", "特", "侍"), result.take(4))
        // Two components shared: 封 (same size), 排 (2 away), 寺 (3 away)
        assertEquals(listOf("封", "排", "寺"), result.drop(4))
    }

    @Test
    fun capsAtEight() {
        val many = (1..20).map { candidate("字$it", 2, 9, it) }
        assertEquals(MAX_LOOKALIKES, rankLookalikes("持", 9, many).size)
    }

    @Test
    fun knownPairsComeFirstThenShapes() {
        val groups = parseKnownLookalikeGroups("侍/待/持/特\n末/未\n")
        val result = rankLookalikes("持", 9, candidatesFor持, knownGroups = groups, shapes = listOf("待", "拷", "詩"))
        assertEquals(listOf("侍", "待", "特", "拷", "詩"), result)
    }

    @Test
    fun componentsOnlyStandInForKanjiThatWerentCompared() {
        val shapes = parseLookalikeShapes("# comment\n木:本未\n心:\n")
        assertEquals(mapOf("木" to listOf("本", "未"), "心" to emptyList()), shapes)
        assertEquals(emptyList(), rankLookalikes("心", 4, candidatesFor持, shapes = shapes["心"]))
        assertTrue(rankLookalikes("持", 9, candidatesFor持, shapes = shapes["持"]).isNotEmpty())
    }

    @Test
    fun onlyReadingsTheKanjiNeverHasCountAsConfusions() {
        // 待: タイ, ま.つ. 持: ジ, も.つ. まっ is まつ with its sound changed
        val counts = countConfusions(
            wrongChoices = listOf("も", "も", "まっ", "たい", "ジ"),
            ownReadings = listOf("タイ", "ま.つ"),
            others = mapOf("持" to listOf("ジ", "も.つ"), "侍" to listOf("ジ", "さむらい"), "隊" to listOf("タイ"))
        )
        assertEquals(mapOf("持" to 3, "侍" to 1), counts)
    }

    @Test
    fun knownPairsWorkWithoutAnyData() {
        val groups = parseKnownLookalikeGroups(
            """
            # comment
            末/未
            己/已/巳 # trailing comment

            """.trimIndent()
        )
        assertEquals(listOf("未"), rankLookalikes("末", null, emptyList(), knownGroups = groups))
        assertEquals(listOf("己", "巳"), rankLookalikes("已", null, emptyList(), knownGroups = groups))
    }

    @Test
    fun bundledResourceFileHasTheBriefsPairs() {
        val text = java.io.File("src/commonMain/composeResources/files/lookalike-kanji.txt")
            .takeIf { it.exists() }?.readText() ?: return
        val groups = parseKnownLookalikeGroups(text)
        val result = rankLookalikes("持", 9, emptyList(), knownGroups = groups)
        assertTrue(result.containsAll(listOf("待", "侍", "特")))
        assertEquals(setOf("晴", "清", "精", "請"), groups.first { "晴" in it }.toSet())
    }
}
