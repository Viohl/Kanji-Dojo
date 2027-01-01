package ua.syt0r.kanji.presentation.common.resources.string

import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import ua.syt0r.kanji.presentation.common.CommonDateTimeFormat
import ua.syt0r.kanji.presentation.common.theme.extraColorScheme
import ua.syt0r.kanji.presentation.common.withClickableUrl
import kotlin.time.Duration

object JapaneseStrings : Strings {

    override val appName: String = "Kanji Dojo"

    override val hiragana: String = "ひらがな"
    override val katakana: String = "カタカナ"

    override val kunyomi: String = "訓読み"
    override val onyomi: String = "音読み"

    override val loading: String = "読み込み中"

    override val letterPracticeTypeWriting: String = "書く事"
    override val letterPracticeTypeReading: String = "読む事"
    override val vocabPracticeTypeFlashcard: String = "フラッシュカード"
    override val vocabPracticeTypeReadingPicker: String = "読み取りピッカー"
    override val vocabPracticeTypeWriting: String = "書く事"

    override val reviewStateDone: String = "完了"
    override val reviewStateDue: String = "復習"
    override val reviewStateNew: String = "未習"

    override val home: HomeStrings = JapaneseHomeStrings
    override val commonDashboard = JapaneseCommonDashboardStrings
    override val dailyLimit = JapaneseDailyLimitStrings
    override val tutorialDialog: TutorialDialogStrings = JapaneseTutorialDialogStrings
    override val stats: StatsStrings = JapaneseStatsStrings
    override val search: SearchStrings = JapaneseSearchStrings
    override val alternativeDialog: AlternativeDialogStrings = JapaneseAlternativeDialogStrings

    override val settings: SettingsStrings = JapaneseSettingsStrings
    override val reminderDialog: ReminderDialogStrings = JapaneseReminderDialogStrings
    override val about: AboutStrings = JapaneseAboutStrings
    override val backup: BackupStrings = JapaneseBackupStrings
    override val feedback: FeedbackStrings = JapaneseFeedbackStrings
    override val sponsor: SponsorStrings = JapaneseSponsorStrings
    override val account: AccountScreenStrings = JapaneseAccountScreenStrings
    override val sync: SyncScreenStrings = JapaneseSyncScreenStrings
    override val syncDialog: SyncDialogStrings = JapaneseSyncDialogStrings
    override val syncSnackbar: SyncSnackbarStrings = JapaneseSyncSnackbarStrings

    override val deckPicker: DeckPickerStrings = JapaneseDeckPickerStrings
    override val deckEdit: DeckEditStrings = JapaneseDeckEditStrings
    override val deckDetails: DeckDetailsStrings = JapaneseDeckDetailsStrings
    override val commonPractice: CommonPracticeStrings = JapaneseCommonPracticeStrings
    override val letterPractice: LetterPracticeStrings = JapaneseLetterPracticeStrings
    override val vocabPractice: VocabPracticeStrings = JapaneseVocabPracticeStrings
    override val info: InfoScreenStrings = JapaneseInfoScreenStrings
    override val notes: NotesStrings = JapaneseNotesStrings
    override val deckLists: DeckListStrings = JapaneseDeckListStrings
    override val widget: WidgetStrings = JapaneseWidgetStrings
    override val claudeSets: ClaudeSetsStrings = JapaneseClaudeSetsStrings
    override val flags: FlagStrings = JapaneseFlagStrings
    override val speech: SpeechStrings = JapaneseSpeechStrings
    override val wordReading: WordReadingStrings = JapaneseWordReadingStrings
    override val textAnalysis: TextAnalysisStrings = JapaneseTextAnalysisStrings
    override val infoExtras: InfoExtrasStrings = JapaneseInfoExtrasStrings
    override val typeface: TypefaceStrings = JapaneseTypefaceStrings
    override val pitchAccent: PitchAccentStrings = JapanesePitchAccentStrings
    override val vocabQuiz: VocabQuizStrings = JapaneseVocabQuizStrings
    override val vocabCardSides: VocabCardSidesStrings = JapaneseVocabCardSidesStrings
    override val recentlyLearnt: RecentlyLearntStrings = JapaneseRecentlyLearntStrings
    override val sentences: SentenceStrings = JapaneseSentenceStrings
    override val mixedReview: MixedReviewStrings = JapaneseMixedReviewStrings
    override val kanjiParts: KanjiPartStrings = JapaneseKanjiPartStrings

    override val urlPickerMessage: String = "開く"
    override val urlPickerErrorMessage: String = "ブラウザーが見つかりません"

    override val reminderNotification: ReminderNotificationStrings =
        JapaneseReminderNotificationStrings

}

object JapaneseHomeStrings : HomeStrings {
    override val screenTitle: String = JapaneseStrings.appName
    override val generalDashboardTabLabel: String = "ホーム"
    override val lettersDashboardTabLabel: String = "文字"
    override val vocabDashboardTabLabel: String = "単語"
    override val statsTabLabel: String = "統計"
    override val dailyTargetProgress: (Int, Int) -> String = { done, target -> "$done / $target" }
    override val searchTabLabel: String = "検索"
    override val settingsTabLabel: String = "設定"
}

object JapaneseCommonDashboardStrings : CommonDashboardStrings {
    override val emptyScreenMessage: (inlineIconId: String) -> AnnotatedString = {
        buildAnnotatedString {
            append("アプリを使うにはデッキが必要です。")
            appendInlineContent(it)
            append("　ボタンを押して、デッキを作成してください。")
        }
    }

    override val mergeButton: String = "統合"
    override val mergeCancelButton: String = "キャンセル"
    override val mergeAcceptButton: String = "統合"
    override val mergeTitle: String = "複数のデッキを1つに統合"
    override val mergeTitleHint: String = "タイトルを入力"
    override val mergeSelectedCount: (Int) -> String = { "$it 個選択中" }
    override val mergeClearSelectionButton: String = "クリア"

    override val mergeDialogTitle: String = "統合の確認"
    override val mergeDialogMessage: (String, List<String>) -> String = { newTitle, mergedTitles ->
        "以下の${mergedTitles.size}個のデッキが新しいデッキ「$newTitle」に統合されます: ${mergedTitles.joinToString()}"
    }
    override val mergeDialogCancelButton: String = "キャンセル"
    override val mergeDialogAcceptButton: String = "統合"

    override val sortButton: String = "並べ替え"
    override val sortCancelButton: String = "キャンセル"
    override val sortAcceptButton: String = "適用"
    override val sortTitle: String = "デッキの順序を変更"
    override val sortByTimeTitle: String = "最終練習時間で並べ替える"

    override val itemTimeMessage: (Duration?) -> String = {
        "最終練習日: " + when {
            it == null -> "なし"
            it.inWholeDays > 0 -> "${it.inWholeDays}日前"
            else -> "1日以内"
        }
    }

