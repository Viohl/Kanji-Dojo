package ua.syt0r.kanji.core.kanji_parts

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import kotlin.math.abs

/**
 * A part of a kanji, as shown on the info screen and under an answered word.
 *
 * [names] says what it stands for inside a kanji. [isMain] is false for a part of a part: 又 inside
 * the 受 of 授. [sound] is set on the part that gives the kanji its on reading.
 */
data class KanjiPart(
    val part: String,
    val strokes: Set<Int>,
    val names: List<String>,
    val isMain: Boolean,
    val sound: KanjiPartSound? = null
)

/** The reading a part has across its kanji, and the kanji's own, both in hiragana: しょう and じょう for 常. */
data class KanjiPartSound(
    val partReading: String,
    val kanjiReading: String
)

data class KanjiSoundPart(val part: String, val sound: KanjiPartSound)

/** Lines of `part<TAB>name; name`. `#` starts a comment line. */
fun parsePartNames(text: String): Map<String, List<String>> = text.lineSequence()
    .filter { it.isNotBlank() && !it.startsWith('#') }
    .map { it.split('\t') }
    .filter { it.size == 2 }
    .associate { (part, names) -> part to names.split(';').map { it.trim() }.filter { it.isNotEmpty() } }

/** Lines of `kanji<TAB>part<TAB>the part's reading<TAB>the kanji's reading`. `#` starts a comment line. */
fun parseSoundParts(text: String): Map<String, KanjiSoundPart> = text.lineSequence()
    .filter { it.isNotBlank() && !it.startsWith('#') }
    .map { it.split('\t') }
    .filter { it.size == 4 }
    .associate { (kanji, part, partReading, kanjiReading) ->
        kanji to KanjiSoundPart(part, KanjiPartSound(partReading, kanjiReading))
    }

/** Part [part] at [strokes] of a kanji. */
data class PlacedPart(val part: String, val strokes: Set<Int>)

/**
 * The parts of a kanji from the dictionary's [rows], which list every level at once and give a part
 * drawn in two goes (戈 around 口 in 或) as separate pieces.
 *
 * - Pieces are joined until they have the part's own number of strokes, [strokesOf], if it's known.
 * - Of several parts at the same strokes one is kept: [soundPart], or the one whose own size fits best.
 * - A part covering the whole kanji is dropped: it's the kanji itself under another form.
 */
fun placeParts(
    rows: List<CharacterRadical>,
    kanjiStrokes: Int,
    strokesOf: (String) -> Int?,
    soundPart: String? = null
): List<PlacedPart> {
    val placed = rows.groupBy { it.radical }.flatMap { (part, partRows) ->
        val pieces = partRows.sortedBy { it.startPosition }
            .map { (it.startPosition until it.startPosition + it.strokesCount).toSet() }
        val size = strokesOf(part) ?: pieces.maxOf { it.size }
        joinPieces(pieces, size).map { PlacedPart(part, it) }
    }

    fun misfit(part: PlacedPart): Int = abs((strokesOf(part.part) ?: part.strokes.size) - part.strokes.size)

    return placed
        .filter { it.strokes.size < kanjiStrokes }
        .groupBy { it.strokes }
        .values
        .map { same -> same.find { it.part == soundPart } ?: same.minBy(::misfit) }
        .sortedWith(compareBy<PlacedPart> { it.strokes.min() }.thenByDescending { it.strokes.size })
}

private fun joinPieces(pieces: List<Set<Int>>, size: Int): List<Set<Int>> {
    val whole = mutableListOf<Set<Int>>()
    var pending = emptySet<Int>()
    pieces.forEach { piece ->
        if (piece.size >= size) {
            whole += piece
        } else {
            pending = pending + piece
            if (pending.size >= size) {
                whole += pending
                pending = emptySet()
            }
        }
    }
    return if (pending.isEmpty()) whole else whole + setOf(pending)
}

/** [parts] with each main part followed by the parts inside it. A main part is inside no other. */
fun nestParts(parts: List<PlacedPart>): List<Pair<PlacedPart, Boolean>> {
    fun PlacedPart.isInside(other: PlacedPart) =
        other.strokes.size > strokes.size && other.strokes.containsAll(strokes)

    val main = parts.filter { part -> parts.none { part.isInside(it) } }
    val listed = mutableSetOf<PlacedPart>()
    return main.flatMap { mainPart ->
        val inside = parts.filter { it.isInside(mainPart) && listed.add(it) }
        listOf(mainPart to true) + inside.map { it to false }
    }
}

/**
 * The parts of kanji with their names and the part that gives the sound.
 *
 * The dictionary has no names for parts, only the meanings of the kanji each part happens to be:
 * nothing at all for ⺤, "kettle lid radical (no. 8)" for 亠, "or again" for the hand 又. So names come
 * from `component-names.txt`, and only a part that isn't there falls back to the dictionary.
 *
 * @param namesText contents of `component-names.txt`, read when first needed
 * @param soundsText contents of `component-sounds.txt`, read when first needed
 */
class KanjiPartsSource(
    private val appDataRepository: AppDataRepository,
    private val namesText: suspend () -> String,
    private val soundsText: suspend () -> String
) {

    companion object {
        /** Without the bundled files: names from the dictionary alone, and no sound parts. */
        fun fromDictionary(appDataRepository: AppDataRepository) =
            KanjiPartsSource(appDataRepository, namesText = { "" }, soundsText = { "" })
    }

    private var names: Map<String, List<String>>? = null
    private var soundParts: Map<String, KanjiSoundPart>? = null

    suspend fun getParts(kanji: String): List<KanjiPart> {
        val rows = appDataRepository.getRadicalsInCharacter(kanji).filter { it.radical != kanji }
        if (rows.isEmpty()) return emptyList()

        val soundPart = getSoundParts()[kanji]
        val sizes = rows.map { it.radical }.distinct()
            .associateWith { part -> appDataRepository.getStrokeCount(part).takeIf { it > 0 } }
        val kanjiStrokes = appDataRepository.getStrokeCount(kanji).takeIf { it > 0 } ?: Int.MAX_VALUE

        val nested = nestParts(placeParts(rows, kanjiStrokes, sizes::get, soundPart?.part))
        // A part can be there twice; one mark is enough
        val markedIndex = nested.indexOfFirst { (part, _) -> part.part == soundPart?.part }
        return nested.mapIndexed { index, (part, isMain) ->
            KanjiPart(
                part = part.part,
                strokes = part.strokes,
                names = getNames(part.part),
                isMain = isMain,
                sound = soundPart?.sound.takeIf { index == markedIndex }
            )
        }
    }

    private suspend fun getNames(part: String): List<String> =
        (names ?: read(namesText, ::parsePartNames).also { names = it })[part]
            ?: appDataRepository.getMeanings(part)

    private suspend fun getSoundParts(): Map<String, KanjiSoundPart> =
        soundParts ?: read(soundsText, ::parseSoundParts).also { soundParts = it }

    private suspend fun <T> read(text: suspend () -> String, parse: (String) -> Map<String, T>): Map<String, T> =
        runCatching { parse(text()) }.getOrDefault(emptyMap())

}
