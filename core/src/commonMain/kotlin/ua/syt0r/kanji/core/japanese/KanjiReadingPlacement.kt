package ua.syt0r.kanji.core.japanese

import ua.syt0r.kanji.core.app_data.data.FuriganaString

/**
 * Which of a kanji's bundled [readings] (raw, as in the data: `た.べる`, `ゼン`) a word uses for it,
 * going by the word's [furigana]. Null when it can't be told: no furigana, the kanji sits inside a
 * run of kanji read as a whole (今日), or the furigana matches none of the readings.
 *
 * An exact match with a reading's form wins over a match that needs a sound change (rendaku, small
 * っ, a long vowel), whichever reading comes first.
 */
fun placeKanjiReading(
    kanji: String,
    furigana: FuriganaString?,
    readings: List<String>
): String? {
    val compound = furigana?.compounds?.firstOrNull { it.text.contains(kanji) } ?: return null
    if (compound.text != kanji) return null
    val spoken = compound.annotation?.katakanaToHiraganaText()?.takeIf { it.isNotEmpty() }
        ?: return null

    readings.firstOrNull { reading -> spoken in kanjiReadingForms(reading) }
        ?.let { return it }

    return readings.firstOrNull { reading ->
        kanjiReadingForms(reading).any { form -> spoken in form.compoundSoundChangeForms() }
    }
}
