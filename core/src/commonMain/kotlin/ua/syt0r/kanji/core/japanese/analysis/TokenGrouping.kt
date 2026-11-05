package ua.syt0r.kanji.core.japanese.analysis

import ua.syt0r.kanji.core.japanese.isKana
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.japanese.katakanaToHiraganaText

enum class WordClass {
    Noun, Pronoun, Verb, Adjective, Adverb, Adnominal, Conjunction, Interjection,
    Prefix, Suffix, Particle, Auxiliary, Other
}

/**
 * A word of the text: one token, or a verb or adjective together with the auxiliaries and
 * conjugation suffixes that follow it (会い + まし + た shows as 会いました with base form 会う).
 */
data class AnalysedWord(
    /** As written in the text. */
    val surface: String,
    /** Dictionary form; the surface when the tokeniser doesn't know the word. */
    val baseForm: String,
    /** Reading of [surface] in hiragana; null if unknown. */
    val reading: String?,
    /** Reading of [baseForm] in hiragana when it can be told from the tokens; null otherwise. */
    val baseReading: String?,
    val wordClass: WordClass,
    /** True for words worth looking up: not particles, auxiliaries or symbols. */
    val isContentWord: Boolean
)

sealed interface TokenGroup {
    /** Punctuation, spaces, Latin text and anything else that isn't a Japanese word. */
    data class Plain(val text: String) : TokenGroup
    data class Word(val word: AnalysedWord) : TokenGroup
}

private val TokenizerToken.pos0: String? get() = partOfSpeech.getOrNull(0)
private val TokenizerToken.pos1: String? get() = partOfSpeech.getOrNull(1)

private fun String.hasJapanese(): Boolean = any { it.isKana() || it.isKanji() || it == '々' || it == 'ー' }

private fun TokenizerToken.isPlain(): Boolean =
    partOfSpeech.isEmpty() || pos0 == "記号" || !surface.hasJapanese()

private fun TokenizerToken.wordClass(): WordClass = when (pos0) {
    "名詞" -> when (pos1) {
        "代名詞" -> WordClass.Pronoun
        "接尾" -> WordClass.Suffix
        else -> WordClass.Noun
    }

    "動詞" -> if (pos1 == "接尾") WordClass.Suffix else WordClass.Verb
    "形容詞" -> if (pos1 == "接尾") WordClass.Suffix else WordClass.Adjective
    "副詞" -> WordClass.Adverb
    "連体詞" -> WordClass.Adnominal
    "接続詞" -> WordClass.Conjunction
    "感動詞" -> WordClass.Interjection
    "接頭詞" -> WordClass.Prefix
    "助詞" -> WordClass.Particle
    "助動詞" -> WordClass.Auxiliary
    else -> WordClass.Other
}

/** A verb or adjective that conjugation suffixes can follow. */
private fun TokenizerToken.canTakeSuffixes(): Boolean = pos0 == "動詞" || pos0 == "形容詞"

/** Part of the conjugation of the word before it, as IPADIC splits it. */
private fun TokenizerToken.isConjugationPart(): Boolean = when (pos0) {
    // ます, た, ない, たい, れる, せる, う, ...
    "助動詞" -> true
    // いる in 食べている, しまう, られる, ...
    "動詞" -> pos1 == "非自立" || pos1 == "接尾"
    // やすい in 読みやすい
    "形容詞" -> pos1 == "非自立" || pos1 == "接尾"
    // The て of 食べて, the ば of 行けば
    "助詞" -> pos1 == "接続助詞" && surface in CONJUNCTIVE_SUFFIXES
    else -> false
}

private val CONJUNCTIVE_SUFFIXES = setOf("て", "で", "ば", "ちゃ", "じゃ")

/** Reading of a token in hiragana, its surface for kana the tokeniser can't read. */
private fun TokenizerToken.hiraganaReading(): String? {
    val known = reading?.takeIf { it.isNotEmpty() && it != "*" }
    return when {
        known != null -> known.katakanaToHiraganaText()
        surface.all { it.isKana() || it == 'ー' } -> surface.katakanaToHiraganaText()
        else -> null
    }
}

/**
 * The reading of [baseForm], worked out from how [surface] is read: the kanji stem is read the
 * same, and the kana ending changes (会い/あい gives 会う/あう). Null if it can't be told.
 */
internal fun baseReadingFromOkurigana(surface: String, reading: String, baseForm: String): String? {
    if (surface == baseForm) return reading
    val stemLength = surface.commonPrefixWith(baseForm).length
    if (stemLength == 0) return null
    val surfaceEnding = surface.substring(stemLength)
    val baseEnding = baseForm.substring(stemLength)
    if (!surfaceEnding.all { it.isKana() } || !baseEnding.all { it.isKana() }) return null
    val surfaceEndingReading = surfaceEnding.katakanaToHiraganaText()
    if (!reading.endsWith(surfaceEndingReading)) return null
    val stemReading = reading.dropLast(surfaceEndingReading.length)
    // A stem ending in kana is read as written, so it must be there in the reading too
    if (stemReading.isEmpty()) return null
    return stemReading + baseEnding.katakanaToHiraganaText()
}

/** Groups tokens into words and plain text. Consecutive plain tokens are joined. */
fun groupTokens(tokens: List<TokenizerToken>): List<TokenGroup> {
    val groups = mutableListOf<TokenGroup>()

    fun addPlain(text: String) {
        val last = groups.lastOrNull()
        if (last is TokenGroup.Plain) groups[groups.lastIndex] = TokenGroup.Plain(last.text + text)
        else groups.add(TokenGroup.Plain(text))
    }

    var index = 0
    while (index < tokens.size) {
        val head = tokens[index]
        index++
        if (head.isPlain()) {
            addPlain(head.surface)
            continue
        }

        val parts = mutableListOf(head)
        if (head.canTakeSuffixes()) {
            while (index < tokens.size && tokens[index].isConjugationPart()) {
                parts.add(tokens[index])
                index++
            }
        }

        val surface = parts.joinToString("") { it.surface }
        val partReadings = parts.map { it.hiraganaReading() }
        val reading = if (partReadings.all { it != null }) partReadings.joinToString("") else null

        val baseForm = head.baseForm?.takeIf { it.isNotEmpty() && it != "*" } ?: head.surface
        val headReading = head.hiraganaReading()
        val baseReading = when {
            headReading == null -> null
            baseForm == head.surface -> headReading
            else -> baseReadingFromOkurigana(head.surface, headReading, baseForm)
        }

        val wordClass = head.wordClass()
        groups.add(
            TokenGroup.Word(
                AnalysedWord(
                    surface = surface,
                    baseForm = baseForm,
                    reading = reading,
                    baseReading = baseReading,
                    wordClass = wordClass,
                    isContentWord = wordClass != WordClass.Particle &&
                            wordClass != WordClass.Auxiliary &&
                            wordClass != WordClass.Other
                )
            )
        )
    }
    return groups
}
