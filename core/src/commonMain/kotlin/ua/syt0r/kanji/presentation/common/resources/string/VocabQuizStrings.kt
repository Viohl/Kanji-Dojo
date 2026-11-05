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

    val settingsNewWordsTitle: String
    val unlockTitle: String
    val unlockHint: String
    val unlockIncludeUnlistedTitle: String
    val unlockIncludeUnlistedHint: String
    val waitingChip: (count: Int) -> String
    val waitingDialogTitle: (count: Int) -> String
    val waitingFor: (kanji: String) -> String
    val close: String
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

    override val settingsNewWordsTitle: String = "New words"
    override val unlockTitle: String = "Introduce new words only when I know their kanji"
    override val unlockHint: String =
        "A new word waits until each kanji in it has a reading card that has left learning"
    override val unlockIncludeUnlistedTitle: String = "…including kanji not in my decks"
    override val unlockIncludeUnlistedHint: String =
        "Otherwise a kanji that is in none of your letter decks never holds a word back"
    override val waitingChip: (Int) -> String = { "$it waiting on kanji" }
    override val waitingDialogTitle: (Int) -> String = { "Waiting on kanji ($it)" }
    override val waitingFor: (String) -> String = { "Waiting for $it" }
    override val close: String = "Close"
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

    override val settingsNewWordsTitle: String = "新しい単語"
    override val unlockTitle: String = "漢字を覚えてから新しい単語を出す"
    override val unlockHint: String = "単語の漢字すべての読みカードが学習中でなくなるまで、その単語は待機します"
    override val unlockIncludeUnlistedTitle: String = "…デッキにない漢字も含める"
    override val unlockIncludeUnlistedHint: String = "オフの場合、どの漢字デッキにもない漢字は単語を止めません"
    override val waitingChip: (Int) -> String = { "漢字待ち ${it}語" }
    override val waitingDialogTitle: (Int) -> String = { "漢字待ち（${it}語）" }
    override val waitingFor: (String) -> String = { "待っている漢字: $it" }
    override val close: String = "閉じる"
}
