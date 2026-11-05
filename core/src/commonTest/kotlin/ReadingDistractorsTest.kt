import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.japanese.ReadingDistractorSources
import ua.syt0r.kanji.core.japanese.generateReadingDistractors
import ua.syt0r.kanji.core.japanese.isHiraganaReading
import ua.syt0r.kanji.core.japanese.partReadingCandidates
import ua.syt0r.kanji.core.japanese.readingSoundVariants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReadingDistractorsTest {

    private val on = ReadingType.ON
    private val kun = ReadingType.KUN

    private val mae = mapOf("-まえ" to kun, "まえ" to kun, "ゼン" to on)
    private val toki = mapOf("-どき" to kun, "とき" to kun, "ジ" to on)
    private val kesu = mapOf("き.える" to kun, "け.す" to kun, "ショウ" to on)

    private fun distractors(
        correct: String,
        readings: Map<String, ReadingType>,
        followingKana: String = "",
        prefix: String = "",
        suffix: String = "",
        otherWordReadings: List<String> = emptyList(),
        pastWrongChoices: List<String> = emptyList(),
        sharedComponentReadings: List<String> = emptyList(),
        randomReadings: List<String> = emptyList(),
    ) = generateReadingDistractors(
        correctReading = correct,
        sources = ReadingDistractorSources(
            pastWrongChoices = pastWrongChoices,
            kanjiReadings = partReadingCandidates(listOf(readings), correct, followingKana),
            sharedComponentReadings = sharedComponentReadings,
            randomReadings = randomReadings
        ),
        prefix = prefix,
        suffix = suffix,
        otherWordReadings = otherWordReadings
    )

    @Test
    fun zenInGozen() {
        val options = distractors("ぜん", mae, prefix = "ご")
        assertTrue(options.containsAll(listOf("ぜ", "せん", "まえ")), "$options")
    }

    @Test
    fun jiForTime() {
        val options = distractors("じ", toki)
        assertTrue(options.containsAll(listOf("し", "とき")), "$options")
    }

    @Test
    fun noOptionIsKatakanaOrTheCorrectReading() {
        listOf(
            distractors("ぜん", mae, randomReadings = listOf("テレビ", "ゼン", "ぜん")),
            distractors("じ", toki, randomReadings = listOf("ジ", "シャツ")),
            distractors("け", kesu, followingKana = "す"),
        ).forEach { options ->
            assertTrue(options.all { it.isHiraganaReading() }, "$options")
            assertFalse(options.contains("ぜん") && options.contains("ゼン"))
        }
        assertFalse(distractors("ぜん", mae).contains("ぜん"))
    }

    @Test
    fun atMostSevenWithoutDuplicates() {
        val options = distractors("しょう", kesu, pastWrongChoices = listOf("じょう", "じょう"))
        assertEquals(7, options.size)
        assertEquals(options.distinct(), options)
    }

    @Test
    fun orderOfPreference() {
        val options = generateReadingDistractors(
            correctReading = "か",
            sources = ReadingDistractorSources(
                pastWrongChoices = listOf("ふ"),
                kanjiReadings = listOf("み"),
                lookalikeReadings = listOf("ろ"),
                sharedComponentReadings = listOf("ぬ"),
                randomReadings = listOf("ね")
            ),
            count = 100
        )
        assertEquals("ふ", options.first())
        assertEquals("が", options[1])
        val positions = listOf("み", "ろ", "ぬ", "ね").map { options.indexOf(it) }
        assertEquals(positions.sorted(), positions)
        assertTrue(positions.none { it < 0 })
    }

    @Test
    fun pastWrongChoicesComeFirstOnlyIfUsable() {
        val options = distractors("じ", toki, pastWrongChoices = listOf("し", "abc", "ジ", "とき"))
        assertEquals(listOf("し", "とき"), options.take(2))
        assertFalse(options.contains("abc"))
    }

    @Test
    fun randomReadingsWaitForEverythingElse() {
        val full = distractors("しょう", kesu, randomReadings = listOf("ぬの"))
        assertFalse(full.contains("ぬの"))

        val sparse = generateReadingDistractors(
            correctReading = "ん",
            sources = ReadingDistractorSources(randomReadings = listOf("ぬ"))
        )
        assertEquals(listOf("ぬ"), sparse)
    }

    @Test
    fun anotherReadingOfTheWordIsNotOffered() {
        // 一月 is also read いちげつ and ひとつき
        val tsuki = mapOf("つき" to kun, "ガツ" to on, "ゲツ" to on)
        val options = distractors(
            correct = "がつ",
            readings = tsuki,
            prefix = "いち",
            otherWordReadings = listOf("いちげつ", "ひとつき")
        )
        assertFalse(options.contains("げつ"), "$options")
        assertTrue(options.contains("つき"), "ひとつき doesn't start with いち: $options")

        val wholeWord = generateReadingDistractors(
            correctReading = "きょう",
            sources = ReadingDistractorSources(kanjiReadings = listOf("こんにち", "こんじつ")),
            otherWordReadings = listOf("こんにち")
        )
        assertFalse(wholeWord.contains("こんにち"))
        assertTrue(wholeWord.contains("こんじつ"))
    }

    @Test
    fun okuriganaAlreadyShownIsNotRepeatedInAnOption() {
        val options = partReadingCandidates(listOf(kesu), "け", "す")
        assertEquals(listOf("しょう", "き", "け", "きえる"), options)
    }

    @Test
    fun runsJoinTheirKanjisReadings() {
        val options = partReadingCandidates(
            listOf(mapOf("タイ" to on, "おお.きい" to kun), mapOf("ジン" to on, "ひと" to kun)),
            "おとな",
            ""
        )
        assertTrue(options.containsAll(listOf("たいじん", "おおひと")), "$options")
    }

    @Test
    fun soundVariants() {
        fun variants(reading: String) = reading.readingSoundVariants()

        assertTrue(variants("か").contains("が"))
        assertTrue(variants("が").contains("か"))
        assertTrue(variants("は").containsAll(listOf("ば", "ぱ")))
        assertTrue(variants("ぱ").containsAll(listOf("は", "ば")))
        assertTrue(variants("ば").containsAll(listOf("は", "ぱ")))

        assertTrue(variants("しょ").contains("しょう"))
        assertTrue(variants("しょう").contains("しょ"))
        assertTrue(variants("こ").contains("こう"))
        assertTrue(variants("こう").contains("こ"))
        assertTrue(variants("ゆ").contains("ゆう"))
        assertTrue(variants("ゆう").contains("ゆ"))

        assertTrue(variants("がっ").contains("が"))
        assertTrue(variants("が").contains("がっ"))

        assertTrue(variants("きょ").containsAll(listOf("きゅ", "きゃ")))
        assertTrue(variants("きゅ").containsAll(listOf("きょ", "きゃ")))

        assertTrue(variants("がく").contains("がっ"))
    }

    @Test
    fun soundVariantsStayPronounceable() {
        val variants = listOf("がつ", "きょう", "まえ", "こうべ", "しつ").flatMap { it.readingSoundVariants() }
        listOf("がつう", "がつっ", "がつん", "きょうう", "きゃう", "まえい", "まえっ", "まえん", "こうべい")
            .forEach { assertFalse(variants.contains(it), it) }
    }

}
