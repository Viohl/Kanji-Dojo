package ua.syt0r.kanji.presentation.common.resources.string

/** Choosing what the sides of a word card show, before a practice. */
interface VocabCardSidesStrings {
    val word: String
    val kana: String
    val romaji: String
    val meaning: String

    val frontTitle: String
    val frontMessage: String
    val backTitle: String
    val backMessage: String
    val questionTitle: String
    val questionMessage: String
}

object EnglishVocabCardSidesStrings : VocabCardSidesStrings {
    override val word: String = "Word"
    override val kana: String = "Kana"
    override val romaji: String = "Romaji"
    override val meaning: String = "Meaning"

    override val frontTitle: String = "Front of the card"
    override val frontMessage: String = "What you see before revealing the answer"
    override val backTitle: String = "Back of the card"
    override val backMessage: String = "What revealing adds to the front"
    override val questionTitle: String = "The question shows"
    override val questionMessage: String = "What you see before you answer. The rest comes with the answer"
}

object JapaneseVocabCardSidesStrings : VocabCardSidesStrings {
    override val word: String = "単語"
    override val kana: String = "かな"
    override val romaji: String = "ローマ字"
    override val meaning: String = "意味"

    override val frontTitle: String = "カードの表"
    override val frontMessage: String = "答えを表示する前に見えるもの"
    override val backTitle: String = "カードの裏"
    override val backMessage: String = "答えを表示したときに表に加わるもの"
    override val questionTitle: String = "問題に表示するもの"
    override val questionMessage: String = "答える前に見えるもの。残りは答えと一緒に表示されます"
}
