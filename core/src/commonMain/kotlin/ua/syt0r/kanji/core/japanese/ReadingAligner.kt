package ua.syt0r.kanji.core.japanese

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound

private const val KANA_REPEAT_MARK = "々"
private val SMALL_KE_READINGS = listOf("か", "が", "こ", "け")

/** Kana copied through literally, other than the counter ヶ, which is read like a kanji. */
private fun Char.isWrittenAsKana(): Boolean =
    (this in 'ぁ'..'ゖ' || this in 'ァ'..'ヺ' || this == 'ー' || this == 'ゝ' || this == 'ゞ' ||
            this == 'ヽ' || this == 'ヾ' || this == '・') && this != 'ヶ' && this != 'ヵ'

/** True if the written form has anything to be read: a kanji, or a letter like the Ｔ of Ｔシャツ. */
fun String.hasCharactersToRead(): Boolean = any { !it.isWrittenAsKana() && !it.isWhitespace() }

private sealed interface WrittenSegment {
    val text: String

    data class Kana(override val text: String) : WrittenSegment {
        // ・ is written but not read
        val spoken: String = text.replace("・", "").katakanaToHiraganaText()
    }

    data class Run(override val text: String) : WrittenSegment {
        val characters: List<String> = text.splitToCharacters()
    }
}

/** Splits into characters, keeping those outside the basic plane whole. */
fun String.splitToCharacters(): List<String> = buildList {
    var index = 0
    val text = this@splitToCharacters
    while (index < text.length) {
        val end = if (text[index].isHighSurrogate() && index + 1 < text.length) index + 2 else index + 1
        add(text.substring(index, end))
        index = end
    }
}

private fun String.toWrittenSegments(): List<WrittenSegment> = buildList {
    val current = StringBuilder()
    var currentIsKana = false
    fun flush() {
        if (current.isEmpty()) return
        add(
            if (currentIsKana) WrittenSegment.Kana(current.toString())
            else WrittenSegment.Run(current.toString())
        )
        current.clear()
    }
    this@toWrittenSegments.forEach { char ->
        val isKana = char.isWrittenAsKana()
        if (isKana != currentIsKana) flush()
        currentIsKana = isKana
        current.append(char)
    }
    flush()
}

/**
 * Splits [reading] over [written] to make furigana:
 * 1. kana in the written form are copied through and anchor the split;
 * 2. each run of kanji is split per kanji using its readings from [kanjiReadings], allowing voicing
 *    of the first mora, a final つ/く/ち/き becoming っ, and long-vowel differences;
 * 3. a run with exactly one such split gets one part per kanji; a run with none or several is one
 *    part with the run's whole reading.
 *
 * If the kana anchors don't place the runs unambiguously, the whole word is one part, since any
 * finer split would be a guess. A written form with nothing to read gets no annotation.
 *
 * The written text is always kept exactly, so the compounds join up to [written].
 */
fun alignReading(
    written: String,
    reading: String,
    kanjiReadings: (String) -> List<String>
): FuriganaString {
    if (!written.hasCharactersToRead()) return FuriganaString(listOf(FuriganaStringCompound(written)))

    val wholeWord = FuriganaString(listOf(FuriganaStringCompound(written, reading)))
    val segments = written.toWrittenSegments()
    val spokenReading = reading.katakanaToHiraganaText()

    val anchorSplits = findAnchorSplits(segments, spokenReading)
    val runForms = RunForms(kanjiReadings)

    val split = when {
        anchorSplits.isEmpty() -> return wholeWord
        anchorSplits.size == 1 -> anchorSplits.single()
        else -> anchorSplits
            .filter { candidate ->
                segments.indices.all { index ->
                    val segment = segments[index]
                    segment !is WrittenSegment.Run || runForms.perKanjiSplits(
                        run = segment,
                        runReading = spokenReading.substring(candidate[index]),
                        startsWord = index == 0
                    ).isNotEmpty()
                }
            }
            .singleOrNull()
            ?: return wholeWord
    }

    val compounds = segments.flatMapIndexed { index, segment ->
        val range = split[index]
        when (segment) {
            is WrittenSegment.Kana -> listOf(FuriganaStringCompound(segment.text))
            is WrittenSegment.Run -> {
                val fits = runForms.perKanjiSplits(
                    run = segment,
                    runReading = spokenReading.substring(range),
                    startsWord = index == 0
                )
                val fit = fits.singleOrNull()
                if (fit == null || segment.characters.size == 1) {
                    listOf(FuriganaStringCompound(segment.text, reading.substring(range)))
                } else {
                    // From the original reading, which may be in katakana
                    var position = range.first
                    segment.characters.zip(fit).map { (character, part) ->
                        val annotation = reading.substring(position, position + part.length)
                        position += part.length
                        FuriganaStringCompound(character, annotation)
                    }
                }
            }
        }
    }
    return FuriganaString(compounds)
}

