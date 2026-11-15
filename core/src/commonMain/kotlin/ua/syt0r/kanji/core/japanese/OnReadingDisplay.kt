package ua.syt0r.kanji.core.japanese

import ua.syt0r.kanji.core.app_data.data.FuriganaString

/**
 * How a word's readings look on practice cards with "On readings in katakana" on: each part
 * labelled [ReadingOrigin.ON] in katakana, everything else as it is. The one place the conversion
 * is done, always on copies: what is stored, logged, exported or spoken stays in hiragana.
 *
 * [word] is the furigana the labels were worked out for; furigana of another shape (the word
 * without furigana, or in kana alone) is left alone.
 */
class OnReadingDisplay(
    private val word: FuriganaString,
    private val origins: List<ReadingOrigin?>
) {

    private fun isOn(compoundIndex: Int): Boolean = origins.getOrNull(compoundIndex) == ReadingOrigin.ON

    private fun fits(furigana: FuriganaString): Boolean =
        furigana.compounds.size == word.compounds.size &&
                furigana.compounds.indices.all { furigana.compounds[it].text == word.compounds[it].text }

    /** [furigana] with the annotations of on parts in katakana. */
    fun furigana(furigana: FuriganaString): FuriganaString {
        if (origins.none { it == ReadingOrigin.ON } || !fits(furigana)) return furigana
        return FuriganaString(
            furigana.compounds.mapIndexed { index, compound ->
                if (isOn(index)) compound.copy(annotation = compound.annotation?.hiraganaToKatakanaText())
                else compound
            }
        )
    }

    /** A reading for the part at [compoundIndex] (an answer option, the correct answer) as shown. */
    fun answer(compoundIndex: Int, answer: String): String =
        if (isOn(compoundIndex)) answer.hiraganaToKatakanaText() else answer

    /**
     * [kanaReading], the whole word in kana, with its on parts in katakana: ジュギョウ, ジュウばこ.
     * Unchanged unless the word's furigana spells out exactly that reading.
     */
    fun kana(kanaReading: String): String {
        if (origins.none { it == ReadingOrigin.ON }) return kanaReading
        val spelled = word.compounds.mapIndexed { index, compound ->
            answer(index, compound.annotation ?: compound.text)
        }
        val joined = spelled.joinToString("")
        return if (joined.katakanaToHiraganaText() == kanaReading.katakanaToHiraganaText()) joined
        else kanaReading
    }

    companion object {
        /** The setting is off, or nothing is known about the word: readings shown as stored. */
        val AsStored = OnReadingDisplay(FuriganaString(emptyList()), emptyList())
    }

}
