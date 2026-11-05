package ua.syt0r.kanji.core.japanese.analysis

/**
 * One morpheme as the tokeniser sees it. Part-of-speech names are IPADIC's own (名詞, 動詞, 助詞...),
 * most general first, with the "*" placeholders left out.
 */
data class TokenizerToken(
    val surface: String,
    /** Dictionary form; null for a word the tokeniser doesn't know. */
    val baseForm: String?,
    /** Reading of [surface] as the tokeniser gives it (katakana); null if unknown. */
    val reading: String?,
    /** Empty for text the tokeniser left between tokens (it is kept as plain text). */
    val partOfSpeech: List<String>
)

/**
 * Splits Japanese text into morphemes on the device. The surfaces of the result join up to the
 * input exactly. The dictionary is loaded on first use, off the main thread, and kept afterwards.
 */
interface JapaneseTokenizer {

    /** False where there is no tokeniser on this platform: the text comes back as one token. */
    val isAvailable: Boolean

    suspend fun tokenize(text: String): List<TokenizerToken>

}

/** For platforms without a tokeniser: everything stays one piece of plain text. */
class UnavailableJapaneseTokenizer : JapaneseTokenizer {

    override val isAvailable: Boolean = false

    override suspend fun tokenize(text: String): List<TokenizerToken> =
        if (text.isEmpty()) emptyList()
        else listOf(TokenizerToken(text, null, null, emptyList()))

}

/**
 * Fills the gaps between tokens found at [positions] in [text] with plain-text tokens, so nothing
 * of the text is lost (the tokeniser may skip characters such as line breaks).
 */
fun fillTokenGaps(
    text: String,
    tokens: List<Pair<Int, TokenizerToken>>
): List<TokenizerToken> = buildList {
    var position = 0
    tokens.sortedBy { it.first }.forEach { (start, token) ->
        if (start < position) return@forEach // Overlap: shouldn't happen, keep the text exact
        if (start > position) add(TokenizerToken(text.substring(position, start), null, null, emptyList()))
        add(token)
        position = start + token.surface.length
    }
    if (position < text.length) {
        add(TokenizerToken(text.substring(position), null, null, emptyList()))
    }
}