    override val itemTotal: String = "合計"
    override val itemDone: String = "完了"
    override val itemReview: String = "復習"
    override val itemNew: String = "未習"
    override val dailyPracticeTitle: String = "クイック練習"
    override val dailyPracticeNew: (Int) -> String = { "新しく学習 ($it)" }
    override val dailyPracticeDue: (Int) -> String = { "復習 ($it)" }
    override val itemGraphProgressTitle: String = "完了率"

    override val selectedPracticeTypeTemplate: (practiceType: String) -> String =
        { "練習タイプ: $it" }

}

object JapaneseDailyLimitStrings : DailyLimitStrings {
    override val enableSwitchTitle: String = "有効"
    override val enableSwitchDescription: String =
        "アプリによって促される毎日の練習の数を制限するには有効にします"
    override val lettersSectionTitle: String = "文字"
    override val vocabSectionTitle: String = "単語"
    override val combinedLimitSwitchTitle: String = "共通の上限"
    override val combinedLimitSwitchDescription: String = "すべての練習タイプで共通の上限を設定"
    override val newLabel: String = "新しい"
    override val dueLabel: String = "期限"
    override val noteMessage: String = "注意: 書く練習と読み練習は、制限に別々に加増されます"
    override val button: String = "保存"
    override val changesSavedMessage: String = "完了"
}


object JapaneseTutorialDialogStrings : TutorialDialogStrings {
    override val title: String = "チュートリアル"

    override val page1: String = """
        • このアプリは、復習のタイミングを最適化するSRS（間隔反復システム）を使っています
        • 復習を行うと、SRSがあなたの記憶力に応じて次の復習を予定します
        • 簡単に思い出せたら、復習の間隔は長くなり、難しかったら短くなります
    """.trimIndent()

    override val page2Top: String = """
        • あなたの記憶力を評価するために、復習後にいくつかの評価オプションが表示されます
    """.trimIndent()

    override val page2Bottom: String = """
        • 自分の記憶力に最も合ったオプションを選んでください
        • 自己評価することで、アプリがあなたに合ったペースで学習を調整できます
    """.trimIndent()

    override val page3Top: String = """
        • 毎日、復習した項目のステータスが更新されます
        • アプリは、新しい項目と復習の期限が過ぎた項目を復習させてくれます
    """.trimIndent()

    override val page3Bottom: String = """
        • 負担を抑えるために、1日の制限を設定できます
    """.trimIndent()

    override val page4Top: String = """
        • アプリを使い始めるには、デッキを作成してください
        • デッキは、マスターしたい項目を整理するために使用します。アプリには文字デッキと単語デッキがあります
    """.trimIndent()

    override val page4Bottom: String = """
        • 自分でデッキを作成するか、いくつかの事前に作られたデッキを選ぶことができます
    """.trimIndent()

    override val page5: String = """
        • デッキが作成されたら、復習を始められます
        • いくつかの練習モードがあるので、全部試してみてください
        • 一貫性が大切です。毎日少しずつ練習することが進歩の鍵です。無理しないように、1日の制限を下げることも検討してください
        • 日本語マスターへの道、がんばってください！\(^_^)/ 
    """.trimIndent()
}


private fun formatDuration(duration: Duration): String = when {
    duration.inWholeHours > 0 -> "${duration.inWholeHours}時 ${duration.inWholeMinutes % 60}分"
    duration.inWholeMinutes > 0 -> "${duration.inWholeMinutes}分 ${duration.inWholeSeconds % 60}秒"
    else -> "${duration.inWholeSeconds}秒"
}

object JapaneseStatsStrings : StatsStrings {
    override val todayTitle: String = "今日"
    override val monthTitle: String = "今月"
    override val monthLabel: (day: LocalDate) -> String =
        { "${it.year}年${it.monthNumber}月" }
    override val yearTitle: String = "今年"
    override val yearDaysPracticedLabel = { practicedDays: Int, daysInYear: Int ->
        "練習日数: $practicedDays/$daysInYear"
    }
    override val totalTitle: String = "合計"
    override val timeSpentTitle: String = "練習時間"
    override val reviewsCountTitle: String = "練習回数"
    override val formattedDuration: (Duration) -> String = { formatDuration(it) }
    override val uniqueLettersReviewed: String = "練習した異なる文字の数"
    override val uniqueWordsReviewed: String = "練習した異なる単語の数"
    override val newCardsTitle: String = "新規カード"
    override val passRateTitle: String = "正答率"
    override val passRateNote: String = "「難しい」は正解として数え、「もう一度」だけが不正解です"
    override val chosenDayTitle: String = "選んだ日"
    override val pickDay: String = "日を選ぶ"
    override val pickDayConfirm: String = "表示"
    override val pickDayCancel: String = "キャンセル"
    override val noReviews: String = "復習なし"
    override val passRatesSectionTitle: String = "練習の種類ごとの正答率"
    override val passRatesNote: String = "正答率（「難しい」は正解として数えます）"
    override val last7Days: String = "7日間"
    override val last30Days: String = "30日間"
    override val allTime: String = "全期間"
    override val learningStage: String = "学習中"
    override val reviewStage: String = "復習中"
    override val noData: String = "–"
    override val forecastSectionTitle: String = "予測"
    override val overdueNow: (Int) -> String = { "期限切れ: $it" }
    override val forecastToday: String = "今日"
    override val forecastDayHint: String = "今後14日間の復習予定枚数"
    override val answerTimeSectionTitle: String = "回答時間"
    override val answerTimeNote: String = "過去30日間"
    override val answerTimeSourceLog: String = "回答ログより"
    override val answerTimeSourceDuration: String = "復習全体の時間より"
    override val answerTimeSourceMixed: String = "回答ログがあるものはログ、ないものは復習時間より"
    override val median: String = "中央値"
    override val percentile90: String = "90パーセンタイル"
    override val leechesSectionTitle: String = "苦手カード"
    override val leechesDescription: String = "失敗が3回以上、または30日間で「もう一度」が4回以上のカード"
    override val leechesCount: (Int) -> String = { "${it}枚" }
    override val leechesList: String = "一覧を見る"
    override val leechesEmpty: String = "苦手カードはありません"
    override val leechLapses: (Int) -> String = { "失敗${it}回" }
    override val leechAgains: (Int) -> String = { "30日間で「もう一度」${it}回" }
    override val lettersSectionTitle: String = "文字"
    override val kanaReviewed: String = "練習した異なる仮名の数"
    override val kanjiReviewed: String = "練習した異なる漢字の数"
    override val typeLabel: (SrsPracticeType) -> String = {
        when (it) {
            SrsPracticeType.LetterWriting -> "文字: 書き"
            SrsPracticeType.LetterReading -> "文字: 読み"
            SrsPracticeType.VocabFlashcard -> "単語: フラッシュカード"
            SrsPracticeType.VocabReadingPicker -> "単語: 読み選択"
            SrsPracticeType.VocabWriting -> "単語: 書き"
            SrsPracticeType.VocabMeaningQuiz -> "単語: 意味クイズ"
            SrsPracticeType.VocabReverseQuiz -> "単語: 逆引きクイズ"
            SrsPracticeType.SentenceReading -> JapaneseSentenceStrings.typeLabel
        }
    }
    override val sessionDetails: String = "詳細"
    override val sessionDetailsTitle: String = "今回の練習"
    override val sessionDetailsClose: String = "閉じる"
    override val gradeLabel: (Int) -> String = {
        when (it) { 1 -> "もう一度"; 2 -> "難しい"; 3 -> "普通"; else -> "簡単" }
    }
    override val wrongParts: (List<String>) -> String = { "間違い: ${it.joinToString("、")}" }
    override val narrowedParts: (List<String>) -> String = { "選択肢が絞られた後: ${it.joinToString("、")}" }
    override val strokeMistakes: (Int) -> String = { "画の間違い${it}回" }
    override val answerSeconds: (Long) -> String = { "${it / 1000}.${(it % 1000) / 100}秒" }
}


