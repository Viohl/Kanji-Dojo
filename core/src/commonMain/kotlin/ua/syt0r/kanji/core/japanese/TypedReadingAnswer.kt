package ua.syt0r.kanji.core.japanese

private const val HALF_WIDTH_KATAKANA =
    "ｦｧｨｩｪｫｬｭｮｯｰｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ"
private const val FULL_WIDTH_KATAKANA =
    "ヲァィゥェォャュョッーアイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワン"
private const val HALF_WIDTH_VOICED_MARK = 'ﾞ'
private const val HALF_WIDTH_SEMI_VOICED_MARK = 'ﾟ'
private const val FULL_WIDTH_SPACE = '　'

private val VOICEABLE_KATAKANA = "カキクケコサシスセソタチツテトハヒフヘホ".toSet()
private val SEMI_VOICEABLE_KATAKANA = "ハヒフヘホ".toSet()

private fun String.withHalfWidthKatakanaWidened(): String = buildString {
    this@withHalfWidthKatakanaWidened.forEach { char ->
        val previous = lastOrNull()
        when {
            char == HALF_WIDTH_VOICED_MARK && previous != null && previous in VOICEABLE_KATAKANA -> {
                setLength(length - 1)
                append(previous + 1)
            }

            char == HALF_WIDTH_SEMI_VOICED_MARK && previous != null && previous in SEMI_VOICEABLE_KATAKANA -> {
                setLength(length - 1)
                append(previous + 2)
            }

            else -> {
                val index = HALF_WIDTH_KATAKANA.indexOf(char)
                append(if (index >= 0) FULL_WIDTH_KATAKANA[index] else char)
            }
        }
    }
}

private fun String.withFullWidthLatinNarrowed(): String = buildString {
    this@withFullWidthLatinNarrowed.forEach { char ->
        append(if (char in '！'..'～') (char.code - 0xFEE0).toChar() else char)
    }
}

/**
 * What a typed reading is compared by: trimmed, with full-width Latin and half-width katakana in
 * their usual widths, and katakana as hiragana. Nothing else is forgiven.
 */
fun normalizeTypedReading(text: String): String = text
    .trim { it.isWhitespace() || it == FULL_WIDTH_SPACE }
    .withFullWidthLatinNarrowed()
    .withHalfWidthKatakanaWidened()
    .katakanaToHiraganaText()

fun isTypedReadingCorrect(typed: String, correct: String): Boolean =
    normalizeTypedReading(typed) == normalizeTypedReading(correct)

data class ReadingDiffCharacter(val character: Char, val differs: Boolean)

data class TypedReadingDiff(
    val typed: List<ReadingDiffCharacter>,
    val correct: List<ReadingDiffCharacter>
)

/** Marks the characters of each text that aren't in their longest common subsequence. */
fun diffTypedReading(typed: String, correct: String): TypedReadingDiff {
    val normalizedTyped = normalizeTypedReading(typed)
    val normalizedCorrect = normalizeTypedReading(correct)

    val lengths = Array(normalizedTyped.length + 1) { IntArray(normalizedCorrect.length + 1) }
    for (i in normalizedTyped.indices.reversed()) {
        for (j in normalizedCorrect.indices.reversed()) {
            lengths[i][j] = if (normalizedTyped[i] == normalizedCorrect[j]) {
                lengths[i + 1][j + 1] + 1
            } else {
                maxOf(lengths[i + 1][j], lengths[i][j + 1])
            }
        }
    }

    val typedDiff = mutableListOf<ReadingDiffCharacter>()
    val correctDiff = mutableListOf<ReadingDiffCharacter>()
    var i = 0
    var j = 0
    while (i < normalizedTyped.length || j < normalizedCorrect.length) {
        when {
            i < normalizedTyped.length && j < normalizedCorrect.length &&
                    normalizedTyped[i] == normalizedCorrect[j] -> {
                typedDiff += ReadingDiffCharacter(normalizedTyped[i++], false)
                correctDiff += ReadingDiffCharacter(normalizedCorrect[j++], false)
            }

            j == normalizedCorrect.length ||
                    (i < normalizedTyped.length && lengths[i + 1][j] >= lengths[i][j + 1]) -> {
                typedDiff += ReadingDiffCharacter(normalizedTyped[i++], true)
            }

            else -> correctDiff += ReadingDiffCharacter(normalizedCorrect[j++], true)
        }
    }
    return TypedReadingDiff(typedDiff, correctDiff)
}