/** Every way to place the runs given the kana anchors: for each one, a range per segment. */
private fun findAnchorSplits(
    segments: List<WrittenSegment>,
    reading: String
): List<List<IntRange>> {
    val results = mutableListOf<List<IntRange>>()

    fun place(segmentIndex: Int, position: Int, ranges: List<IntRange>) {
        if (segmentIndex == segments.size) {
            if (position == reading.length) results.add(ranges)
            return
        }
        when (val segment = segments[segmentIndex]) {
            is WrittenSegment.Kana -> {
                if (reading.startsWith(segment.spoken, position)) {
                    val end = position + segment.spoken.length
                    place(segmentIndex + 1, end, ranges + listOf(position until end))
                }
            }

            is WrittenSegment.Run -> {
                if (position >= reading.length || reading[position].isNonInitialKana()) return
                for (end in position + 1..reading.length) {
                    place(segmentIndex + 1, end, ranges + listOf(position until end))
                }
            }
        }
    }

    place(0, 0, emptyList())
    return results
}

private class RunForms(private val kanjiReadings: (String) -> List<String>) {

    private fun readingsOf(character: String, previous: String?): List<String> = when {
        character == "ヶ" || character == "ヵ" -> SMALL_KE_READINGS
        character == KANA_REPEAT_MARK && previous != null -> readingsOf(previous, null)
        else -> kanjiReadings(character).flatMap { kanjiReadingForms(it) }.distinct()
    }

    /** The distinct ways to split [runReading] so that each kanji gets one of its readings. */
    fun perKanjiSplits(
        run: WrittenSegment.Run,
        runReading: String,
        startsWord: Boolean
    ): List<List<String>> {
        val characters = run.characters
        val results = linkedSetOf<List<String>>()

        fun split(characterIndex: Int, position: Int, parts: List<String>) {
            if (characterIndex == characters.size) {
                if (position == runReading.length) results.add(parts)
                return
            }
            val forms = readingsOf(characters[characterIndex], characters.getOrNull(characterIndex - 1))
                .flatMap { it.alignmentForms(allowVoicing = characterIndex > 0 || !startsWord) }
                .toSet()
            forms.forEach { form ->
                if (!form.first().isNonInitialKana() && runReading.startsWith(form, position)) {
                    split(characterIndex + 1, position + form.length, parts + form)
                }
            }
        }

        split(0, 0, emptyList())
        return results.toList()
    }

}

/** [alignReading] with its results kept in memory, since the kanji lookups go to the database. */
class CachingReadingAligner(
    private val kanjiReadings: (String) -> List<String>
) {

    private val cache = MutableStateFlow<Map<Pair<String, String>, FuriganaString>>(emptyMap())

    fun align(written: String, reading: String): FuriganaString {
        val key = written to reading
        cache.value[key]?.let { return it }
        val aligned = alignReading(written, reading, kanjiReadings)
        cache.update { it + (key to aligned) }
        return aligned
    }

}