object JapaneseSearchStrings : SearchStrings {
    override val inputHint: String = "漢字・かな・ローマ字・英語で検索"
    override val charactersTitle: (count: Int) -> String = { "文字 ($it)" }
    override val wordsTitle: (count: Int) -> String = { "単語 ($it)" }
    override val historyTitle: String = "最近の検索"
    override val historyClear: String = "すべて消去"
    override val historyRemove: String = "削除"
    override val radicalsSheetTitle: String = "部首で検索"
    override val radicalsFoundCharacters: String = "見つかった文字"
    override val radicalsEmptyFoundCharacters: String = "何も見つかりませんでした"
    override val radicalSheetRadicalsSectionTitle: String = "部首"
}

object JapaneseAlternativeDialogStrings : AlternativeDialogStrings {
    override val title: String = "別の単語"
    override val readingsTitle: String = "読み方"
    override val meaningsTitle: String = "意味"
    override val reportButton: String = "報告"
    override val closeButton: String = "閉じる"
}

object JapaneseSettingsStrings : SettingsStrings {
    override val analyticsTitle: String = "分析レポート"
    override val analyticsMessage: String = "アプリを向上させるために匿名データの送信を許可する"
    override val themeTitle: String = "テーマ"
    override val themeSystem: String = "システムに従う"
    override val themeLight: String = "ライト"
    override val themeDark: String = "ダーク"
    override val themeAmoled: String = "AMOLED（純黒）"
    override val reminderTitle: String = "リマインダー通知"
    override val reminderEnabled: String = "有効"
    override val reminderDisabled: String = "無効"
    override val defaultTab: String = "デフォルトのタブ"
    override val feedbackTitle: String = "フィードバック"
    override val account: String = "アカウント"
    override val sync: String = "同期（プレビュー）"
    override val backupTitle: String = "バックアップと復元"
    override val aboutTitle: String = "このアプリについて"
    override val dayStartTitle: String = "1日の開始時刻"
    override val dailyTargetTitle: String = "1日の復習目標"
    override val dailyTargetMessage: String =
        "ホーム画面とウィジェットに表示されるだけで、復習の回数を制限したり強制したりはしません。"
    override val dailyTargetValue: (Int) -> String = { "${it}回" }
    override val pickerDialogCancel: String = "キャンセル"
    override val pickerDialogApply: String = "適用"
    override val onReadingsKatakanaTitle: String = "音読みをカタカナで表示"
    override val onReadingsKatakanaMessage: String = "練習カードで音読みをカタカナで表示します"
    override val askedReadingKindTitle: String = "問われている読みの種類を表示"
    override val askedReadingKindMessage: String =
        "答えるまで、単語の下に「音読み」または「訓読み」を表示します"
    override val typedRecallKnownTitle: String = "よく知っている読みは入力で答える"
    override val typedRecallKnownMessage: String =
        "よく覚えた単語の読みを、選択ではなく入力で答えるよう求めることがあります。"
    override val narrowOptionsTitle: String = "しばらくしたら選択肢を絞る"
    override val narrowOptionsMessage: String = "時間内に答えなかった場合、間違った読みの半分が薄くなります。"
    override val narrowOptionsOff: String = "オフ"
    override val narrowOptionsSeconds: (Int) -> String = { "${it}秒" }
}

object JapaneseReminderDialogStrings : ReminderDialogStrings {
    override val title: String = "リマインダー通知"
    override val noPermissionLabel: String = "通知の権限がありません"
    override val noPermissionButton: String = "許可"
    override val enabledLabel: String = "通知"
    override val timeLabel: String = "時間"
    override val cancelButton: String = "キャンセル"
    override val applyButton: String = "適用"
}

object JapaneseAboutStrings : AboutStrings {
    override val title: String = "このアプリについて"
    override val version: (versionName: String) -> String = { "バージョン: $it" }
    override val githubTitle: String = "プロジェクトのGitHubページ"
    override val versionChangesTitle: String = "変更履歴"
    override val versionChangesDescription: String = "アプリの変更履歴"
    override val versionChangesButton: String = "閉じる"
    override val githubDescription: String = "ソースコード、バグ報告、議論"
    override val creditsTitle: String = "クレジット"
    override val creditsDescription: String = "使用されるライブラリとデータソース"
}

object JapaneseBackupStrings : BackupStrings {
    override val title: String = "バックアップ"
    override val backupButton: String = "バックアップ作成"
    override val restoreButton: String = "バックアップからリストア"
    override val unknownError: String = "不明なエラー"
    override val restoreVersionMessage: (Long, Long) -> String = { backupVersion, currentVersion ->
        "データベースバージョン：$backupVersion（現在のバージョン：$currentVersion）"
    }
    override val restoreTimeMessage: (LocalDateTime) -> String = {
        "作成時間：${it.format(CommonDateTimeFormat)}"
    }
    override val restoreNote: String =
        "注意！すべての現在の進捗は、選択したバックアップからの進捗で置き換えられます"
    override val restoreApplyButton: String = "リストア"
    override val completeMessage: String = "完了"
}

object JapaneseFeedbackStrings : FeedbackStrings by EnglishFeedbackStrings {
    override val title: String = "フィードバック"
    override val topicTitle: String = "トピック"
    override val messageLabel: String = "ここにフィードバックを入力してください"
    override val button: String = "送信"
    override val successMessage: String = "フィードバックを送信しました"
    override val errorMessage: (String?) -> String = { "エラー: $it" }
}

object JapaneseSponsorStrings : SponsorStrings by EnglishSponsorStrings

object JapaneseDeckPickerStrings : DeckPickerStrings {

    override val title: String = "選択"

    override val customDeckButton: String = "空のデッキを作る"
    override val kanaTitle: String = "かな"

