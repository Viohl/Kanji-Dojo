package ua.syt0r.kanji.presentation.common.resources.string

/** Strings of graded sentences: the home entry, the practice screen, the setting and the hidden list. */
interface SentenceStrings {
    val typeLabel: String
    val practiceTypeName: String

    val dashboardTitle: String
    val dashboardSummary: (due: Int, new: Int) -> String
    val dashboardNothing: String
    val widgetLabel: String

    val screenTitle: String
    val prompt: String
    val reveal: String
    val newWordTitle: String
    val addToDeck: String
    val hide: String
    val hidden: String
    val noSentences: String
    val summaryTitle: String

    val newPerDayTitle: String
    val newPerDayMessage: (count: Int) -> String

    val hiddenTitle: String
    val hiddenCount: (count: Int) -> String
    val hiddenEmpty: String
    val restore: String
    val hiddenListTitle: String
}

object EnglishSentenceStrings : SentenceStrings {
    override val typeLabel: String = "Sentences: reading"
    override val practiceTypeName: String = "Sentence reading"

    override val dashboardTitle: String = "From graded sentences"
    override val dashboardSummary: (Int, Int) -> String = { due, new -> "$due due, $new new" }
    override val dashboardNothing: String = "No sentences at your level today"
    override val widgetLabel: String = "Sentences"

    override val screenTitle: String = "Graded sentences"
    override val prompt: String = "Read the sentence, aloud or silently, then reveal it"
    override val reveal: String = "Reveal"
    override val newWordTitle: String = "New word"
    override val addToDeck: String = "Add new word to a deck"
    override val hide: String = "Don't show this sentence again"
    override val hidden: String = "Sentence hidden"
    override val noSentences: String = "No sentences at your level to practise right now"
    override val summaryTitle: String = "Sentences practised"

    override val newPerDayTitle: String = "New sentences per day"
    override val newPerDayMessage: (Int) -> String = { "$it new graded sentences a day (0 to 30)" }

    override val hiddenTitle: String = "Hidden sentences"
    override val hiddenCount: (Int) -> String = { "$it hidden" }
    override val hiddenEmpty: String = "You haven't hidden any sentences"
    override val restore: String = "Restore"
    override val hiddenListTitle: String = "Hidden sentences"
}

object JapaneseSentenceStrings : SentenceStrings {
    override val typeLabel: String = "文: 読み"
    override val practiceTypeName: String = "文の読み"

    override val dashboardTitle: String = "レベル別の例文から"
    override val dashboardSummary: (Int, Int) -> String = { due, new -> "復習${due}件、新規${new}件" }
    override val dashboardNothing: String = "今日のレベルに合う例文はありません"
    override val widgetLabel: String = "例文"

    override val screenTitle: String = "レベル別の例文"
    override val prompt: String = "例文を声に出して、または黙読してから表示してください"
    override val reveal: String = "表示"
    override val newWordTitle: String = "新しい単語"
    override val addToDeck: String = "新しい単語をデッキに追加"
    override val hide: String = "この例文を二度と表示しない"
    override val hidden: String = "例文を非表示にしました"
    override val noSentences: String = "今練習できるレベルに合う例文はありません"
    override val summaryTitle: String = "練習した例文"

    override val newPerDayTitle: String = "1日の新しい例文数"
    override val newPerDayMessage: (Int) -> String = { "1日に新しい例文を${it}件（0〜30）" }

    override val hiddenTitle: String = "非表示の例文"
    override val hiddenCount: (Int) -> String = { "${it}件非表示" }
    override val hiddenEmpty: String = "非表示にした例文はありません"
    override val restore: String = "元に戻す"
    override val hiddenListTitle: String = "非表示の例文"
}
