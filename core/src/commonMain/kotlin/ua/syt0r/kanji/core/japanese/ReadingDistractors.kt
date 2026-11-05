package ua.syt0r.kanji.core.japanese

import ua.syt0r.kanji.core.app_data.data.ReadingType

/** Kanji that look like a given kanji. Their readings become options; Phase 5 supplies a real one. */
interface LookalikeKanjiSource {
    suspend fun getLookalikes(kanji: String): List<String>
}

object NoLookalikeKanjiSource : LookalikeKanjiSource {
    override suspend fun getLookalikes(kanji: String): List<String> = emptyList()
}

/** Where wrong options come from, each in the order they should be preferred. */
data class ReadingDistractorSources(
    /** Readings chosen wrongly for this part of this word before. */
    val pastWrongChoices: List<String> = emptyList(),
    /** The kanji's other readings, see [partReadingCandidates]. */
    val kanjiReadings: List<String> = emptyList(),
    val lookalikeReadings: List<String> = emptyList(),
    /** Readings of kanji sharing a component, common kanji first. */
    val sharedComponentReadings: List<String> = emptyList(),
    /** Last resort: random readings from the dictionary, of the same length. */
    val randomReadings: List<String> = emptyList()
)

/**
 * Up to [count] wrong options for a part of a word, in hiragana and without duplicates, in order of
 * preference. A reading the word really has is never offered: for 月 in 一月 (いちがつ), げつ is left
 * out if いちげつ is also among [otherWordReadings], which is the same word's other kana readings.
 *
 * @param prefix the word's reading before this part
 * @param suffix the word's reading after this part
 */
fun generateReadingDistractors(
    correctReading: String,
    sources: ReadingDistractorSources,
    prefix: String = "",
    suffix: String = "",
    otherWordReadings: List<String> = emptyList(),
    count: Int = READING_DISTRACTORS_COUNT
): List<String> {
    val correct = correctReading.katakanaToHiraganaText()
    val wordReadings = otherWordReadings.map { it.katakanaToHiraganaText() }.toSet() +
            (prefix + correct + suffix).katakanaToHiraganaText()

    val kanjiReadings = sources.kanjiReadings.map { it.katakanaToHiraganaText() }

    val candidates = sequenceOf(
        sources.pastWrongChoices.asSequence(),
        correct.readingSoundVariants().asSequence(),
        kanjiReadings.asSequence(),
        kanjiReadings.asSequence().flatMap { it.readingSoundVariants() },
        sources.lookalikeReadings.asSequence(),
        sources.sharedComponentReadings.asSequence(),
        sources.randomReadings.asSequence()
    ).flatten()

    return candidates
        .map { it.katakanaToHiraganaText() }
        .filter { it.isHiraganaReading() }
        .filter { it != correct }
        .filter { (prefix + it + suffix).katakanaToHiraganaText() !in wordReadings }
        .distinct()
        .take(count)
        .toList()
}

const val READING_DISTRACTORS_COUNT = 7

private const val MAX_RUN_COMBINATIONS = 16

/**
 * The readings a part could be mistaken for. For one kanji: its on readings, its kun stems, then the
 * full kun forms, leaving out one that only repeats the okurigana already shown (けす for 消 in 消す).
 * For a run of kanji: the kanji's readings joined up (たいじん for 大人).
 *
 * @param partReadings the bundled readings of each of the part's characters
 * @param correctReading the part's reading
 * @param followingKana the kana written straight after the part
 */
fun partReadingCandidates(
    partReadings: List<Map<String, ReadingType>>,
    correctReading: String,
    followingKana: String
): List<String> {
    fun Map<String, ReadingType>.ordered(): List<String> =
        entries.sortedBy { it.value != ReadingType.ON }.map { it.key }

    partReadings.singleOrNull()?.let { readings ->
        val forms = readings.ordered().map { kanjiReadingForms(it) }
        val redundant = (correctReading + followingKana).katakanaToHiraganaText()
        return (forms.map { it.first() } + forms.flatMap { it.drop(1) })
            .filter { it != redundant }
            .distinct()
    }

    return partReadings
        .map { readings -> readings.ordered().map { kanjiReadingForms(it).first() }.distinct() }
        .fold(listOf("")) { combinations, readings ->
            combinations.flatMap { start -> readings.map { start + it } }.take(MAX_RUN_COMBINATIONS)
        }
        .filter { it.isNotEmpty() }
}