    override val kanaDescription = { urlColor: Color ->
        buildAnnotatedString {
            append("かなは、いちばんやさしい日本語の文字です。かなはふたつに分けることができます。\n")
            append("・平仮名（ひらがな）─ 日本語のことばや音をつたえるときにつかいます。\n")
            append("・片仮名（かたかな）─ 外国のことばなどを書くときにつかいます。")
            withClickableUrl(
                url = "https://ja.wikibooks.org/wiki/%E3%81%B2%E3%82%89%E3%81%8C%E3%81%AA%E3%83%BB%E3%82%AB%E3%82%BF%E3%82%AB%E3%83%8A",
                color = urlColor
            ) {
                append("もっと知る")
            }
        }
    }
    override val hiragana: String = JapaneseStrings.hiragana
    override val katakana: String = JapaneseStrings.katakana

    override val jltpTitle: String = "日本語能力試験"
    override val jlptDescription: StringResolveScope<AnnotatedString> = {
        buildAnnotatedString {
            append("日本語能力試験 (JLPT) は、日本語を母語としない人のための日本語の試験です。N5からN1までの難しさがあります。")
            withClickableUrl(
                url = "https://ja.wikipedia.org/wiki/%E6%97%A5%E6%9C%AC%E8%AA%9E%E8%83%BD%E5%8A%9B%E8%A9%A6%E9%A8%93",
                color = MaterialTheme.extraColorScheme.link
            ) {
                append("詳細情報")
            }
        }
    }
    override val jlptItem: (level: Int) -> String = { "JLPT N$it" }

    override val gradeTitle: String = "常用漢字"
    override val gradeDescription = { urlColor: Color ->
        buildAnnotatedString {
            withClickableUrl(
                url = "https://ja.wikipedia.org/wiki/%E5%B8%B8%E7%94%A8%E6%BC%A2%E5%AD%97",
                color = urlColor
            ) {
                append("常用漢字")
            }
            append("は、2,136字から成る、よく使われる漢字の表です。内容は以下の通りです。\n")
            append("・最初の1,026字は小学校1年から6年までに学習（")
            withClickableUrl(
                url = "https://ja.wikipedia.org/wiki/%E6%95%99%E8%82%B2%E6%BC%A2%E5%AD%97",
                color = urlColor
            ) {
                append("教育漢字")
            }
            append("）。\n")
            append("・以降の1,110字は中学校以降に学習。")
        }
    }
    override val gradeItemNumbered: (Int) -> String = { "小学校${it}年" }
    override val gradeItemSecondary: String = "中学校以降"
    override val gradeItemNames: String = "人名用漢字(一)"
    override val gradeItemNamesVariants: String = "人名用漢字(二)（常用漢字の異体字）"

    override val wanikaniTitle: String = EnglishDeckPickerStrings.wanikaniTitle
    override val wanikaniDescription = { urlColor: Color ->
        buildAnnotatedString {
            append("Tofuguが運営するWaniKaniに準拠したレベル別の漢字の一覧です。")
            withClickableUrl("https://www.wanikani.com/kanji?difficulty=pleasant", urlColor) {
                append("詳細情報")
            }
        }
    }
    override val wanikaniItem: (Int) -> String = { "WaniKani レベル$it" }

    override val vocabOtherTitle: String = "その他"
    override val vocabOtherDescription: AnnotatedString =
        AnnotatedString("よく使うテーマの小さな単語デッキの集まり。言葉を学び始めるのに役立ちます。")

    override val vocabDeckItemWordsCountLabel: (words: Int) -> String = { "${it}語" }
    override val vocabDeckTitleTime: String = "時間"
    override val vocabDeckTitleWeek: String = "曜日"
    override val vocabDeckTitleCommonVerbs: String = "よく使う動詞"
    override val vocabDeckTitleColors: String = "色"
    override val vocabDeckTitleRegularFood: String = "普段の食べ物"
    override val vocabDeckTitleJapaneseFood: String = "日本の食べ物"
    override val vocabDeckTitleGrammarTerms: String = "文法用語"
    override val vocabDeckTitleAnimals: String = "動物"
    override val vocabDeckTitleBody: String = "体"
    override val vocabDeckTitleCommonPlaces: String = "よく行く場所"
    override val vocabDeckTitleCities: String = "都市"
    override val vocabDeckTitleTransport: String = "交通"

}

object JapaneseDeckEditStrings : DeckEditStrings {
    override val createTitle: String = "デッキの作成"
    override val ediTitle: String = "デッキの編集"
    override val searchHint: String = "文字を入力"
    override val editingModeSearchTitle: String = "検索"
    override val editingModeDetailsTitle: String = "詳細"
    override val editingModeRemovalTitle: String = "削除"
    override val vocabDetailsEmptyMessage: (inlineIconId: String) -> AnnotatedString = {
        buildAnnotatedString {
            append("カードなし。新しいカードを追加するには、このデッキを保存して、")
            appendInlineContent(it)
            append(" アイコンを検索画面や書き取り練習中、アプリ内の他の場所などで使用してください。")
        }
    }
    override val completeMessage: String = "完了"
    override val saveTitle: String = "変更の保存"
    override val saveInputHint: String = "名前"
    override val saveButtonDefault: String = "保存"
    override val saveButtonCompleted: String = "完了"
    override val deleteTitle: String = "削除の確認"
    override val deleteMessage: (practiceTitle: String) -> String = {
        "デッキ「$it」を削除してもよろしいですか？"
    }
    override val deleteButtonDefault: String = "削除"
    override val deleteButtonCompleted: String = "完了"
    override val unknownTitle: String = "不明な文字"
    override val unknownMessage: (characters: List<String>) -> String = {
        "${it.joinToString()} のデータが見つかりませんでした"
    }
    override val unknownButton: String = "OK"

    override val leaveConfirmationTitle: String = "編集をやめますか？"
    override val leaveConfirmationMessage: String = "現在の変化は失われます"
    override val leaveConfirmationCancel: String = "キャンセル"
    override val leaveConfirmationAccept: String = "やめる"

}

object JapaneseDeckDetailsStrings : DeckDetailsStrings {
    override val emptyListMessage: String = "何もありません"
    override val detailsGroupTitle: (index: Int) -> String = { "グループ $it" }
    override val firstTimeReviewMessage: (LocalDateTime?) -> String = {
        "初めて練習した時間: " + when (it) {
            null -> "なし"
            else -> groupDetailsDateTimeFormatter(it)
        }
    }
    override val lastTimeReviewMessage: (LocalDateTime?) -> String = {
        "最後に練習した時間: " + when (it) {
            null -> "なし"
            else -> groupDetailsDateTimeFormatter(it)
        }
    }
    override val groupDetailsButton: String = "練習を開始"
    override val expectedReviewDate: (LocalDate?) -> String = {
        "予定の復習日: ${it ?: "-"}"
    }
    override val lastReviewDate: (LocalDateTime?) -> String = {
        "最後の復習日: ${it?.date ?: "-"}"
    }
    override val repetitions: (Int) -> String = { "連続正解回数: $it" }
    override val lapses: (Int) -> String = { "忘却回数: $it" }

