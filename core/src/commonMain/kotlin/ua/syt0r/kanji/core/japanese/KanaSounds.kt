package ua.syt0r.kanji.core.japanese

/** Sound rules for kana readings, shared by the reading aligner and the distractor generator. */

private const val FIRST_KATAKANA = 'ァ'
private const val LAST_KATAKANA = 'ヶ'
private const val KATAKANA_TO_HIRAGANA_OFFSET = 0x60

/** Katakana to hiragana, one character for one, so positions in the text stay the same. */
fun String.katakanaToHiraganaText(): String = buildString(length) {
    this@katakanaToHiraganaText.forEach { char ->
        append(
            if (char in FIRST_KATAKANA..LAST_KATAKANA) (char.code - KATAKANA_TO_HIRAGANA_OFFSET).toChar()
            else char
        )
    }
}

/** True for a non-empty text of hiragana that could start a reading. */
fun String.isHiraganaReading(): Boolean =
    isNotEmpty() && all { it in 'ぁ'..'ゖ' } && first() !in NON_INITIAL_KANA

internal val SMALL_KANA = setOf('ぁ', 'ぃ', 'ぅ', 'ぇ', 'ぉ', 'ゃ', 'ゅ', 'ょ', 'ゎ')
private val NON_INITIAL_KANA = SMALL_KANA + setOf('っ', 'ん', 'ゕ', 'ゖ')
private val GEMINATING_ENDINGS = setOf('つ', 'く', 'ち', 'き')

/** True if a reading part can't start here: the character belongs to the previous mora. */
internal fun Char.isNonInitialKana(): Boolean = this in NON_INITIAL_KANA || this == 'ー'

private val VOICED_FORMS: Map<Char, List<Char>> = buildMap {
    "かきくけこさしすせそたちつてと".forEach { put(it, listOf(it + 1)) }
    "はひふへほ".forEach { put(it, listOf(it + 1, it + 2)) }
}

private val UNVOICED_FORMS: Map<Char, List<Char>> = buildMap {
    "がぎぐげござじずぜぞだぢづでど".forEach { put(it, listOf(it - 1)) }
    "ばびぶべぼ".forEach { put(it, listOf(it - 1, it + 1)) }
    "ぱぴぷぺぽ".forEach { put(it, listOf(it - 2, it - 1)) }
}

private val O_ROW = "おこごそぞとどのほぼぽもよろをょぉ".toSet()
private val U_ROW = "うくぐすずつづぬふぶぷむゆるゅぅ".toSet()
private val E_ROW = "えけげせぜてでねへべぺめれぇ".toSet()

/** True for one mora such as こ or しょ, the only readings that lengthen or take a final っ or ん. */
private fun String.isSingleMora(): Boolean =
    length == 1 || (length == 2 && this[1] in SMALL_KANA)

private fun String.withFirst(char: Char): String = char + substring(1)

/** か→が, は→ば/ぱ, and so on. */
private fun String.voicedFirstMoraForms(): List<String> =
    firstOrNull()?.let { VOICED_FORMS[it] }.orEmpty().map { withFirst(it) }

/** が→か, ば→は/ぱ, ぱ→は/ば, or か→が, は→ば/ぱ: every other form of the first mora. */
private fun String.otherFirstMoraForms(): List<String> =
    voicedFirstMoraForms() + firstOrNull()?.let { UNVOICED_FORMS[it] }.orEmpty().map { withFirst(it) }

/** しょ/しょう, こ/こう, ゆ/ゆう, せ/せい: the form with the last vowel lengthened or shortened. */
private fun String.longVowelForms(): List<String> {
    val reading = this
    if (reading.isEmpty()) return emptyList()
    val last = reading.last()
    val beforeLast = reading.getOrNull(reading.length - 2)
    return buildList {
        if (last == 'う' && beforeLast != null && (beforeLast in O_ROW || beforeLast in U_ROW)) {
            add(reading.dropLast(1))
        }
        if (last == 'い' && beforeLast != null && beforeLast in E_ROW) add(reading.dropLast(1))
        if (reading.isSingleMora()) {
            if (last in O_ROW || last in U_ROW) add(reading + "う")
            if (last in E_ROW) add(reading + "い")
        }
    }
}

/** きょ/きゅ/きゃ. */
private fun String.swappedSmallYaForms(): List<String> = buildList {
    val text = this@swappedSmallYaForms
    text.forEachIndexed { index, char ->
        if (char in "ゃゅょ") {
            "ゃゅょ".filter { it != char }
                // きゃう isn't a sound of modern Japanese
                .filterNot { it == 'ゃ' && text.getOrNull(index + 1) == 'う' }
                .forEach { swapped ->
                    add(text.replaceRange(index, index + 1, swapped.toString()))
                }
        }
    }
}

/** The forms a kanji's reading can take inside a word, for the aligner. Includes the reading. */
internal fun String.alignmentForms(allowVoicing: Boolean): Set<String> {
    val base = buildSet {
        add(this@alignmentForms)
        addAll(longVowelForms())
    }
    val voiced = if (allowVoicing) base.flatMap { it.voicedFirstMoraForms() } else emptyList()
    val all = base + voiced
    val geminated = all
        .filter { it.length > 1 && it.last() in GEMINATING_ENDINGS }
        .map { it.dropLast(1) + "っ" }
    return all + geminated
}

/**
 * Wrong readings that sound like [this], most tempting first. They may be the same as the reading
 * itself or not be proper hiragana; the caller filters.
 */
fun String.readingSoundVariants(): List<String> = buildList {
    val reading = this@readingSoundVariants
    if (reading.isEmpty()) return@buildList

    addAll(reading.otherFirstMoraForms())
    addAll(reading.longVowelForms())

    when {
        reading.last() == 'っ' -> add(reading.dropLast(1))
        reading.last() in GEMINATING_ENDINGS && !reading.isSingleMora() -> add(reading.dropLast(1) + "っ")
        reading.isSingleMora() -> add(reading + "っ")
    }

    addAll(reading.swappedSmallYaForms())

    // Not a vowel length, but ぜ for ぜん tempts in the same way
    if (reading.last() == 'ん') add(reading.dropLast(1))
    else if (reading.isSingleMora()) add(reading + "ん")
}

/**
 * The forms of one entry of the bundled kanji readings, in hiragana without markers, the likeliest
 * for a part of a word first: `た.べる` gives た and たべる, `-まえ` gives まえ, `ゼン` gives ぜん.
 */
fun kanjiReadingForms(rawReading: String): List<String> {
    val clean = rawReading.replace("-", "").katakanaToHiraganaText()
    return listOf(clean.substringBefore('.'), clean.replace(".", ""))
        .filter { it.isNotEmpty() }
        .distinct()
}

/**
 * How a reading's sound can change inside a word: voiced or unvoiced first mora (rendaku), and the
 * ending turned into small っ (がく to がっ), also together. Not including the reading itself.
 */
fun String.compoundSoundChangeForms(): List<String> = buildList {
    val reading = this@compoundSoundChangeForms
    if (reading.isEmpty()) return@buildList
    val firstMoraForms = reading.otherFirstMoraForms()
    addAll(firstMoraForms)
    (listOf(reading) + firstMoraForms).forEach { form ->
        if (form.length > 1 && form.last() in GEMINATING_ENDINGS) add(form.dropLast(1) + "っ")
    }
}
