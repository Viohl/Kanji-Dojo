package ua.syt0r.kanji.core.japanese

private val ROMAJI_VOWELS = "aiueo".toSet()

private val ROMAJI_TABLE: Map<String, String> = buildMap {
    fun add(romaji: String, kana: String) { put(romaji, kana) }

    // Vowels, and the consonant rows with the five vowels
    "aiueo".zip("あいうえお").forEach { (r, k) -> add(r.toString(), k.toString()) }
    val rows = mapOf(
        "k" to "かきくけこ", "g" to "がぎぐげご", "s" to "さしすせそ", "z" to "ざじずぜぞ",
        "t" to "たちつてと", "d" to "だぢづでど", "n" to "なにぬねの", "h" to "はひふへほ",
        "b" to "ばびぶべぼ", "p" to "ぱぴぷぺぽ", "m" to "まみむめも", "r" to "らりるれろ"
    )
    rows.forEach { (c, kana) -> "aiueo".forEachIndexed { i, v -> add("$c$v", kana[i].toString()) } }
    add("ya", "や"); add("yu", "ゆ"); add("yo", "よ"); add("wa", "わ"); add("wo", "を")
    add("wi", "うぃ"); add("we", "うぇ")

    // Spelling variants
    add("shi", "し"); add("si", "し"); add("chi", "ち"); add("ti", "ち"); add("tsu", "つ")
    add("tu", "つ"); add("fu", "ふ"); add("hu", "ふ"); add("ji", "じ"); add("zi", "じ")
    add("di", "ぢ"); add("du", "づ"); add("dzu", "づ"); add("vu", "ゔ")

    // Combined sounds: kya, sha, cha, ja, fa, ...
    val yoon = mapOf(
        "ky" to "き", "gy" to "ぎ", "ny" to "に", "hy" to "ひ", "by" to "び", "py" to "ぴ",
        "my" to "み", "ry" to "り", "sh" to "し", "j" to "じ", "ch" to "ち", "sy" to "し",
        "zy" to "じ", "ty" to "ち", "dy" to "ぢ", "jy" to "じ", "cy" to "ち"
    )
    yoon.forEach { (c, base) ->
        add("${c}a", base + "ゃ"); add("${c}u", base + "ゅ"); add("${c}o", base + "ょ")
    }
    add("shi", "し"); add("chi", "ち")
    listOf("sh", "ch", "j", "sy", "zy", "ty", "dy", "jy", "cy").forEach { c ->
        add("${c}e", yoon.getValue(c) + "ぇ")
    }
    listOf("ky", "gy", "ny", "hy", "by", "py", "my", "ry").forEach { c ->
        add("${c}i", yoon.getValue(c) + "ぃ"); add("${c}e", yoon.getValue(c) + "ぇ")
    }
    add("fa", "ふぁ"); add("fi", "ふぃ"); add("fe", "ふぇ"); add("fo", "ふぉ")
    add("fya", "ふゃ"); add("fyu", "ふゅ"); add("fyo", "ふょ")
    add("tsa", "つぁ"); add("tsi", "つぃ"); add("tse", "つぇ"); add("tso", "つぉ")
    add("va", "ゔぁ"); add("vi", "ゔぃ"); add("ve", "ゔぇ"); add("vo", "ゔぉ")
    add("thi", "てぃ"); add("dhi", "でぃ"); add("twu", "とぅ"); add("dwu", "どぅ")
    add("she", "しぇ"); add("che", "ちぇ"); add("je", "じぇ")

    // Small kana, with x or l in front
    val small = mapOf(
        "a" to "ぁ", "i" to "ぃ", "u" to "ぅ", "e" to "ぇ", "o" to "ぉ",
        "ya" to "ゃ", "yu" to "ゅ", "yo" to "ょ", "wa" to "ゎ",
        "tu" to "っ", "tsu" to "っ", "ka" to "ゕ", "ke" to "ゖ"
    )
    for (prefix in listOf("x", "l")) small.forEach { (r, k) -> add(prefix + r, k) }
}

private val ROMAJI_MAX_KEY = ROMAJI_TABLE.keys.maxOf { it.length }

/**
 * Turns romaji into hiragana the way WaniKani and typing tools do: n before a consonant, nn and n'
 * give ん; a doubled consonant gives っ; xtu/ltu, xya and so on give small kana; a hyphen gives ー.
 * Anything else, kana included, stays as typed.
 *
 * While typing ([isFinal] false) a trailing lone n stays, since it may still become na, ni...
 * Once the text is submitted ([isFinal] true) it becomes ん.
 */
fun romajiToHiragana(input: String, isFinal: Boolean = true): String {
    val text = input.lowercase()
    val out = StringBuilder()
    var i = 0

    fun isLetter(c: Char?) = c != null && c in 'a'..'z'

    while (i < text.length) {
        val c = text[i]

        if (c == '-') { out.append('ー'); i++; continue }
        if (!isLetter(c)) { out.append(c); i++; continue }

        val match = (minOf(ROMAJI_MAX_KEY, text.length - i) downTo 1)
            .firstNotNullOfOrNull { length ->
                ROMAJI_TABLE[text.substring(i, i + length)]?.let { length to it }
            }
        if (match != null) {
            out.append(match.second)
            i += match.first
            continue
        }

        val next = text.getOrNull(i + 1)
        when {
            c == 'n' && next == null -> {
                out.append(if (isFinal) "ん" else "n"); i++
            }

            c == 'n' && (next == 'n' || next == '\'') -> { out.append('ん'); i += 2 }

            // Before y and the vowels the table already had its say; what's left is unfinished
            c == 'n' && !(next in ROMAJI_VOWELS || next == 'y') -> { out.append('ん'); i++ }

            // Doubled consonant, and tch: っ, then the rest is read as usual
            c != 'n' && c !in ROMAJI_VOWELS && (next == c || (c == 't' && next == 'c')) -> {
                out.append('っ'); i++
            }

            else -> { out.append(c); i++ }
        }
    }
    return out.toString()
}