    override val dialogCommon: LetterDeckDetailDialogCommonStrings =
        JapaneseLetterDeckDetailDialogCommonStrings
    override val filterDialog: FilterDialogStrings = JapaneseFilterDialogStrings
    override val sortDialog: SortDialogStrings = JapaneseSortDialogStrings
    override val layoutDialog: PracticePreviewLayoutDialogStrings =
        JapanesePracticePreviewLayoutDialogStrings

    override val multiselectTitle: (selectedCount: Int) -> String = { "$it 個選択中" }
    override val multiselectDataNotLoaded: String = "しばらくお待ちください…"
    override val multiselectNoSelected: String = "少なくとも1つ選んでください"

    override val filterAllLabel: String = "すべて"
    override val filterNoneLabel: String = "何も"
    override val kanaGroupsModeActivatedLabel: String = "仮名グループモード"

    override val shareLetterDeckClipboardMessage: String =
        "デッキからの文字がクリップボードにコピーされました"
}

object JapaneseLetterDeckDetailDialogCommonStrings : LetterDeckDetailDialogCommonStrings {
    override val buttonCancel: String = "キャンセル"
    override val buttonApply: String = "適用"
}

object JapaneseFilterDialogStrings : FilterDialogStrings {
    override val title: String = "表示する文字"
}

object JapaneseSortDialogStrings : SortDialogStrings {
    override val title: String = "順序"
    override val sortOptionAddOrder: String = "追加順"
    override val sortOptionAddOrderHint: String = "↑ 新しい文字が最後\n↓ 新しい文字が最初"
    override val sortOptionFrequency: String = "頻出順"
    override val sortOptionFrequencyHint: String =
        "新聞で使われる頻度\n↑ 頻度が高い文字が最初\n↓ 頻度が高い文字が最後"
    override val sortOptionName: String = "符号順"
    override val sortOptionNameHint: String = "↑ 小さい文字が最初\n↓ 小さい文字が最後"
    override val sortOptionReviewTime: String = "予想復習時間"
    override val sortOptionReviewTimeHint: String =
        "↑ 一度も復習していないカードが最初\n↓ 予定が最も遠いカードが最初"
}

object JapanesePracticePreviewLayoutDialogStrings : PracticePreviewLayoutDialogStrings {
    override val title: String = "レイアウト"
    override val singleCharacterOptionLabel: String = "リスト"
    override val groupsOptionLabel: String = "グループ"
    override val kanaGroupsTitle: String = "仮名グループ"
    override val kanaGroupsSubtitle: String =
        "すべての仮名が含まれている場合、五十音に従ってグループのサイズを設定します"
}

object JapaneseCommonPracticeStrings : CommonPracticeStrings {

    override val configurationTitle: String = "練習の設定"
    override val configurationSelectedItemsLabel: String = "練習の数:"
    override val configurationCharactersPreview: String = "文字のプレビュー"
    override val shuffleConfigurationTitle: String = "順序のシャッフル"
    override val shuffleConfigurationMessage: String = "復習順をランダムにする"
    override val configurationCompleteButton: String = "開始"

    override val additionalKanaReadingsNote: (List<String>) -> String = {
        "注：${it.joinToString { "「$it」" }}と書くこともあります"
    }

    override val formattedSrsInterval: (Duration) -> String = {
        val duration = formattedSrsDuration(
            duration = it,
            dayLabel = "日",
            hourLabel = "時",
            minuteLabel = "分",
            secondLabel = "秒",
            separator = ""
        )
        "${duration}後"
    }
    override val flashcardRevealButton: String = "答えを見る"
    override val undoButton: String = "元に戻す"
    override val againButton: String = "もう一度"
    override val hardButton: String = "難しい"
    override val goodButton: String = "正解"
    override val easyButton: String = "簡単"

    override val summaryTimeSpentValue: (Duration) -> String = { formatDuration(it) }

    override val earlyFinishDialogTitle: String = "練習を終了しますか？"
    override val earlyFinishDialogMessage: String =
        "まとめに移動します。現在の進捗はすでに保存されています"
    override val earlyFinishDialogCancelButton: String = "キャンセル"
    override val earlyFinishDialogAcceptButton: String = "終了"

}

object JapaneseLetterPracticeStrings : LetterPracticeStrings {
    override val configurationTitle: (practiceType: String) -> String = { "文字練習・$it" }
    override val hintStrokesTitle: String = "字画のヒント表示"
    override val hintStrokesMessage: String = "ヒントを表示する条件を設定する"
    override val hintStrokeNewOnlyMode: String = "新規のみ"
    override val hintStrokeAllMode: String = "常時"
    override val hintStrokeNoneMode: String = "しない"
    override val inputModeTitle: String = "入力モード"
    override val inputModeMessage: String = "字画ごとに検証するか、文字全体を検証するかを選択する"
    override val inputModeStroke: String = "字画"
    override val inputModeCharacter: String = "文字"
    override val kanaRomajiTitle: String = "ローマ字を表示"
    override val kanaRomajiMessage: String =
        "かなを練習するときは、かなの代わりにローマ字単語を表示する"
    override val noTranslationLayoutTitle: String = "翻訳の非表示"
    override val noTranslationLayoutMessage: String = "書く練習で字義の翻訳を隠す"
    override val leftHandedModeTitle: String = "左手モード"
    override val leftHandedModeMessage: String = "書く練習で横画面の場合、書く場所を左に移す"

    override val headerWordsMessage: (count: Int) -> String = { "単語 ($it)" }
    override val studyFinishedButton: String = "復習"
    override val altStrokeEvaluatorTitle: String = "代替字画認識"
    override val altStrokeEvaluatorMessage: String =
        "オリジナルの字画認識の代わりに代替のアルゴリズムを使う"
    override val kanaAutoPlayTitle: String = "かなの音声を再生"
    override val kanaAutoPlayWritingMessage: String = "カードが表示されると、かなの読みを音声で再生します"
    override val kanaAutoPlayReadingMessage: String = "答えを表示すると、かなの読みを音声で再生します"
    override val noKanjiTranslationsLabel: String = "[翻訳なし]"

    override val variantsTitle: String = "異体字"
    override val variantsHint: String = "クリックして表示"
    override val unicodeTitle: (String) -> String = EnglishLetterPracticeStrings.unicodeTitle
    override val strokeCountTitle: (count: Int) -> String = { "${it}画" }
}

