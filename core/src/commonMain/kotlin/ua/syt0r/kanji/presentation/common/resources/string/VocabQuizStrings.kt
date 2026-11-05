package ua.syt0r.kanji.presentation.common.resources.string

/** Strings of the meaning quiz and the reverse quiz, and of the settings that go with them. */
interface VocabQuizStrings {
    val meaningQuizTitle: String
    val reverseQuizTitle: String

    val settingsChip: String
    val settingsTitle: String
    val settingsModesTitle: String
    val meaningQuizHint: String
    val meaningQuizFuriganaTitle: String
    val reverseQuizHint: String
}

object EnglishVocabQuizStrings : VocabQuizStrings {
    override val meaningQuizTitle: String = "Meaning quiz"
    override val reverseQuizTitle: String = "Reverse quiz"

    override val settingsChip: String = "Practice settings"
    override val settingsTitle: String = "Practice settings"
    override val settingsModesTitle: String = "Extra practice modes"
    override val meaningQuizHint: String = "Pick the English meaning of the word"
    override val meaningQuizFuriganaTitle: String = "Show furigana in the meaning quiz"
    override val reverseQuizHint: String = "Pick the written form from the meaning and reading"
}

object JapaneseVocabQuizStrings : VocabQuizStrings {
    override val meaningQuizTitle: String = "意味クイズ"
    override val reverseQuizTitle: String = "逆引きクイズ"

    override val settingsChip: String = "練習設定"
    override val settingsTitle: String = "練習設定"
    override val settingsModesTitle: String = "追加の練習モード"
    override val meaningQuizHint: String = "単語の英語の意味を選ぶ"
    override val meaningQuizFuriganaTitle: String = "意味クイズにふりがなを表示"
    override val reverseQuizHint: String = "意味と読みから表記を選ぶ"
}
