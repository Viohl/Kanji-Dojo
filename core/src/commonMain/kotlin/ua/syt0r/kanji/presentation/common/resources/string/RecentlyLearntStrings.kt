package ua.syt0r.kanji.presentation.common.resources.string

/** Strings of the "Recently learnt" entry on the home dashboard. */
interface RecentlyLearntStrings {
    val title: String
    val summary: (days: Int, count: Int) -> String
    val chooseTitle: String
    val daysOption: (days: Int) -> String
    val typeOption: (type: String, count: Int) -> String
    val nothing: (days: Int) -> String
    val cancel: String
}

object EnglishRecentlyLearntStrings : RecentlyLearntStrings {
    override val title: String = "Recently learnt"
    override val summary: (Int, Int) -> String = { days, count ->
        "Cards first reviewed in the last $days days, $count in all"
    }
    override val chooseTitle: String = "Practise recently learnt"
    override val daysOption: (Int) -> String = { "$it days" }
    override val typeOption: (String, Int) -> String = { type, count -> "$type ($count)" }
    override val nothing: (Int) -> String = { "Nothing was first reviewed in the last $it days" }
    override val cancel: String = "Cancel"
}

object JapaneseRecentlyLearntStrings : RecentlyLearntStrings {
    override val title: String = "最近覚えたもの"
    override val summary: (Int, Int) -> String = { days, count ->
        "過去${days}日間に初めて復習したカード（合計${count}枚）"
    }
    override val chooseTitle: String = "最近覚えたものを練習"
    override val daysOption: (Int) -> String = { "${it}日" }
    override val typeOption: (String, Int) -> String = { type, count -> "$type（${count}）" }
    override val nothing: (Int) -> String = { "過去${it}日間に初めて復習したものはありません" }
    override val cancel: String = "キャンセル"
}