object JapaneseVocabPracticeStrings : VocabPracticeStrings {
    override val configurationTitle: (String) -> String = { "単語練習・$it" }
    override val readingMeaningConfigurationTitle: String = "常に意味の表示"
    override val readingMeaningConfigurationMessage: String =
        "回答が選択されていない場合の意味の表示を選択してください"
    override val readingTypingConfigurationTitle: String = "入力で回答"
    override val readingTypingConfigurationMessage: String =
        "選択肢から選ぶ代わりに読みを入力します。デッキごとに保存されます"
    override val readingTypingMixedMessage: String =
        "この練習のデッキで設定が異なります。タップすると、すべてのデッキで入力をオン／オフにします"
    override val readingTypingFieldHint: String = "読み"
    override val readingTypingCheckButton: String = "確認"
    override val readingTypingNextPartButton: String = "次の部分へ"
    override val readingDontKnowButton: String = "わからない"
    override val readingAskedOnLabel: String = "音読み"
    override val readingAskedKunLabel: String = "訓読み"
    override val readingTypedRecallLabel: String = "入力: よく覚えている単語です"
    override val readingNarrowedSuggestion: String = "選択肢が絞られた後に答えました"
    override val readingTypingYourAnswerLabel: String = "回答："
    override val readingTypingCorrectAnswerLabel: String = "正解："
    override val readingWrongPartsTitle: String = "間違えた部分"
    override val readingWrongPartMessage: (String, String, String) -> String =
        { part, correct, answer -> "$part：$correct（あなたの回答：$answer）" }
    override val readingWrongPartDontKnowMessage: (String, String) -> String =
        { part, correct -> "$part：$correct（わからなかった）" }
    override val detailsButton: String = "詳細"
    override val sentenceFuriganaToggle: String = "ふりがな"
}

object JapaneseInfoScreenStrings : InfoScreenStrings {
    override val strokesMessage: (count: Int) -> AnnotatedString = {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${it}画") }
        }
    }
    override val clipboardCopyMessage: String = "コピーしました"
    override val radicalsSectionTitle: (count: Int) -> String = { "部首 ($it)" }
    override val noRadicalsMessage: String = "部首なし"
    override val wordsSectionTitle: (count: Int) -> String = { "単語 ($it)" }
    override val romajiMessage: (romaji: List<String>) -> String = {
        "ローマ字: ${it.joinToString { "「$it」" }}"
    }
    override val gradeMessage: (grade: Int) -> String = {
        when {
            it <= 6 -> "常用漢字，小学校${it}年で学習"
            it == 8 -> "常用漢字，中学校以降で学習"
            it >= 9 -> "人名用漢字"
            else -> throw IllegalStateException("Unknown grade $it")
        }
    }
    override val jlptMessage: (level: Int) -> String = { "JLPT レベル$it" }
    override val frequencyMessage: (frequency: Int) -> String = {
        "新聞頻出漢字の2500中${it}番目"
    }

}

object JapaneseFlagStrings : FlagStrings {
    override val flag: String = "Claudeに質問"
    override val flagged: String = "質問中"
    override val dialogTitle: String = "Claudeに質問"
    override val dialogHint: String = "質問内容(任意)"
    override val dialogSave: String = "保存"
    override val dialogCancel: String = "キャンセル"
    override val dialogRemove: String = "フラグを外す"
    override val historyTitle: String = "Claudeへの質問"
    override val historyOpen: (String) -> String = { "$it に質問、返答待ち" }
    override val historyResolved: (String, String) -> String = { created, resolved ->
        "$created に質問、$resolved に回答"
    }
    override val replyLabel: String = "Claude"
}

object JapaneseNotesStrings : NotesStrings {
    override val newFromClaude: (Int) -> String = { "Claudeからの新着: $it" }
    override val newFromClaudeTitle: String = "Claudeからの新着"
    override val newFromClaudeEmpty: String = "新着はありません"
    override val sectionTitle: String = "メモ"
    override val myNoteLabel: String = "自分のメモ"
    override val myNoteHint: String = "メモを追加"
    override val hintButton: String = "ヒント: 自分のメモ"
    override val hintUsed: String = "メモをヒントにして答えました"
    override val claudeLabel: String = "Claude"
    override val editButton: String = "メモを編集"
    override val doneButton: String = "完了"
    override val addButton: String = "メモを追加"
    override val dialogTitle: String = "自分のメモ"
    override val dialogSave: String = "保存"
    override val dialogCancel: String = "キャンセル"
    override val showMore: String = "もっと見る"
    override val showLess: String = "閉じる"
    override val expandByDefaultTitle: String = "メモを最初から全文表示"
    override val expandByDefaultMessage: String = "すべてのメモを全文で表示し、リンクで折りたたみます"
    override val folderTitle: String = "メモフォルダ"
    override val folderNotSet: String = "未設定。フォルダを選択すると、Claudeのメモを読み込み、自分のメモを書き出します"
    override val lastImport: (String?) -> String = {
        if (it == null) "まだ読み込まれていません" else "最終読み込み: $it"
    }
    override val folderDialogMessage: String =
        "アプリを開くと、このフォルダの claude-notes.json からClaudeのメモを読み込みます。自分のメモは my-notes.json に書き出されます。"
    override val folderChoose: String = "フォルダを選択"
    override val folderChange: String = "変更"
    override val folderClear: String = "解除"
    override val folderClose: String = "閉じる"
}

object JapaneseReminderNotificationStrings : ReminderNotificationStrings {
    override val channelName: String = "リマインダー通知"
    override val title: String = "勉強の時間です！"
    override val noDetailsMessage: String = "日本語の学習を続ける"
    override val newOnlyMessage: (Int) -> String = {
        "今日は未習うカードが${it}枚あります"
    }
    override val dueOnlyMessage: (Int) -> String = {
        "今日は復習するカードが${it}枚あります"
    }
    override val message: (Int, Int) -> String = { new, due ->
        "今日は未習うカードが${new}枚、復習するカードが${due}枚あります"
    }
}

object JapaneseAccountScreenStrings : AccountScreenStrings {
    override val title = "アカウント"
    override val loggedOutMessage = "ログインしていません"
    override val signInButton = "ログイン"
    override val signOutButton = "ログアウト"
    override val emailTitle = "メールアドレス"
    override val subscriptionTitle = "サブスクリプション"
    override val subscriptionStatusActive = "アクティブ"
    override val subscriptionStatusExpired = "期限切れ"
    override val subscriptionStatusInactive = "非アクティブ"
    override val subscriptionValidUntilTemplate = "有効期限: %s"
    override val issueNoConnectionTitle = "接続なし"
    override val issueNoConnectionMessage = "キャッシュされたデータを表示中"
    override val issueSessionExpiredTitle = "セッションの有効期限が切れました"
    override val issueSessionExpiredMessage = "再ログインするにはクリックしてください"
    override val issueSubscriptionOutdatedTitle = "サブスクリプションの状態が古いです"
    override val issueSubscriptionOutdatedMessage = "更新するにはクリックしてください"
    override val issueOtherTitle = "エラー"
    override val issueOtherMessageFallback = "不明なエラー"
}

