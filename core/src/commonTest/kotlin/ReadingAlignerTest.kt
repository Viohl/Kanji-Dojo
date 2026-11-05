import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.japanese.CachingReadingAligner
import ua.syt0r.kanji.core.japanese.alignReading
import ua.syt0r.kanji.core.japanese.kanjiReadingForms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadingAlignerTest {

    // As in the bundled kanji data, markers and katakana included
    private val readings = mapOf(
        "神" to listOf("かみ", "かん-", "こう-", "シン", "ジン"),
        "戸" to listOf("と", "コ"),
        "学" to listOf("まな.ぶ", "ガク"),
        "校" to listOf("キョウ", "コウ"),
        "一" to listOf("ひと-", "ひと.つ", "イチ", "イツ"),
        "月" to listOf("つき", "ガツ", "ゲツ"),
        "今" to listOf("いま", "キン", "コン"),
        "日" to listOf("-か", "-び", "ひ", "ジツ", "ニチ"),
        "大" to listOf("-おお.いに", "おお-", "おお.きい", "タイ", "ダイ"),
        "人" to listOf("-と", "-り", "ひと", "ジン", "ニン"),
        "食" to listOf("く.う", "く.らう", "た.べる", "は.む", "ショク", "ジキ"),
        "物" to listOf("もの", "もの-", "ブツ", "モツ"),
        "時" to listOf("-どき", "とき", "ジ"),
        "歯" to listOf("よわい", "は", "よわ.い", "よわい.する", "シ"),
        "質" to listOf("たち", "ただ.す", "もと", "わりふ", "シツ", "シチ", "チ"),
        "問" to listOf("と.う", "と.い", "とん", "モン"),
        "取" to listOf("と.る", "と.り", "シュ"),
    )

    private fun align(written: String, reading: String): FuriganaString =
        alignReading(written, reading) { readings[it].orEmpty() }

    private fun FuriganaString.shown(): String = compounds.joinToString("・") {
        if (it.annotation == null) it.text else "${it.text}=${it.annotation}"
    }

    @Test
    fun kobeDoesNotCrashAndHasAPart() {
        val result = align("神戸", "こうべ")
        assertTrue(result.compounds.any { it.annotation != null })
        assertEquals("神戸", result.compounds.joinToString("") { it.text })
    }

    @Test
    fun finalKuBecomesSmallTsu() = assertEquals("学=がっ・校=こう", align("学校", "がっこう").shown())

    @Test
    fun onReadingsSplitPerKanji() = assertEquals("一=いち・月=がつ", align("一月", "いちがつ").shown())

    @Test
    fun gikunIsOnePart() = assertEquals("今日=きょう", align("今日", "きょう").shown())

    @Test
    fun otonaIsOnePart() = assertEquals("大人=おとな", align("大人", "おとな").shown())

    @Test
    fun okuriganaIsCopiedThrough() = assertEquals("食=た・べる", align("食べる", "たべる").shown())

    @Test
    fun kanaBetweenRunsAnchorsBothRuns() =
        assertEquals("食=た・べ・物=もの", align("食べ物", "たべもの").shown())

    @Test
    fun voicingAppliesInsideARun() = assertEquals("時=とき・々=どき", align("時々", "ときどき").shown())

    @Test
    fun katakanaReadingIsKeptInTheAnnotation() =
        assertEquals("歯=は・ブラシ", align("歯ブラシ", "はブラシ").shown())

    @Test
    fun kanaAnchorsCompareAcrossScripts() =
        assertEquals("歯=は・ブラシ", align("歯ブラシ", "はぶらし").shown())

    @Test
    fun severalFitsFallBackToTheRun() {
        val ambiguous = alignReading("甲乙", "ああ") { listOf("あ", "ああ") }
        assertEquals("甲=あ・乙=あ", ambiguous.shown())

        val several = alignReading("甲乙", "あああ") { listOf("あ", "ああ") }
        assertEquals("甲乙=あああ", several.shown())
    }

    @Test
    fun unknownCharactersMakeOnePart() =
        assertEquals("Ｔ=てぃー・シャツ", align("Ｔシャツ", "てぃーしゃつ").shown())

    @Test
    fun ambiguousAnchorsFallBackToTheWholeWord() =
        assertEquals("甲り乙=ありありあ", alignReading("甲り乙", "ありありあ") { emptyList() }.shown())

    @Test
    fun anchorsThatDoNotMatchFallBackToTheWholeWord() =
        assertEquals("食べる=くう", align("食べる", "くう").shown())

    @Test
    fun aPartNeverStartsWithASmallKana() {
        val result = alignReading("甲乙", "きゃく") { listOf("き", "ゃく") }
        assertEquals("甲乙=きゃく", result.shown())
    }

    @Test
    fun writtenFormWithoutAnythingToReadHasNoAnnotation() {
        val result = align("もっと", "もっと")
        assertEquals(1, result.compounds.size)
        assertNull(result.compounds.single().annotation)
    }

    @Test
    fun charactersOutsideTheBasicPlaneStayWhole() {
        val result = alignReading("𠮷野", "よしの") {
            when (it) {
                "𠮷" -> listOf("よし")
                "野" -> listOf("の")
                else -> error("Split a character: $it")
            }
        }
        assertEquals("𠮷=よし・野=の", result.shown())
    }

    @Test
    fun readingFormsDropMarkersAndConvertKatakana() {
        assertEquals(listOf("た", "たべる"), kanjiReadingForms("た.べる"))
        assertEquals(listOf("まえ"), kanjiReadingForms("-まえ"))
        assertEquals(listOf("おお"), kanjiReadingForms("おお-"))
        assertEquals(listOf("ぜん"), kanjiReadingForms("ゼン"))
    }

    @Test
    fun resultsAreCached() {
        var lookups = 0
        val aligner = CachingReadingAligner { lookups++; readings[it].orEmpty() }
        val first = aligner.align("学校", "がっこう")
        val lookupsAfterFirst = lookups
        assertTrue(lookupsAfterFirst > 0)
        assertEquals(first, aligner.align("学校", "がっこう"))
        assertEquals(lookupsAfterFirst, lookups)
    }

}
