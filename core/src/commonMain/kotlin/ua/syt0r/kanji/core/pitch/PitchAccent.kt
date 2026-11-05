package ua.syt0r.kanji.core.pitch

/** Pitch accent arithmetic: morae, which of them are high, and where the pitch drops. */
object PitchAccent {

    private val smallJoining = "ゃゅょャュョゎヮ"
    private val smallVowels = "ぁぃぅぇぉァィゥェォ"
    private val plainVowels = "あいうえおアイウエオ"

    /**
     * Splits a kana reading into morae. Small ゃゅょ join the previous mora, and so do small
     * vowels after a consonant kana (ファ); っ, ん and ー are morae of their own.
     */
    fun morae(reading: String): List<String> {
        val result = mutableListOf<String>()
        reading.forEach { c ->
            val previous = result.lastOrNull()
            val joins = previous != null && (
                    c in smallJoining ||
                            (c in smallVowels && previous.last() !in plainVowels && previous.last() !in "っッんンー")
                    )
            if (joins) result[result.lastIndex] = previous + c else result += c.toString()
        }
        return result
    }

    /**
     * Whether each mora is high, for [accent] 0 (flat), 1 (high on the first mora only), or n
     * (low first, high up to mora n, low after).
     */
    fun highMorae(moraCount: Int, accent: Int): List<Boolean> = List(moraCount) { index ->
        val position = index + 1
        when {
            accent == 0 -> position > 1
            accent == 1 -> position == 1
            else -> position in 2..accent
        }
    }

    /** The mora after which the pitch drops, counted from 1; null for a flat word. */
    fun dropAfter(moraCount: Int, accent: Int): Int? = accent.takeIf { it in 1..moraCount }

    /** Hiragana form for keys, so that katakana readings find their entries. */
    fun toHiragana(text: String): String = buildString {
        text.forEach { c -> append(if (c in 'ァ'..'ヶ') (c - 0x60) else c) }
    }

}