object JapaneseSyncScreenStrings : SyncScreenStrings {
    override val title = "同期（プレビュー）"
    override val guideTitle: String = "進捗をデバイス間で同期する"
    override val guideMessage =
        "データを自動的にクラウドにアップロードし、バックアップとして保存し、すべてのデバイス間で同期を保つ"
    override val guideStepAccountTitle = "アカウントを作成してログインする"
    override val guideStepAccountMessage: String = "アカウント画面に移動する"
    override val guideStepSubscriptionTitle =
        "サブスクリプションを購入する（プレビュー期間中は無料）"
    override val guideStepSubscriptionMessage: String =
        "更新情報はDiscordで確認してください"
    override val accountErrorMessage: String = "アカウントに問題があります"
    override val syncButton = "今すぐ同期"
    override val statusTitle = "ステータス"
    override val statusMessageLoading = "サーバーの更新を確認中..."
    override val statusMessageDataDiffer = "ローカルデータとリモートデータが異なります"
    override val statusMessageLocalNewer = "更新されたデータをアップロードできます"
    override val statusMessageUpToDate = "サーバーと同期済み"
    override val statusMessageError = "エラー"
    override val statusMessageUploading = "アップロード中"
    override val statusMessageDownloading = "ダウンロード中"
    override val statusMessageCanceled =
        "キャンセルされました。再開するには同期ボタンをクリックしてください"
    override val localDataTitle = "ローカルデータ"
    override val localDataIdTemplate = "ID: %s"
    override val localDataTimestampTemplate = "タイムスタンプ: %s"

    override val errorNoConnectionTitle = "接続なし"
    override val errorNoConnectionMessage = "サーバーにアクセスできませんでした"
    override val errorSessionExpiredTitle = "セッションの有効期限が切れました"
    override val errorSessionExpiredMessage = "再ログインするにはクリックしてください"
    override val errorNoSubscriptionTitle = "サブスクリプションの状態が古いです"
    override val errorNoSubscriptionMessage = "アカウント画面でサブスクリプションを更新してください"
    override val errorOtherTitle = "エラー"
    override val errorOtherMessageFallback = "不明なエラー"
}

object JapaneseSyncDialogStrings : SyncDialogStrings {
    override val title = "同期"
    override val buttonCancel = "キャンセル"
    override val buttonUpload = "アップロード"
    override val buttonDownload = "ダウンロード"
    override val buttonAccount = "アカウント"
    override val uploadingMessage = "アップロード中..."
    override val downloadingMessage = "ダウンロード中..."
    override val conflictRemoteNewerTitle = "新しいデータが見つかりました"
    override val conflictRemoteNewerMessage = "サーバー上のデータはローカルコピーより新しいです"
    override val conflictIncompatibleTitle = "データの競合"
    override val conflictIncompatibleMessage =
        "リモートとローカルの両方のデータが変更されました。結果をマージできません"
    override val errorNoNetworkTitle = "ネットワークなし"
    override val errorNoNetworkMessage = "ネットワーク接続を確立できませんでした"
    override val errorNoSubscriptionTitle = "サブスクリプションの期限切れ"
    override val errorNoSubscriptionMessage =
        "サブスクリプションの期限が切れました。同期は無効になります。アカウント画面でサブスクリプションの状態を更新してください"
    override val errorNotAuthenticatedTitle = "セッションの有効期限が切れました"
    override val errorNotAuthenticatedMessage = "アカウントに再ログインしてください"
    override val errorUnexpectedErrorTitle = "予期しないエラー"
    override val errorUnexpectedErrorMessage = "不明な問題が発生しました"
    override val errorUnsupportedDataTitle = "サーバー上のデータはサポートされていません"
    override val errorUnsupportedDataMessage =
        "サーバー上のデータはアプリの新しいバージョンで作成されました。現在インストールされているバージョンと互換性がありません。データを取得するにはアプリを更新するか、ローカルデータをサーバーにアップロードしてください"
}

object JapaneseSyncSnackbarStrings : SyncSnackbarStrings {
    override val errorNoConnection = "接続なし"
    override val errorNoSubscription = "サブスクリプションの期限切れ"
    override val errorNotAuthenticated = "ログインデータの有効期限切れ"
    override val errorDataNotSupported = "リモートデータがサポートされていません"
    override val errorMessageTemplate = "同期エラー: %s"
    override val errorMessageNoReason = "同期エラー"
    override val actionButton = "詳細"
}

object JapaneseSpeechStrings : SpeechStrings {
    override val playButton: String = "音声を再生"
    override val autoPlayTitle: String = "回答後に単語の音声を再生"
    override val autoPlayMessage: String = "カードに回答すると単語の読みを音声で再生します"
    override val noVoiceMessage: String =
        "日本語の音声が入っていません。Androidの設定の「テキスト読み上げ」で追加してから、" +
                "もう一度お試しください"
    override val engineTitle: String = "音声合成エンジン"
    override val engineAutomatic: String = "自動"
    override fun engineAutomaticUsing(engine: String): String = "自動（$engine）"
    override val engineCannotSpeak: String =
        "このエンジンは日本語を読み上げられません。日本語の音声を追加するか、別のエンジンを選んでください"
    override val voiceTitle: String = "音声"
    override val voiceDefault: String = "エンジンの既定"
}

object JapaneseWordReadingStrings : WordReadingStrings {
    override val chooserTitle: String = "読み"
    override val chooserMessage: String = "この単語には複数の読みがあります。カードで確認する読みを選んでください"
    override val changeConfirmTitle: String = "読みを変更しますか？"
    override val changeConfirmMessage: (String, String) -> String = { word, newReading ->
        "$word はすでに学習済みです。復習履歴とスケジュールはそのままで、" +
                "今後は $newReading を確認するカードになります"
    }
    override val changeConfirmAccept: String = "変更する"
    override val changeConfirmCancel: String = "今の読みのままにする"
}

object JapaneseClaudeSetsStrings : ClaudeSetsStrings {
    override val sectionTitle: String = "Claudeから"
    override val setSummary: (Int, Int, Int) -> String = { matched, total, due ->
        "${total}件中${matched}件がカードと一致、${due}件が復習待ち"
    }
    override val setNothingMatched: (Int) -> String = { total -> "${total}件のどれもカードと一致しません" }
    override val chooseTypeTitle: String = "練習の種類"
    override val chooseTypeOption: (String, Int) -> String = { type, count -> "$type（${count}）" }
    override val chooseTypeCancel: String = "キャンセル"
    override val suggestionSummary: (Int) -> String = { "おすすめの単語：${it}語" }
    override val suggestionDismiss: String = "却下"
    override val suggestionMissing: String = "この提案はファイルにありません"
    override val suggestionAddSelected: (Int) -> String = { "${it}語をデッキに追加" }
    override val suggestionAlreadyInDeck: String = "すでにデッキにあります"
    override val suggestionCantAdd: String = "読みがないため追加できません"
    override val addDialogTitle: (Int) -> String = { "${it}語をデッキに追加" }
    override val addDialogNewDeck: String = "新しいデッキ"
    override val addDialogNewDeckHint: String = "デッキ名"
    override val addDialogAdd: String = "追加"
    override val addDialogCancel: String = "キャンセル"
    override val addDialogDone: (Int) -> String = { "${it}語を追加しました" }
}

