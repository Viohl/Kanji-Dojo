package ua.syt0r.kanji.presentation.common.resources.string

import ua.syt0r.kanji.core.mixed_review.MixedReviewMode

/** Strings of mixed review sessions. */
interface MixedReviewStrings {
    val title: String
    /** The quiet label at the top of each card, naming its mode. */
    val modeLabel: (MixedReviewMode) -> String
    val nothingDue: String
    val back: String
    val summaryModesTitle: String

    /** The home screen entry: items due across the practice types, and the session size. */
    val entrySummary: (count: Int, size: Int) -> String
    val entryNothingDue: String

    val sizeSettingTitle: String
    val sizeSettingMessage: String
}

object EnglishMixedReviewStrings : MixedReviewStrings {
    override val title: String = "Mixed review"
    override val modeLabel: (MixedReviewMode) -> String = {
        when (it) {
            MixedReviewMode.KanjiWrite -> "Kanji: write"
            MixedReviewMode.KanjiRead -> "Kanji: read"
            MixedReviewMode.WordFlashcard -> "Word: flashcard"
            MixedReviewMode.WordReading -> "Word: reading"
            MixedReviewMode.WordWrite -> "Word: write"
        }
    }
    override val nothingDue: String = "Nothing is due for a mixed review"
    override val back: String = "Back"
    override val summaryModesTitle: String = "By practice type"
    override val entrySummary: (Int, Int) -> String = { count, size ->
        val items = if (count == 1) "1 item due" else "$count items due"
        "$items, up to $size a session"
    }
    override val entryNothingDue: String = "Nothing is due"
    override val sizeSettingTitle: String = "Mixed review size"
    override val sizeSettingMessage: String =
        "How many due items a mixed review takes, most overdue first. Each item comes up once, in one practice type."
}

object JapaneseMixedReviewStrings : MixedReviewStrings {
    override val title: String = "ミックス復習"
    override val modeLabel: (MixedReviewMode) -> String = {
        when (it) {
            MixedReviewMode.KanjiWrite -> "漢字：書く"
            MixedReviewMode.KanjiRead -> "漢字：読む"
            MixedReviewMode.WordFlashcard -> "単語：フラッシュカード"
            MixedReviewMode.WordReading -> "単語：読み"
            MixedReviewMode.WordWrite -> "単語：書く"
        }
    }
    override val nothingDue: String = "ミックス復習で復習するカードはありません"
    override val back: String = "戻る"
    override val summaryModesTitle: String = "練習の種類別"
    override val entrySummary: (Int, Int) -> String = { count, size ->
        "復習待ち${count}件（1回最大${size}件）"
    }
    override val entryNothingDue: String = "復習待ちはありません"
    override val sizeSettingTitle: String = "ミックス復習の件数"
    override val sizeSettingMessage: String =
        "ミックス復習で扱う復習待ちの件数です。期限を最も過ぎたものから選ばれます。各項目は1回だけ、1つの練習の種類で出題されます。"
}
