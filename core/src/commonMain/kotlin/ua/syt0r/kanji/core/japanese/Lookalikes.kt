package ua.syt0r.kanji.core.japanese

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.LookalikeCandidate
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import kotlin.math.abs

const val MAX_LOOKALIKES = 8
private const val MAX_STROKE_DIFFERENCE = 3
private const val CONFUSION_POOL_SIZE = 300

/** Lines of `a/b/c`, which make each of the kanji a lookalike of the others. `#` starts a comment. */
fun parseKnownLookalikeGroups(text: String): List<List<String>> = text.lineSequence()
    .map { it.substringBefore('#').trim() }
    .filter { it.isNotEmpty() }
    .map { line -> line.split('/').map { it.trim() }.filter { it.isNotEmpty() } }
    .filter { it.size > 1 }
    .toList()

/**
 * Lookalikes of [kanji], best first, at most [cap], without repeats. In order:
 * 1. [confusions]: kanji the user has mistaken it for, most often first;
 * 2. kanji in the same group of [knownGroups];
 * 3. [components]: kanji sharing at least two components whose stroke count is within three of
 *    [kanjiStrokes], the most components shared first, then the closest in strokes, then the most common.
 */
fun rankLookalikes(
    kanji: String,
    kanjiStrokes: Int?,
    components: List<LookalikeCandidate>,
    confusions: List<String> = emptyList(),
    knownGroups: List<List<String>> = emptyList(),
    cap: Int = MAX_LOOKALIKES
): List<String> {
    val known = knownGroups.filter { kanji in it }.flatten()
    val byComponents = components
        .filter { it.sharedComponents >= 2 }
        .filter { kanjiStrokes == null || abs(it.strokes - kanjiStrokes) <= MAX_STROKE_DIFFERENCE }
        .sortedWith(
            compareByDescending<LookalikeCandidate> { it.sharedComponents }
                .thenBy { if (kanjiStrokes == null) 0 else abs(it.strokes - kanjiStrokes) }
                .thenBy { it.frequency ?: Int.MAX_VALUE }
        )
        .map { it.kanji }

    return (confusions + known + byComponents)
        .filter { it != kanji }
        .distinct()
        .take(cap)
}

/** Kanji that look like a given kanji. Their readings become options in the reading picker. */
interface LookalikeKanjiSource {
    suspend fun getLookalikes(kanji: String): List<String>
}

object NoLookalikeKanjiSource : LookalikeKanjiSource {
    override suspend fun getLookalikes(kanji: String): List<String> = emptyList()
}

/**
 * @param knownGroupsText contents of the resource file of well-known pairs, read when first needed
 */
class DefaultLookalikeKanjiSource(
    private val appDataRepository: AppDataRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val knownGroupsText: suspend () -> String
) : LookalikeKanjiSource {

    private var knownGroups: List<List<String>>? = null

    override suspend fun getLookalikes(kanji: String): List<String> = rankLookalikes(
        kanji = kanji,
        kanjiStrokes = appDataRepository.getStrokeCount(kanji).takeIf { it > 0 },
        components = appDataRepository.getLookalikeCandidates(kanji),
        confusions = getConfusions(kanji),
        knownGroups = getKnownGroups()
    )

    private suspend fun getKnownGroups(): List<List<String>> = knownGroups
        ?: runCatching { parseKnownLookalikeGroups(knownGroupsText()) }
            .getOrDefault(emptyList())
            .also { knownGroups = it }

    /**
     * A wrong reading picked for [kanji] that is a reading of another kanji sharing a component with
     * it counts as a confusion with that kanji. Most often confused first.
     */
    private suspend fun getConfusions(kanji: String): List<String> {
        val wrongChoices = reviewHistoryRepository.getWrongAnswersForPart(kanji)
            .map { normalizeTypedReading(it.chosenAnswer) }
            .filter { it.isNotEmpty() }
        if (wrongChoices.isEmpty()) return emptyList()

        val choiceCounts = wrongChoices.groupingBy { it }.eachCount()
        val scores = mutableMapOf<String, Int>()
        appDataRepository.getKanjiSharingRadicals(kanji, CONFUSION_POOL_SIZE).forEach { other ->
            val forms = appDataRepository.getReadings(other).keys
                .flatMap { kanjiReadingForms(it) }
                .toSet()
            val score = choiceCounts.filterKeys { it in forms }.values.sum()
            if (score > 0) scores[other] = score
        }
        return scores.entries.sortedByDescending { it.value }.map { it.key }
    }

}