object JapaneseDeckListStrings : DeckListStrings {
    override val importMenuItem: String = "リストを取り込む"
    override val shareMenuItem: String = "リストを共有"
    override val saveMenuItem: String = "リストをファイルに保存"
    override val menuContentDescription: String = "その他"
    override val importTitle: String = "リストを取り込む"
    override val importWordsHint: String = "1行に1語。表記、必要ならタブかカンマに続けてかなの読み。"
    override val importLettersHint: String = "1行に1文字。"
    override val importPlaceholder: String = "ここにリストを貼り付け"
    override val openFile: String = "テキスト／CSVファイルを開く"
    override val check: String = "リストを確認"
    override val nothingFound: String = "リストが空です"
    override val matchedTitle: (Int) -> String = { "見つかった（$it）" }
    override val ambiguousTitle: (Int) -> String = { "読みを選択（$it）" }
    override val ambiguousHint: String = "選ぶまで追加されません"
    override val unmatchedTitle: (Int) -> String = { "見つからない（$it）" }
    override val newLettersTitle: (Int) -> String = { "追加する（$it）" }
    override val alreadyInDeck: String = "すでにこのデッキにあります"
    override val addButton: (Int) -> String = { "${it}件をデッキに追加" }
    override val added: (Int) -> String = { "${it}件を追加しました" }
    override val backToInput: String = "リストを編集"
    override val exportFileName: (String) -> String = { "$it.txt" }
    override val exportEmpty: String = "デッキが空です"
}

object JapaneseTextAnalysisStrings : TextAnalysisStrings {
    override val configurationTitle: String = "分析"
    override val onDeviceTitle: String = "この端末で分析"
    override val onDeviceDescription: String = "Kuromoji（IPADIC辞書）を使います。オフラインで動作し、アカウントは不要です。"
    override val onDeviceUnavailable: String = "この環境では使えません"
    override val close: String = "閉じる"
    override val title: String = "テキスト分析"
    override val historyTitle: String = "最近の分析"
    override val historyEmpty: String = "まだ分析したテキストはありません"
    override val showHistory: String = "最近の分析"
    override val showAnalysis: String = "分析に戻る"
    override val settings: String = "分析の方法"
    override val inputPlaceholder: String = "分析する日本語の文"
    override val analyse: String = "分析する"
    override val characterCount: (count: Int, limit: Int) -> String = { count, limit -> "$count/$limit" }
    override val emptyMessage: String = "日本語を入力するか貼り付けてください。他のアプリで文字を選んで「Kanji Dojo」を選ぶこともできます。"
    override val error: (message: String) -> String = { "分析できませんでした：$it" }
    override val hideKnownFurigana: String = "知っている語のふりがなを隠す"
    override val wordsTitle: (count: Int) -> String = { "単語 ${it}語" }
    override val noWords: String = "辞書にある単語はありません"
    override val statusKnown: String = "既知"
    override val statusInDeck: String = "デッキにあり"
    override val statusNew: String = "新出"
    override val tickedCount: (count: Int) -> String = { "${it}語を選択中" }
    override val addWords: String = "新しい単語をデッキに追加…"
    override val addKanji: String = "漢字を文字デッキに追加…"
    override val lookupNoJapanese: String = "選んだテキストに日本語がありません"
    override val paste: String = "貼り付け"
    override val pasteEmpty: String = "クリップボードにテキストがありません"
}

object JapaneseInfoExtrasStrings : InfoExtrasStrings {
    override val vocabGroupOn: (String) -> String = { "音読み: $it" }
    override val vocabGroupKun: (String) -> String = { "訓読み: $it" }
    override val vocabGroupOther: String = "その他"
    override val historyTitle: String = "学習履歴"
    override val historyEmpty: String = "まだ練習していません"
    override val practiceTypeName: (SrsPracticeType) -> String = {
        when (it) {
            SrsPracticeType.LetterWriting -> "書き"
            SrsPracticeType.LetterReading -> "読み"
            SrsPracticeType.VocabFlashcard -> "フラッシュカード"
            SrsPracticeType.VocabReadingPicker -> "読み選択"
            SrsPracticeType.VocabWriting -> "書き"
            SrsPracticeType.VocabMeaningQuiz -> "意味クイズ"
            SrsPracticeType.VocabReverseQuiz -> "逆引きクイズ"
            SrsPracticeType.SentenceReading -> JapaneseSentenceStrings.practiceTypeName
        }
    }
    override val status: (FsrsCardStatus) -> String = {
        when (it) {
            FsrsCardStatus.New -> "新規"
            FsrsCardStatus.Learning -> "学習中"
            FsrsCardStatus.Review -> "復習"
            FsrsCardStatus.Relearning -> "再学習中"
        }
    }
    override val due: (String) -> String = { "期限 $it" }
    override val lapses: (Int) -> String = { "忘却 $it 回" }
    override val reviews: (Long) -> String = { "復習 $it 回" }
    override val passRate: (Int?) -> String = { if (it == null) "正答率なし" else "正答率 $it%" }
    override val lastReviews: String = "直近の復習"
    override val reviewLine: (String, String, String) -> String = { date, grade, seconds ->
        "$date  $grade  $seconds 秒"
    }
    override val gradeName: (Int) -> String = {
        when (it) {
            1 -> "もう一度"
            2 -> "難しい"
            3 -> "良い"
            4 -> "簡単"
            else -> it.toString()
        }
    }
    override val decksTitle: String = "所属デッキ"
    override val lookalikesTitle: String = "似ている漢字"
}

object JapaneseTypefaceStrings : TypefaceStrings {
    override val varyTitle: String = "カードの書体を変える"
    override val varyMessage: String =
        "出題される単語や漢字を、毎回、システム書体・明朝体・教科書体のいずれかで表示します"
    override val modeOff: String = "オフ"
    override val modeEveryCard: String = "すべてのカード"
    override val modeMoreAsILearn: String = "覚えるにつれて"
    override val modeMoreAsILearnMessage: String =
        "よく覚えたカードほど他の書体で表示することが多くなり、新しいカードはいつもの書体で表示します。"
}


object JapaneseWidgetStrings : WidgetStrings {
    override val reviewDueShortcut: String = "期限の復習"
    override val nothingDue: String = "期限のカードはありません"
    override val streakDays: (Int) -> String = { "${it}日連続" }
    override val pinShortcut: String = "ホーム画面に追加"
    override val pinUnsupported: String = "このランチャーはショートカットを追加できません"
    override val pinnedShortcutLabel: (String) -> String = { it }
}

object JapanesePitchAccentStrings : PitchAccentStrings {
    override val settingTitle: String = "アクセントを表示"
    override val settingMessage: String = "単語の読みの高い拍の上に線を引き、下がり目に印を付けます"
    override val accentNumber: (Int) -> String = { "[$it]" }
}
