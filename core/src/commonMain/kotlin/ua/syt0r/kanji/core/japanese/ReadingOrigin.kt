package ua.syt0r.kanji.core.japanese

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.app_data.data.ReadingType

/** Whether a part of a word is read with its kanji's on reading (音読み) or kun reading (訓読み). */
enum class ReadingOrigin { ON, KUN, UNKNOWN }

private const val REPEAT_MARK = "々"

private enum class PartMatch { OnOnly, KunOnly, Both, Neither }

/**
 * Labels each part of a word ([compounds], as the reading picker builds them: dictionary furigana or
 * [alignReading]) as [ReadingOrigin.ON] or [ReadingOrigin.KUN], going by its kanji's bundled
 * readings ([kanjiReadings], raw: `ガク`, `まな.ぶ`, `-び`):
 *
 * 1. a part covering one kanji is ON if it is one of the kanji's on readings, with the sound changes
 *    the aligner allows (voicing after the first part, a final っ, a long vowel);
 * 2. it is KUN if it is one of the kun readings, compared on the part before `.`;
 * 3. one that is both is ON when another part of the word is unambiguously ON, otherwise KUN;
 * 4. 々 takes the label of the kanji it repeats;
 * 5. a part covering several kanji (今日, 大人), or matching neither, is UNKNOWN.
 *
 * Kana parts (okurigana) get null. The result has one entry per compound.
 */
fun classifyReadingParts(
    compounds: List<FuriganaStringCompound>,
    kanjiReadings: (String) -> Map<String, ReadingType>
): List<ReadingOrigin?> {
    val matches: List<PartMatch?> = compounds.mapIndexed { index, compound ->
        val annotation = compound.annotation ?: return@mapIndexed null
        val characters = compound.text.splitToCharacters()
        if (characters.size != 1 || characters.single() == REPEAT_MARK) return@mapIndexed null
        matchPart(
            spoken = annotation.katakanaToHiraganaText(),
            readings = kanjiReadings(characters.single()),
            startsWord = index == 0
        )
    }

    val wordHasOnPart = matches.any { it == PartMatch.OnOnly }

    val origins = MutableList(compounds.size) { index ->
        val compound = compounds[index]
        when {
            compound.annotation == null -> null
            compound.text.splitToCharacters().size != 1 -> ReadingOrigin.UNKNOWN
            else -> when (matches[index]) {
                PartMatch.OnOnly -> ReadingOrigin.ON
                PartMatch.KunOnly -> ReadingOrigin.KUN
                PartMatch.Both -> if (wordHasOnPart) ReadingOrigin.ON else ReadingOrigin.KUN
                PartMatch.Neither -> ReadingOrigin.UNKNOWN
                null -> null // 々, below
            }
        }
    }

    compounds.forEachIndexed { index, compound ->
        if (compound.annotation != null && compound.text == REPEAT_MARK) {
            val repeated = compounds.getOrNull(index - 1)
            origins[index] = if (repeated != null && repeated.text.splitToCharacters().size == 1) {
                origins[index - 1] ?: ReadingOrigin.UNKNOWN
            } else {
                ReadingOrigin.UNKNOWN
            }
        }
    }

    return origins
}

private fun matchPart(
    spoken: String,
    readings: Map<String, ReadingType>,
    startsWord: Boolean
): PartMatch {
    fun matchesAny(type: ReadingType, clean: (String) -> String): Boolean = readings
        .filterValues { it == type }
        .keys
        .map(clean)
        .filter { it.isNotEmpty() }
        .any { spoken in it.alignmentForms(allowVoicing = !startsWord) }

    val isOn = matchesAny(ReadingType.ON) { it.cleanKanjiReading() }
    // Okurigana are separate parts, so only the stem is compared
    val isKun = matchesAny(ReadingType.KUN) { it.cleanKanjiReading().substringBefore('.') }

    return when {
        isOn && isKun -> PartMatch.Both
        isOn -> PartMatch.OnOnly
        isKun -> PartMatch.KunOnly
        else -> PartMatch.Neither
    }
}

private fun String.cleanKanjiReading(): String = replace("-", "").katakanaToHiraganaText()

/** [classifyReadingParts] with its results kept in memory, since the kanji lookups go to the database. */
class CachingReadingClassifier(
    private val kanjiReadings: (String) -> Map<String, ReadingType>
) {

    private val cache =
        MutableStateFlow<Map<List<FuriganaStringCompound>, List<ReadingOrigin?>>>(emptyMap())

    fun classify(compounds: List<FuriganaStringCompound>): List<ReadingOrigin?> {
        cache.value[compounds]?.let { return it }
        val origins = classifyReadingParts(compounds, kanjiReadings)
        cache.update { it + (compounds to origins) }
        return origins
    }

}
