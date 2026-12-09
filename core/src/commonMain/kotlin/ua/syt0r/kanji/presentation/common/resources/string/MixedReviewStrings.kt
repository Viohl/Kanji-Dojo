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
}
