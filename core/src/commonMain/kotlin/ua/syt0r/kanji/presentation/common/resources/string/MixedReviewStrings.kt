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

    /** The sheet that opens before a mixed review starts. */
    val startTitle: String
    val startTypesTitle: String
    val startSizeTitle: String
    val startDueInType: (count: Int) -> String
    val startButton: (count: Int) -> String
    val startNoTypeTicked: String
    val startNothingDueInTypes: String
    val startCancel: String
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
    override val startTitle: String = "Start a mixed review"
    override val startTypesTitle: String = "Practice types"
    override val startSizeTitle: String = "Size"
    override val startDueInType: (Int) -> String = { "$it due" }
    override val startButton: (Int) -> String = { if (it == 1) "Start (1 item)" else "Start ($it items)" }
    override val startNoTypeTicked: String = "Tick at least one practice type"
    override val startNothingDueInTypes: String = "Nothing is due in the ticked types"
    override val startCancel: String = "Cancel"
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
    override val startTitle: String = "ミックス復習を始める"
    override val startTypesTitle: String = "練習の種類"
    override val startSizeTitle: String = "件数"
    override val startDueInType: (Int) -> String = { "復習待ち${it}件" }
    override val startButton: (Int) -> String = { "開始（${it}件）" }
    override val startNoTypeTicked: String = "練習の種類を1つ以上選んでください"
    override val startNothingDueInTypes: String = "選んだ種類に復習待ちはありません"
    override val startCancel: String = "キャンセル"
}
