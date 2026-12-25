package ua.syt0r.kanji.core.japanese

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.LookalikeCandidate
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import kotlin.math.abs

const val MAX_LOOKALIKES = 8
private const val MAX_STROKE_DIFFERENCE = 3

/** Lines of `a/b/c`, which make each of the kanji a lookalike of the others. `#` starts a comment. */
fun parseKnownLookalikeGroups(text: String): List<List<String>> = text.lineSequence()
    .map { it.substringBefore('#').trim() }
    .filter { it.isNotEmpty() }
    .map { line -> line.split('/').map { it.trim() }.filter { it.isNotEmpty() } }
    .filter { it.size > 1 }
    .toList()

/** Lines of `kanji:lookalikes`, closest first. A kanji with none has nothing after the colon. */
fun parseLookalikeShapes(text: String): Map<String, List<String>> = text.lineSequence()
    .map { it.substringBefore('#').trim() }
    .filter { ':' in it }
    .associate { line -> line.substringBefore(':') to line.substringAfter(':').splitToCharacters() }

/**
 * Lookalikes of [kanji], best first, at most [cap], without repeats. In order:
 * 1. kanji in the same group of [knownGroups];
 * 2. [shapes]: the kanji drawn most like it, closest first. When it isn't among the compared kanji
 *    (null), [components] stand in: kanji sharing at least two components whose stroke count is within
 *    three of [kanjiStrokes], the most components shared first, then the closest in strokes, then the
 *    most common.
 */
fun rankLookalikes(
    kanji: String,
    kanjiStrokes: Int?,
    components: List<LookalikeCandidate>,
    knownGroups: List<List<String>> = emptyList(),
    shapes: List<String>? = null,
    cap: Int = MAX_LOOKALIKES
): List<String> {
    val known = knownGroups.filter { kanji in it }.flatten()
    val similar = shapes ?: components
        .filter { it.sharedComponents >= 2 }
        .filter { kanjiStrokes == null || abs(it.strokes - kanjiStrokes) <= MAX_STROKE_DIFFERENCE }
        .sortedWith(
            compareByDescending<LookalikeCandidate> { it.sharedComponents }
                .thenBy { if (kanjiStrokes == null) 0 else abs(it.strokes - kanjiStrokes) }
                .thenBy { it.frequency ?: Int.MAX_VALUE }
        )
        .map { it.kanji }

    return (known + similar)
        .filter { it != kanji }
        .distinct()
        .take(cap)
}

/**
 * How often each of [others] was mistaken for a kanji, going by the wrong readings picked for it: a
 * reading counts for the others that are read that way. One the kanji itself can have in another word,
 * also with its sound changed, says nothing about looks, so it is left out.
 */
fun countConfusions(
    wrongChoices: List<String>,
    ownReadings: Collection<String>,
    others: Map<String, Collection<String>>
): Map<String, Int> {
    val own = ownReadings.flatMap { kanjiReadingForms(it) }
        .flatMap { listOf(it) + it.compoundSoundChangeForms() }
        .toSet()
    val choiceCounts = wrongChoices.map { normalizeTypedReading(it) }
        .filter { it.isNotEmpty() && it !in own }
        .groupingBy { it }.eachCount()
    if (choiceCounts.isEmpty()) return emptyMap()
    return others
        .mapValues { (_, readings) ->
            val forms = readings.flatMap { kanjiReadingForms(it) }.toSet()
            choiceCounts.filterKeys { it in forms }.values.sum()
        }
        .filterValues { it > 0 }
}

/** Kanji that look like a given kanji. Their readings become options in the reading picker. */
interface LookalikeKanjiSource {
    suspend fun getLookalikes(kanji: String): List<String>
}

object NoLookalikeKanjiSource : LookalikeKanjiSource {
    override suspend fun getLookalikes(kanji: String): List<String> = emptyList()
}

/**
 * [rankLookalikes], with the ones mistaken for the kanji before moved to the front, most often first.
 *
 * @param knownGroupsText contents of the resource file of well-known pairs, read when first needed
 * @param shapesText contents of the resource file of kanji drawn alike, read when first needed
 */
class DefaultLookalikeKanjiSource(
    private val appDataRepository: AppDataRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val knownGroupsText: suspend () -> String,
    private val shapesText: suspend () -> String
) : LookalikeKanjiSource {

    private var knownGroups: List<List<String>>? = null
    private var shapes: Map<String, List<String>>? = null

    override suspend fun getLookalikes(kanji: String): List<String> {
        val shapes = getShapes()[kanji]
        val lookalikes = rankLookalikes(
            kanji = kanji,
            kanjiStrokes = appDataRepository.getStrokeCount(kanji).takeIf { it > 0 },
            components = if (shapes == null) appDataRepository.getLookalikeCandidates(kanji) else emptyList(),
            knownGroups = getKnownGroups(),
            shapes = shapes
        )
        val confusions = getConfusions(kanji, lookalikes)
        return lookalikes.sortedByDescending { confusions[it] ?: 0 }
    }

    private suspend fun getKnownGroups(): List<List<String>> = knownGroups
        ?: runCatching { parseKnownLookalikeGroups(knownGroupsText()) }
            .getOrDefault(emptyList())
            .also { knownGroups = it }

    private suspend fun getShapes(): Map<String, List<String>> = shapes
        ?: runCatching { parseLookalikeShapes(shapesText()) }
            .getOrDefault(emptyMap())
            .also { shapes = it }

    private suspend fun getConfusions(kanji: String, lookalikes: List<String>): Map<String, Int> {
        val wrongChoices = reviewHistoryRepository.getWrongAnswersForPart(kanji).map { it.chosenAnswer }
        if (wrongChoices.isEmpty()) return emptyMap()
        return countConfusions(
            wrongChoices = wrongChoices,
            ownReadings = appDataRepository.getReadings(kanji).keys,
            others = lookalikes.associateWith { appDataRepository.getReadings(it).keys }
        )
    }

}
