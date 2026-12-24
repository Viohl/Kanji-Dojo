import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import ua.syt0r.kanji.core.kanji_parts.KanjiPartSound
import ua.syt0r.kanji.core.kanji_parts.KanjiSoundPart
import ua.syt0r.kanji.core.kanji_parts.PlacedPart
import ua.syt0r.kanji.core.kanji_parts.nestParts
import ua.syt0r.kanji.core.kanji_parts.parsePartNames
import ua.syt0r.kanji.core.kanji_parts.parseSoundParts
import ua.syt0r.kanji.core.kanji_parts.placeParts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KanjiPartsTest {

    private fun rows(vararg rows: Triple<String, Int, Int>) =
        rows.map { (part, start, count) -> CharacterRadical("X", part, start, count) }

    private val sizes = mapOf(
        "扌" to 3, "受" to 8, "冖" to 2, "又" to 2, "丶" to 1, "弋" to 3, "戈" to 4, "口" to 3, "一" to 1, "才" to 3
    )

    private fun place(kanjiStrokes: Int, soundPart: String? = null, vararg rows: Triple<String, Int, Int>) =
        placeParts(rows(*rows), kanjiStrokes, sizes::get, soundPart)

    @Test
    fun partsInsideAPartComeUnderIt() {
        val parts = place(
            11, null,
            Triple("冖", 7, 2), Triple("受", 3, 8), Triple("扌", 0, 3), Triple("又", 9, 2)
        )
        assertEquals(
            listOf("扌" to true, "受" to true, "冖" to false, "又" to false),
            nestParts(parts).map { (part, isMain) -> part.part to isMain }
        )
    }

    @Test
    fun aPartDrawnInTwoGoesIsOnePart() {
        // 或: 戈 is one stroke, then 口 and 一, then three strokes
        val parts = place(
            8, null,
            Triple("戈", 0, 1), Triple("口", 1, 3), Triple("一", 4, 1), Triple("戈", 5, 3)
        )
        assertEquals(PlacedPart("戈", setOf(0, 5, 6, 7)), parts.single { it.part == "戈" })
        assertEquals(3, nestParts(parts).count { (_, isMain) -> isMain })
    }

    @Test
    fun ofPartsAtTheSameStrokesTheBestFitIsKept() {
        // A piece of 弋 that is the same single stroke as a dot
        val parts = place(9, null, Triple("弋", 0, 1), Triple("丶", 0, 1), Triple("口", 1, 3))
        assertEquals(listOf("丶", "口"), parts.map { it.part })
    }

    @Test
    fun ofPartsAtTheSameStrokesTheSoundPartWins() {
        val same = arrayOf(Triple("扌", 7, 3), Triple("才", 7, 3))
        assertEquals("才", place(10, "才", *same).single().part)
        assertEquals("扌", place(10, null, *same).single().part)
    }

    @Test
    fun aPartCoveringTheWholeKanjiIsDropped() {
        assertTrue(place(3, null, Triple("扌", 0, 3)).isEmpty())
    }

    @Test
    fun theFilesAreParsed() {
        assertEquals(
            mapOf("又" to listOf("right hand"), "艮" to listOf("stop", "look back")),
            parsePartNames("# comment\n又\tright hand\n\n艮\tstop; look back\nbroken line\n")
        )
        assertEquals(
            mapOf("常" to KanjiSoundPart("尚", KanjiPartSound("しょう", "じょう"))),
            parseSoundParts("# comment\n常\t尚\tしょう\tじょう\nbroken\tline\n")
        )
    }

}
