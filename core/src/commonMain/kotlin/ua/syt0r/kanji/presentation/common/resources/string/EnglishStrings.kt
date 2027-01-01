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
import ua.syt0r.kanji.presentation.screen.main.screen.feedback.FeedbackScreen
import kotlin.time.Duration

object EnglishStrings : Strings {

    override val appName: String = "Kanji Dojo"

    override val hiragana: String = "Hiragana"
    override val katakana: String = "Katakana"

    override val kunyomi: String = "Kun"
    override val onyomi: String = "On"

    override val loading: String = "Loading"

    override val letterPracticeTypeWriting: String = "Writing"
    override val letterPracticeTypeReading: String = "Flashcards"
    override val vocabPracticeTypeFlashcard: String = "Flashcards"
    override val vocabPracticeTypeReadingPicker: String = "Reading Picker"
    override val vocabPracticeTypeWriting: String = "Writing"

    override val reviewStateDone: String = "Done"
    override val reviewStateDue: String = "Due"
    override val reviewStateNew: String = "New"

    override val home: HomeStrings = EnglishHomeStrings
    override val commonDashboard = EnglishCommonDashboardStrings
    override val dailyLimit: DailyLimitStrings = EnglishDailyLimitStrings
    override val tutorialDialog: TutorialDialogStrings = EnglishTutorialDialogStrings

    override val stats: StatsStrings = EnglishStatsStrings
    override val search: SearchStrings = EnglishSearchStrings
    override val alternativeDialog: AlternativeDialogStrings = EnglishAlternativeDialogStrings

    override val settings: SettingsStrings = EnglishSettingsStrings
    override val reminderDialog: ReminderDialogStrings = EnglishReminderDialogStrings
    override val about: AboutStrings = EnglishAboutStrings
    override val backup: BackupStrings = EnglishBackupStrings
    override val feedback: FeedbackStrings = EnglishFeedbackStrings
    override val sponsor: SponsorStrings = EnglishSponsorStrings

    override val account: AccountScreenStrings = EnglishAccountScreenStrings
    override val sync: SyncScreenStrings = EnglishSyncScreenStrings
    override val syncDialog: SyncDialogStrings = EnglishSyncDialogStrings
    override val syncSnackbar: SyncSnackbarStrings = EnglishSyncSnackbarStrings

    override val deckPicker: DeckPickerStrings = EnglishDeckPickerStrings
    override val deckEdit: DeckEditStrings = EnglishDeckEditStrings
    override val deckDetails: DeckDetailsStrings = EnglishDeckDetailsStrings
    override val commonPractice: CommonPracticeStrings = EnglishCommonPracticeStrings
    override val letterPractice: LetterPracticeStrings = EnglishLetterPracticeStrings
    override val vocabPractice: VocabPracticeStrings = EnglishVocabPracticeStrings
    override val info: InfoScreenStrings = EnglishInfoScreenStrings
    override val notes: NotesStrings = EnglishNotesStrings
    override val deckLists: DeckListStrings = EnglishDeckListStrings
    override val widget: WidgetStrings = EnglishWidgetStrings
    override val claudeSets: ClaudeSetsStrings = EnglishClaudeSetsStrings
    override val flags: FlagStrings = EnglishFlagStrings
    override val speech: SpeechStrings = EnglishSpeechStrings
    override val wordReading: WordReadingStrings = EnglishWordReadingStrings
    override val textAnalysis: TextAnalysisStrings = EnglishTextAnalysisStrings
    override val infoExtras: InfoExtrasStrings = EnglishInfoExtrasStrings
    override val typeface: TypefaceStrings = EnglishTypefaceStrings
    override val pitchAccent: PitchAccentStrings = EnglishPitchAccentStrings
    override val vocabQuiz: VocabQuizStrings = EnglishVocabQuizStrings
    override val vocabCardSides: VocabCardSidesStrings = EnglishVocabCardSidesStrings
    override val recentlyLearnt: RecentlyLearntStrings = EnglishRecentlyLearntStrings
    override val sentences: SentenceStrings = EnglishSentenceStrings
    override val mixedReview: MixedReviewStrings = EnglishMixedReviewStrings
    override val kanjiParts: KanjiPartStrings = EnglishKanjiPartStrings

    override val urlPickerMessage: String = "Open With"
    override val urlPickerErrorMessage: String = "Web browser not found"

    override val reminderNotification: ReminderNotificationStrings =
        EnglishReminderNotificationStrings

}

object EnglishHomeStrings : HomeStrings {
    override val screenTitle: String = "Kanji Dojo"
    override val generalDashboardTabLabel: String = "Home"
    override val lettersDashboardTabLabel: String = "Letters"
    override val vocabDashboardTabLabel: String = "Vocab"
    override val statsTabLabel: String = "Stats"
    override val dailyTargetProgress: (Int, Int) -> String = { done, target -> "$done of $target" }
    override val searchTabLabel: String = "Search"
    override val settingsTabLabel: String = "Settings"
}

object EnglishCommonDashboardStrings : CommonDashboardStrings {

    override val emptyScreenMessage: (inlineIconId: String) -> AnnotatedString = { inlineIconId ->
        buildAnnotatedString {
            append("Create deck by clicking on ")
            appendInlineContent(inlineIconId)
            append(" button. Decks are used to track your progress")
        }
    }

    override val mergeButton: String = "Merge"
    override val mergeCancelButton: String = "Cancel"
    override val mergeAcceptButton: String = "Merge"
    override val mergeTitle: String = "Merge multiple decks into one"
    override val mergeTitleHint: String = "Enter title here"
    override val mergeSelectedCount: (Int) -> String = { "$it selected" }
    override val mergeClearSelectionButton: String = "Clear"

    override val mergeDialogTitle: String = "Merge Confirmation"
    override val mergeDialogMessage: (String, List<String>) -> String = { newTitle, mergedTitles ->
        "Following ${mergedTitles.size} decks will be merged into the new \"$newTitle\" deck: ${mergedTitles.joinToString()}"
    }
    override val mergeDialogCancelButton: String = "Cancel"
    override val mergeDialogAcceptButton: String = "Merge"

    override val sortButton: String = "Sort"
    override val sortCancelButton: String = "Cancel"
    override val sortAcceptButton: String = "Apply"
    override val sortTitle: String = "Change decks order"
    override val sortByTimeTitle: String = "Sort by last review time"

    override val itemTimeMessage: (Duration?) -> String = {
        "Last review: " + when {
            it == null -> "Never"
            it.inWholeDays == 1L -> "1 day ago"
            it.inWholeDays > 0 -> "${it.inWholeDays} days ago"
            else -> "< 1 day ago"
        }
    }
    override val itemTotal: String = "Total"
    override val itemDone: String = "Done"
    override val itemReview: String = "Due"
    override val itemNew: String = "New"
    override val dailyPracticeTitle: String = "Daily practice"
    override val dailyPracticeNew: (Int) -> String = { "New ($it)" }
    override val dailyPracticeDue: (Int) -> String = { "Due ($it)" }
    override val itemGraphProgressTitle: String = "Completion"

    override val selectedPracticeTypeTemplate: (practiceType: String) -> String = {
        "Practice Type: $it"
    }
}

object EnglishDailyLimitStrings : DailyLimitStrings {
    override val enableSwitchTitle: String = "Daily Limit"
    override val enableSwitchDescription: String =
        "Limit the number of daily reviews prompted by the app"
    override val lettersSectionTitle: String = "Letters"
    override val vocabSectionTitle: String = "Vocab"
    override val combinedLimitSwitchTitle: String = "Combined Limit"
    override val combinedLimitSwitchDescription: String = "Share limit across all practice types"
    override val newLabel: String = "New"
    override val dueLabel: String = "Due"
    override val noteMessage: String =
        "Note: Writing and reading reviews are counted separately towards the limit"
    override val button: String = "Save"
    override val changesSavedMessage: String = "Done"
}

object EnglishTutorialDialogStrings : TutorialDialogStrings {
    override val title: String = "Tutorial"

    override val page1: String = """
        • The app uses the Spaced Repetition System (SRS) - a highly effective learning method that optimizes the timing of reviews based on how well you remember information
        • When you do a review the SRS schedules a follow-up review according to your recall ability
        • If you recall an item easily, the interval between reviews increases. If you struggle, the interval is shortened
    """.trimIndent()

    override val page2Top: String = """
        • To estimate your recall ability the app will offer you various rating options after review
    """.trimIndent()

    override val page2Bottom: String = """
        • Choose the option that best matches your ability to recall the item you're reviewing
        • Grading your own answers allows the app to adjust the learning pace according to individual memory capabilities
    """.trimIndent()

    override val page3Top: String = """
        • Every day, the status of each reviewed item is updated
        • The app will let you review several new items and due items that are past their scheduled review time
    """.trimIndent()

    override val page3Bottom: String = """
        • You can set a daily limit to control your workload at a comfortable level
    """.trimIndent()

    override val page4Top: String = """
        • To start using the app create a deck
        • Decks are used to organize the items you want to master. There are letter and vocab decks in the app
    """.trimIndent()

    override val page4Bottom: String = """
        • You can create your own decks from scratch or select from several pre-made ones
    """.trimIndent()

    override val page5: String = """
        • Once any deck is created you can start doing reviews
        • There are several practice modes available, check them all
        • Stay consistent - regular practice is key to making steady progress. Don't hesitate to lower your daily limit to avoid burnout
        • Good luck on your way to mastering Japanese! \(^_^)/
    """.trimIndent()
}

private val months = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug",
    "Sep", "Oct", "Nov", "Dec"
)

private fun formatDuration(duration: Duration): String = when {
    duration.inWholeHours > 0 -> "${duration.inWholeHours}h ${duration.inWholeMinutes % 60}m"
    duration.inWholeMinutes > 0 -> "${duration.inWholeMinutes}m ${duration.inWholeSeconds % 60}s"
    else -> "${duration.inWholeSeconds}s"
}

object EnglishStatsStrings : StatsStrings {
    override val todayTitle: String = "Today"
    override val monthTitle: String = "This month"
    override val monthLabel: (day: LocalDate) -> String = {
        it.run { "${months[monthNumber - 1]}, $year" }
    }
    override val yearTitle: String = "This year"
    override val yearDaysPracticedLabel = { practicedDays: Int, daysInYear: Int ->
        "Days practiced: $practicedDays/$daysInYear"
    }
    override val totalTitle: String = "Total"
    override val timeSpentTitle: String = "Time spent"
    override val reviewsCountTitle: String = "Reviews"
    override val formattedDuration: (Duration) -> String = { formatDuration(it) }
    override val uniqueLettersReviewed: String = "Unique letters reviewed"
    override val uniqueWordsReviewed: String = "Unique words reviewed"
    override val newCardsTitle: String = "New cards"
    override val passRateTitle: String = "Pass rate"
    override val passRateNote: String = "Hard counts as a pass; only Again is a fail"
    override val chosenDayTitle: String = "A day"
    override val pickDay: String = "Pick a day"
    override val pickDayConfirm: String = "Show"
    override val pickDayCancel: String = "Cancel"
    override val noReviews: String = "No reviews"
    override val passRatesSectionTitle: String = "Pass rate by practice type"
    override val passRatesNote: String = "Pass rate (Hard counts as a pass)"
    override val last7Days: String = "7 days"
    override val last30Days: String = "30 days"
    override val allTime: String = "All time"
    override val learningStage: String = "Learning"
    override val reviewStage: String = "In review"
    override val noData: String = "–"
    override val forecastSectionTitle: String = "Forecast"
    override val overdueNow: (Int) -> String = { "Overdue now: $it" }
    override val forecastToday: String = "Today"
    override val forecastDayHint: String = "Cards due per day, next 14 days"
    override val answerTimeSectionTitle: String = "Answer time"
    override val answerTimeNote: String = "Last 30 days"
    override val answerTimeSourceLog: String = "from the answer log"
    override val answerTimeSourceDuration: String = "from whole-review time"
    override val answerTimeSourceMixed: String = "from the answer log where logged, else review time"
    override val median: String = "Median"
    override val percentile90: String = "90th percentile"
    override val leechesSectionTitle: String = "Leeches"
    override val leechesDescription: String = "Cards with 3 or more lapses, or 4 or more Agains in 30 days"
    override val leechesCount: (Int) -> String = { "$it cards" }
    override val leechesList: String = "Show the list"
    override val leechesEmpty: String = "No leeches"
    override val leechLapses: (Int) -> String = { "$it lapses" }
    override val leechAgains: (Int) -> String = { "$it Agains in 30 days" }
    override val lettersSectionTitle: String = "Letters"
    override val kanaReviewed: String = "Unique kana reviewed"
    override val kanjiReviewed: String = "Unique kanji reviewed"
    override val typeLabel: (SrsPracticeType) -> String = {
        when (it) {
            SrsPracticeType.LetterWriting -> "Letters: writing"
            SrsPracticeType.LetterReading -> "Letters: reading"
            SrsPracticeType.VocabFlashcard -> "Words: flashcard"
            SrsPracticeType.VocabReadingPicker -> "Words: reading picker"
            SrsPracticeType.VocabWriting -> "Words: writing"
            SrsPracticeType.VocabMeaningQuiz -> "Words: meaning quiz"
            SrsPracticeType.VocabReverseQuiz -> "Words: reverse quiz"
            SrsPracticeType.SentenceReading -> EnglishSentenceStrings.typeLabel
        }
    }
    override val sessionDetails: String = "Details"
    override val sessionDetailsTitle: String = "This session"
    override val sessionDetailsClose: String = "Close"
    override val gradeLabel: (Int) -> String = {
        when (it) { 1 -> "Again"; 2 -> "Hard"; 3 -> "Good"; else -> "Easy" }
    }
    override val wrongParts: (List<String>) -> String = { "Wrong: ${it.joinToString(", ")}" }
    override val narrowedParts: (List<String>) -> String = { "After the options narrowed: ${it.joinToString(", ")}" }
    override val strokeMistakes: (Int) -> String = { "$it stroke mistakes" }
    override val answerSeconds: (Long) -> String = { "${it / 1000}.${(it % 1000) / 100} s" }
}

object EnglishSearchStrings : SearchStrings {
    override val inputHint: String = "Kanji, kana, romaji or English"
    override val charactersTitle: (count: Int) -> String = { "Letters ($it)" }
    override val wordsTitle: (count: Int) -> String = { "Words ($it)" }
    override val historyTitle: String = "Recent searches"
    override val historyClear: String = "Clear"
    override val historyRemove: String = "Remove"
    override val radicalsSheetTitle: String = "Search by radicals"
    override val radicalsFoundCharacters: String = "Found letters"
    override val radicalsEmptyFoundCharacters: String = "Nothing found"
    override val radicalSheetRadicalsSectionTitle: String = "Radicals"
}

object EnglishAlternativeDialogStrings : AlternativeDialogStrings {
    override val title: String = "Alternative expressions"
    override val readingsTitle: String = "Readings"
    override val meaningsTitle: String = "Meanings"
    override val reportButton: String = "Report"
    override val closeButton: String = "Close"
}

object EnglishSettingsStrings : SettingsStrings {
    override val analyticsTitle: String = "Analytics"
    override val analyticsMessage: String = "Allow sending anonymous app usage data"
    override val themeTitle: String = "Theme"
    override val themeSystem: String = "System"
    override val themeLight: String = "Light"
    override val themeDark: String = "Dark"
    override val themeAmoled: String = "AMOLED"
    override val reminderTitle: String = "Reminder Notification"
    override val reminderEnabled: String = "Enabled"
    override val reminderDisabled: String = "Disabled"
    override val defaultTab: String = "Default Tab"
    override val feedbackTitle: String = "Feedback"
    override val account: String = "Account"
    override val sync: String = "Sync (Preview)"
    override val backupTitle: String = "Backup & Restore"
    override val aboutTitle: String = "About"
    override val dayStartTitle: String = "Day starts at"
    override val dailyTargetTitle: String = "Daily review target"
    override val dailyTargetMessage: String =
        "Only shown on the home screen and widget. It never limits or forces reviews."
    override val dailyTargetValue: (Int) -> String = { "$it reviews" }
    override val pickerDialogCancel: String = "Cancel"
    override val pickerDialogApply: String = "Apply"
    override val onReadingsKatakanaTitle: String = "On readings in katakana"
    override val onReadingsKatakanaMessage: String = "Show on'yomi in katakana on practice cards"
    override val askedReadingKindTitle: String = "Say which kind of reading is asked"
    override val askedReadingKindMessage: String =
        "Reading cards show “On reading” or “Kun reading” under the word until you answer"
    override val typedRecallKnownTitle: String = "Type readings I know well"
    override val typedRecallKnownMessage: String =
        "Sometimes asks for the reading of a well-known word by typing instead of choosing."
    override val narrowOptionsTitle: String = "Narrow the options after a pause"
    override val narrowOptionsMessage: String = "If you haven't answered in time, half the wrong readings fade out."
    override val narrowOptionsOff: String = "Off"
    override val narrowOptionsSeconds: (Int) -> String = { "$it s" }
}

object EnglishReminderDialogStrings : ReminderDialogStrings {
    override val title: String = "Reminder Notification"
    override val noPermissionLabel: String = "Missing notification permission"
    override val noPermissionButton: String = "Grant"
    override val enabledLabel: String = "Enabled"
    override val timeLabel: String = "Time"
    override val cancelButton: String = "Close"
    override val applyButton: String = "Apply"
}

object EnglishAboutStrings : AboutStrings {
    override val title: String = "About"
    override val version: (versionName: String) -> String = { "Version: $it" }
    override val versionChangesTitle: String = "Version Changes"
    override val versionChangesDescription: String = "App changes history"
    override val versionChangesButton: String = "Close"
    override val githubTitle: String = "GitHub"
    override val githubDescription: String = "Source code, bug reports, discussions"
    override val creditsTitle: String = "Credits"
    override val creditsDescription: String = "Used libraries and data sources"
}

object EnglishBackupStrings : BackupStrings {
    override val title: String = "Backup & Restore"
    override val backupButton: String = "Create backup"
    override val restoreButton: String = "Restore from backup"
    override val unknownError: String = "Unknown error"
    override val restoreVersionMessage: (Long, Long) -> String = { backupVersion, currentVersion ->
        "Database version: $backupVersion (Current: $currentVersion)"
    }
    override val restoreTimeMessage: (LocalDateTime) -> String = {
        "Create time: ${it.format(CommonDateTimeFormat)}"
    }
    override val restoreNote: String =
        "Note! All current progress will be replaced with the progress from the selected backup"
    override val restoreApplyButton: String = "Restore"
    override val completeMessage: String = "Done"
}

object EnglishFeedbackStrings : FeedbackStrings {
    override val title: String = "Feedback"
    override val topicTitle: String = "Topic"
    override val topicGeneral: String = "General"
    override val topicExpression: (id: Long, screen: FeedbackScreen) -> String = { id, screen ->
        val screenName: String = when (screen) {
            FeedbackScreen.WritingPractice -> "Writing practice"
            FeedbackScreen.ReadingPractice -> "Reading practice"
            FeedbackScreen.Search -> "Search"
            FeedbackScreen.CharacterInfo -> "Letter info"
            FeedbackScreen.VocabPractice -> "Vocab practice"
        }
        "$screenName, expression $id"
    }
    override val messageLabel: String = "Enter feedback here"
    override val button: String = "Send"
    override val successMessage: String = "Feedback sent"
    override val errorMessage: (String?) -> String = { "Error: $it" }
}

object EnglishSponsorStrings : SponsorStrings {
    override val message: String = """
        Development of Kanji Dojo started in 2021 by a single person and it remains free for all users who want to learn Japanese
        
        If you find the app useful please consider supporting this project financially, every contribution counts
        
        Financial support will allow me to focus more on development, bring extra features, add more voiced content and translations
    """.trimIndent()

}

object EnglishDeckPickerStrings : DeckPickerStrings {

    override val title: String = "Select Deck"

    override val customDeckButton: String = "Create Empty"
    override val kanaTitle: String = "Kana"

    override val kanaDescription = { urlColor: Color ->
        buildAnnotatedString {
            append(
                "Japanese kana characters are a set of syllabic characters used in the Japanese writing system. There are two main types of kana: \n" +
                        " • Hiragana - used for native Japanese words and grammatical elements\n" +
                        " • Katakana - often used for loanwords, names, and technical terms\n" +
                        "Kana characters represent sound units, making them an essential part of reading and writing in the Japanese language. "
            )
            withClickableUrl(
                url = "https://en.wikipedia.org/wiki/Kana",
                color = urlColor
            ) {
                append("More info.")
            }
        }
    }
    override val hiragana: String = "Hiragana"
    override val katakana: String = "Katakana"

    override val jltpTitle: String = "JLPT"
    override val jlptDescription: StringResolveScope<AnnotatedString> = {
        buildAnnotatedString {
            append("The Japanese-Language Proficiency Test, or JLPT, is a standardized criterion-referenced test to evaluate and certify Japanese language proficiency for non-native speakers, covering language knowledge, reading ability, and listening ability. ")
            withClickableUrl(
                url = "https://en.wikipedia.org/wiki/Japanese-Language_Proficiency_Test",
                color = MaterialTheme.extraColorScheme.link
            ) {
                append("More info.")
            }
        }
    }
    override val jlptItem: (level: Int) -> String = { "JLPT・N$it" }

    override val gradeTitle: String = "Grade"
    override val gradeDescription = { urlColor: Color ->
        buildAnnotatedString {
            withClickableUrl("https://en.wikipedia.org/wiki/J%C5%8Dy%C5%8D_kanji", urlColor) {
                append("The Jōyō kanji")
            }
            append(" is a list of 2,136 frequently used characters maintained officially by the Japanese Ministry of Education. ")
            append("All these characters are taught in Japanese schools:\n")
            append(" • 1,026 kanji taught in primary school (Grade 1-6) (the ")
            withClickableUrl("https://en.wikipedia.org/wiki/Ky%C5%8Diku_kanji", urlColor) {
                append("kyōiku kanji")
            }
            append(")\n")
            append(" • 1,110 additional kanji taught in secondary school (Grade 7-12)")
        }
    }
    override val gradeItemNumbered: (Int) -> String = { "Grade $it" }
    override val gradeItemSecondary: String = "Secondary school"
    override val gradeItemNames: String = "Kanji for use in names (Jinmeiyō)"
    override val gradeItemNamesVariants: String = "Jinmeiyō kanji variants of Jōyō"

    override val wanikaniTitle: String = "WaniKani"
    override val wanikaniDescription = { urlColor: Color ->
        buildAnnotatedString {
            append("Kanji lists according to levels on website WaniKani by Tofugu. ")
            withClickableUrl("https://www.wanikani.com/kanji?difficulty=pleasant", urlColor) {
                append("More info. ")
            }
        }
    }
    override val wanikaniItem: (Int) -> String = { "WaniKani Level $it" }

    override val vocabOtherTitle: String = "Other"
    override val vocabOtherDescription: AnnotatedString = buildAnnotatedString {
        append("A collection of small vocabulary decks covering common topics to help you get started")
    }

    override val vocabDeckItemWordsCountLabel: (words: Int) -> String = { "$it words" }

    override val vocabDeckTitleTime: String = "Time"
    override val vocabDeckTitleWeek: String = "Week Days"
    override val vocabDeckTitleCommonVerbs: String = "Common Verbs"
    override val vocabDeckTitleColors: String = "Colors"
    override val vocabDeckTitleRegularFood: String = "Regular Food"
    override val vocabDeckTitleJapaneseFood: String = "Japanese Food"
    override val vocabDeckTitleGrammarTerms: String = "Grammar Terms"
    override val vocabDeckTitleAnimals: String = "Animals"
    override val vocabDeckTitleBody: String = "Body"
    override val vocabDeckTitleCommonPlaces: String = "Common Places"
    override val vocabDeckTitleCities: String = "Cities"
    override val vocabDeckTitleTransport: String = "Transport"

}

object EnglishDeckEditStrings : DeckEditStrings {
    override val createTitle: String = "Create Deck"
    override val ediTitle: String = "Edit Deck"
    override val searchHint: String = "Enter kana or kanji"
    override val editingModeSearchTitle: String = "Search"
    override val editingModeRemovalTitle: String = "Removal"
    override val editingModeDetailsTitle: String = "Details"
    override val vocabDetailsEmptyMessage: (inlineIconId: String) -> AnnotatedString = {
        buildAnnotatedString {
            append("No cards. To add new cards save this deck and use ")
            appendInlineContent(it)
            append(" icon on search screen, during writing reviews and other places in the app")
        }
    }
    override val completeMessage: String = "Done"
    override val saveTitle: String = "Save changes"
    override val saveInputHint: String = "Deck Title"
    override val saveButtonDefault: String = "Save"
    override val saveButtonCompleted: String = "Done"
    override val deleteTitle: String = "Delete confirmation"
    override val deleteMessage: (deckTitle: String) -> String = {
        "Are you sure you want to delete \"$it\" deck?"
    }
    override val deleteButtonDefault: String = "Delete"
    override val deleteButtonCompleted: String = "Done"

    override val unknownTitle: String = "Unknown letters"
    override val unknownMessage: (characters: List<String>) -> String = {
        "Some letters were not found: ${it.joinToString()}"
    }
    override val unknownButton: String = "Close"

    override val leaveConfirmationTitle: String = "Leave confirmation"
    override val leaveConfirmationMessage: String = "All changes will be lost"
    override val leaveConfirmationCancel: String = "Cancel"
    override val leaveConfirmationAccept: String = "Leave"
}

object EnglishDeckDetailsStrings : DeckDetailsStrings {
    override val emptyListMessage: String = "Nothing here"
    override val detailsGroupTitle: (index: Int) -> String = { "Group $it" }
    override val firstTimeReviewMessage: (LocalDateTime?) -> String = {
        "First review time: " + when (it) {
            null -> "Never"
            else -> groupDetailsDateTimeFormatter(it)
        }
    }
    override val lastTimeReviewMessage: (LocalDateTime?) -> String = {
        "Last review time: " + when (it) {
            null -> "Never"
            else -> groupDetailsDateTimeFormatter(it)
        }
    }
    override val groupDetailsButton: String = "Start"

    override val expectedReviewDate: (LocalDate?) -> String =
        { "Expected Review: ${it ?: "-"}" }
    override val lastReviewDate: (LocalDateTime?) -> String = {
        "Last Review: ${it?.date ?: "-"}"
    }
    override val repetitions: (Int) -> String = { "Repetitions: $it" }
    override val lapses: (Int) -> String = { "Lapses: $it" }

    override val dialogCommon: LetterDeckDetailDialogCommonStrings =
        EnglishLetterDeckDetailDialogCommonStrings
    override val filterDialog: FilterDialogStrings = EnglishFilterDialogStrings
    override val sortDialog: SortDialogStrings = EnglishSortDialogStrings
    override val layoutDialog: PracticePreviewLayoutDialogStrings =
        EnglishPracticePreviewLayoutDialogStrings

    override val multiselectTitle: (selectedCount: Int) -> String = { "$it Selected" }
    override val multiselectDataNotLoaded: String = "Loading, wait a moment…"
    override val multiselectNoSelected: String = "Select at least one group"

    override val filterAllLabel: String = "All"
    override val filterNoneLabel: String = "None"
    override val kanaGroupsModeActivatedLabel: String = "Kana Groups Mode"
    override val shareLetterDeckClipboardMessage: String =
        "Letters from deck were copied to the clipboard"

}

object EnglishLetterDeckDetailDialogCommonStrings : LetterDeckDetailDialogCommonStrings {
    override val buttonCancel: String = "Cancel"
    override val buttonApply: String = "Apply"
}

object EnglishFilterDialogStrings : FilterDialogStrings {
    override val title: String = "Filter"
}

object EnglishSortDialogStrings : SortDialogStrings {
    override val title: String = "Sort"
    override val sortOptionAddOrder: String = "Add order"
    override val sortOptionAddOrderHint: String = "↑ New items last\n↓ New items first"
    override val sortOptionFrequency: String = "Frequency"
    override val sortOptionFrequencyHint: String =
        "Occurrence frequency of a character in newspapers\n↑ Frequent first\n↓ Frequent last"
    override val sortOptionName: String = "Name"
    override val sortOptionNameHint: String = "↑ Smaller first\n↓ Smaller last"
    override val sortOptionReviewTime: String = "Expected Review"
    override val sortOptionReviewTimeHint: String =
        "↑ Never reviewed first\n↓ Furthest scheduled first"
}

object EnglishPracticePreviewLayoutDialogStrings : PracticePreviewLayoutDialogStrings {
    override val title: String = "Layout"
    override val singleCharacterOptionLabel: String = "Single Letter"
    override val groupsOptionLabel: String = "Groups"
    override val kanaGroupsTitle: String = "Kana Groups"
    override val kanaGroupsSubtitle: String =
        "Make group sizes according to kana table if practice contains all kana characters"
}

object EnglishCommonPracticeStrings : CommonPracticeStrings {
    override val configurationTitle: String = "Configuration"
    override val configurationSelectedItemsLabel: String = "Selected:"
    override val configurationCharactersPreview: String = "Letters preview"
    override val shuffleConfigurationTitle: String = "Shuffle"
    override val shuffleConfigurationMessage: String = "Randomizes review order"
    override val configurationCompleteButton: String = "Start"

    override val additionalKanaReadingsNote: (List<String>) -> String = {
        "Note: can also be written as ${it.joinToString()}"
    }

    override val formattedSrsInterval: (Duration) -> String = { formattedSrsDuration(it) }
    override val flashcardRevealButton: String = "Show Answer"
    override val undoButton: String = "Undo"
    override val againButton: String = "Again"
    override val hardButton: String = "Hard"
    override val goodButton: String = "Good"
    override val easyButton: String = "Easy"

    override val summaryTimeSpentValue: (Duration) -> String = { formatDuration(it) }

    override val earlyFinishDialogTitle: String = "Finish practice?"
    override val earlyFinishDialogMessage: String =
        "Navigate to the summary, your current progress is already saved"
    override val earlyFinishDialogCancelButton: String = "Cancel"
    override val earlyFinishDialogAcceptButton: String = "Finish"
}

object EnglishLetterPracticeStrings : LetterPracticeStrings {
    override val configurationTitle: (practiceType: String) -> String = { "Letter Practice・$it" }
    override val hintStrokesTitle: String = "Hint Strokes"
    override val hintStrokesMessage: String = "Controls when to show hint strokes for letters"
    override val hintStrokeNewOnlyMode: String = "New only"
    override val hintStrokeAllMode: String = "For all"
    override val hintStrokeNoneMode: String = "Never"
    override val inputModeTitle: String = "Input Mode"
    override val inputModeMessage: String =
        "Choose whether to validate each stroke or the entire letter"
    override val inputModeStroke: String = "Stroke"
    override val inputModeCharacter: String = "Letter"
    override val kanaRomajiTitle: String = "Show romaji in kana practice"
    override val kanaRomajiMessage: String =
        "When reviewing kana show romaji expressions instead of kana"
    override val noTranslationLayoutTitle: String = "No translation layout"
    override val noTranslationLayoutMessage: String =
        "Hides letter translations during writing practice"
    override val leftHandedModeTitle: String = "Left-handed mode"
    override val leftHandedModeMessage: String =
        "Adjusts position of input in landscape mode of writing practice screen"

    override val headerWordsMessage: (count: Int) -> String = {
        "Examples ($it)"
    }
    override val studyFinishedButton: String = "Review"
    override val noKanjiTranslationsLabel: String = "[No translations]"

    override val altStrokeEvaluatorTitle: String = "Strict Stroke Evaluator"
    override val altStrokeEvaluatorMessage: String = "Alternative algorithm for stroke evaluation"
    override val kanaAutoPlayTitle: String = "Play kana audio"
    override val kanaAutoPlayWritingMessage: String = "Speaks each kana when its card appears"
    override val kanaAutoPlayReadingMessage: String = "Speaks each kana when its answer is shown"

    override val variantsTitle: String = "Variants: "
    override val variantsHint: String = "Click to reveal"
    override val unicodeTitle: (String) -> String = { "Unicode: $it" }
    override val strokeCountTitle: (count: Int) -> String = { "Stroke count: $it" }
}

object EnglishVocabPracticeStrings : VocabPracticeStrings {
    override val configurationTitle: (practiceType: String) -> String = {
        "Vocab Practice・$it"
    }
    override val readingMeaningConfigurationTitle: String = "Always Show Meanings"
    override val readingMeaningConfigurationMessage: String =
        "Choose meaning visibility when answer is not selected"
    override val readingTypingConfigurationTitle: String = "Answer by typing"
    override val readingTypingConfigurationMessage: String =
        "Type each reading instead of choosing from options. Remembered for each deck"
    override val readingTypingMixedMessage: String =
        "Decks in this practice differ. Tap to turn typing on or off for all of them"
    override val readingTypingFieldHint: String = "Reading"
    override val readingTypingCheckButton: String = "Check"
    override val readingTypingNextPartButton: String = "Next part"
    override val readingDontKnowButton: String = "Don't know"
    override val readingAskedOnLabel: String = "On reading"
    override val readingAskedKunLabel: String = "Kun reading"
    override val readingTypedRecallLabel: String = "Typed: you know this one well"
    override val readingNarrowedSuggestion: String = "Answered after the options narrowed"
    override val readingTypingYourAnswerLabel: String = "You: "
    override val readingTypingCorrectAnswerLabel: String = "Correct: "
    override val readingWrongPartsTitle: String = "Parts you got wrong"
    override val readingWrongPartMessage: (String, String, String) -> String =
        { part, correct, answer -> "$part: $correct (you answered $answer)" }
    override val readingWrongPartDontKnowMessage: (String, String) -> String =
        { part, correct -> "$part: $correct (you didn't know)" }
    override val detailsButton: String = "Details"
    override val sentenceFuriganaToggle: String = "Furigana"
}

fun formattedSrsDuration(
    duration: Duration,
    dayLabel: String = "d",
    hourLabel: String = "h",
    minuteLabel: String = "m",
    secondLabel: String = "s",
    separator: String = " "
): String = when {
    duration.inWholeDays > 0 -> buildString {
        append("${duration.inWholeDays}$dayLabel")
        appendIfNot0(duration.inWholeHours % 24) { "$separator${it}$hourLabel" }
    }

    duration.inWholeHours > 0 -> buildString {
        append("${duration.inWholeHours}$hourLabel")
        appendIfNot0(duration.inWholeMinutes % 60) { "$separator${it}$minuteLabel" }
    }

    duration.inWholeMinutes > 0 -> buildString {
        append("${duration.inWholeMinutes}$minuteLabel")
        appendIfNot0(duration.inWholeSeconds % 60) { "$separator${it}$secondLabel" }
    }

    else -> "${duration.inWholeSeconds}$secondLabel"
}

private fun StringBuilder.appendIfNot0(number: Long, text: (Long) -> String) {
    if (number != 0L) append(text(number))
}

object EnglishInfoScreenStrings : InfoScreenStrings {
    override val strokesMessage: (count: Int) -> AnnotatedString = {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(it.toString()) }
            if (it == 1) append(" stroke")
            else append(" strokes")
        }
    }
    override val clipboardCopyMessage: String = "Copied"
    override val radicalsSectionTitle: (count: Int) -> String = { "Radicals ($it)" }
    override val noRadicalsMessage: String = "No radicals"
    override val wordsSectionTitle: (count: Int) -> String = { "Expressions ($it)" }
    override val romajiMessage: (romaji: List<String>) -> String = {
        "Romaji readings: ${it.joinToString()}"
    }
    override val gradeMessage: (grade: Int) -> String = {
        when {
            it <= 6 -> "Jōyō kanji, taught in $it grade"
            it == 8 -> "Jōyō kanji, taught in junior high"
            it >= 9 -> "Jinmeiyō kanji, used in names"
            else -> throw IllegalStateException("Unknown grade $it")
        }
    }
    override val jlptMessage: (level: Int) -> String = { "JLPT level $it" }
    override val frequencyMessage: (frequency: Int) -> String = {
        "$it of 2500 most used kanji in newspapers"
    }

}

object EnglishFlagStrings : FlagStrings {
    override val flag: String = "Ask Claude"
    override val flagged: String = "Flagged"
    override val dialogTitle: String = "Ask Claude"
    override val dialogHint: String = "Your question (optional)"
    override val dialogSave: String = "Save"
    override val dialogCancel: String = "Cancel"
    override val dialogRemove: String = "Remove flag"
    override val historyTitle: String = "Questions for Claude"
    override val historyOpen: (String) -> String = { "Asked $it, waiting for a reply" }
    override val historyResolved: (String, String) -> String = { created, resolved ->
        "Asked $created, answered $resolved"
    }
    override val replyLabel: String = "Claude"
}

object EnglishNotesStrings : NotesStrings {
    override val newFromClaude: (Int) -> String = { "New from Claude: $it" }
    override val newFromClaudeTitle: String = "New from Claude"
    override val newFromClaudeEmpty: String = "Nothing new"
    override val sectionTitle: String = "Notes"
    override val myNoteLabel: String = "My note"
    override val myNoteHint: String = "Add a note of your own"
    override val hintButton: String = "Hint: my note"
    override val hintUsed: String = "Answered with your note as a hint"
    override val claudeLabel: String = "Claude"
    override val editButton: String = "Edit my note"
    override val doneButton: String = "Done"
    override val addButton: String = "Add a note"
    override val dialogTitle: String = "My note"
    override val dialogSave: String = "Save"
    override val dialogCancel: String = "Cancel"
    override val showMore: String = "Show more"
    override val showLess: String = "Show less"
    override val expandByDefaultTitle: String = "Expand notes by default"
    override val expandByDefaultMessage: String = "Shows every note in full, with a link to collapse it"
    override val folderTitle: String = "Notes folder"
    override val folderNotSet: String = "Not set. Choose a folder to import Claude's notes and export yours"
    override val lastImport: (String?) -> String = {
        if (it == null) "Not imported yet" else "Last import: $it"
    }
    override val folderDialogMessage: String =
        "Claude's notes are imported from claude-notes.json in this folder when the app is opened. Your notes are written to my-notes.json."
    override val folderChoose: String = "Choose folder"
    override val folderChange: String = "Change"
    override val folderClear: String = "Clear"
    override val folderClose: String = "Close"
}

object EnglishReminderNotificationStrings : ReminderNotificationStrings {
    override val channelName: String = "Reminder Notifications"
    override val title: String = "It's review time!"
    override val noDetailsMessage: String = "Continue to learn Japanese now"
    override val newOnlyMessage: (Int) -> String = {
        "$it new cards to study today"
    }
    override val dueOnlyMessage: (Int) -> String = {
        "$it due cards to review today"
    }
    override val message: (Int, Int) -> String = { new, due ->
        "$new new cards and $due due cards to review today"
    }
}


object EnglishAccountScreenStrings : AccountScreenStrings {
    override val title = "Account"
    override val loggedOutMessage = "Logged out"
    override val signInButton = "Sign in"
    override val signOutButton = "Sign out"
    override val emailTitle = "E-mail"
    override val subscriptionTitle = "Subscription"
    override val subscriptionStatusActive = "Active"
    override val subscriptionStatusExpired = "Expired"
    override val subscriptionStatusInactive = "Inactive"
    override val subscriptionValidUntilTemplate = "Valid until %s"
    override val issueNoConnectionTitle = "No Connection"
    override val issueNoConnectionMessage = "Showing cached data"
    override val issueSessionExpiredTitle = "Session Expired"
    override val issueSessionExpiredMessage = "Click to sign in again"
    override val issueSubscriptionOutdatedTitle = "Subscription status outdated"
    override val issueSubscriptionOutdatedMessage = "Click to refresh"
    override val issueOtherTitle = "Error"
    override val issueOtherMessageFallback = "Unknown error"
}

object EnglishSyncScreenStrings : SyncScreenStrings {
    override val title = "Sync (Preview)"
    override val guideTitle: String = "Sync Your Progress Across Devices"
    override val guideMessage =
        "Automatically upload your data to the cloud, keep it as a backup and stay in sync across all your devices"
    override val guideStepAccountTitle = "Create account and sign in"
    override val guideStepAccountMessage: String = "Go to account"
    override val guideStepSubscriptionTitle =
        "Might require a paid subscription in future"
    override val guideStepSubscriptionMessage: String =
        "Free during preview until further notice, follow announcements on our Discord server for updates"
    override val accountErrorMessage: String = "There's an error with your account"
    override val syncButton = "Sync now"
    override val statusTitle = "Status"
    override val statusMessageLoading = "Checking server for updates..."
    override val statusMessageDataDiffer = "Local and remote data differs"
    override val statusMessageLocalNewer = "Can upload updated data"
    override val statusMessageUpToDate = "Up to date with the server"
    override val statusMessageError = "Error"
    override val statusMessageUploading = "Uploading"
    override val statusMessageDownloading = "Downloading"
    override val statusMessageCanceled = "Canceled, click on sync button to restart"
    override val localDataTitle = "Local Data"
    override val localDataIdTemplate = "ID: %s"
    override val localDataTimestampTemplate = "Timestamp: %s"

    override val errorNoConnectionTitle = "No Connection"
    override val errorNoConnectionMessage = "Couldn't access the server"
    override val errorSessionExpiredTitle = "Session Expired"
    override val errorSessionExpiredMessage = "Click to sign in again"
    override val errorNoSubscriptionTitle = "Subscription status outdated"
    override val errorNoSubscriptionMessage = "Update your subscription status on account screen"
    override val errorOtherTitle = "Error"
    override val errorOtherMessageFallback = "Unknown error"
}

object EnglishSyncDialogStrings : SyncDialogStrings {
    override val title = "Sync"
    override val buttonCancel = "Cancel"
    override val buttonUpload = "Upload"
    override val buttonDownload = "Download"
    override val buttonAccount = "Account"
    override val uploadingMessage = "Uploading..."
    override val downloadingMessage = "Downloading..."
    override val conflictRemoteNewerTitle = "New Data Found"
    override val conflictRemoteNewerMessage = "Data on the server is newer than your local copy"
    override val conflictIncompatibleTitle = "Data Conflict"
    override val conflictIncompatibleMessage =
        "Both remote and local data were changed since the last sync, result can't be merged"
    override val errorNoNetworkTitle = "No Network"
    override val errorNoNetworkMessage = "Couldn't establish network connection"
    override val errorNoSubscriptionTitle = "Subscription Expired"
    override val errorNoSubscriptionMessage =
        "Your subscription has expired, sync will be disabled, refresh your subscription status on the Account screen"
    override val errorNotAuthenticatedTitle = "Session Expired"
    override val errorNotAuthenticatedMessage = "Sign in to your account again to continue"
    override val errorUnexpectedErrorTitle = "Unexpected Error"
    override val errorUnexpectedErrorMessage = "Unknown issue"
    override val errorUnsupportedDataTitle = "Data on the server is unsupported"
    override val errorUnsupportedDataMessage =
        "The data on the server was created using the newer version of the application and is not compatible with the currently installed version. Update the app to retrieve your data or upload your local data to the server"
}

object EnglishSyncSnackbarStrings : SyncSnackbarStrings {
    override val errorNoConnection = "No Connection"
    override val errorNoSubscription = "Subscription expired"
    override val errorNotAuthenticated = "Sign in data expired"
    override val errorDataNotSupported = "Remote data unsupported"
    override val errorMessageTemplate = "Sync Error: %s"
    override val errorMessageNoReason = "Sync Error"
    override val actionButton = "Details"
}
object EnglishSpeechStrings : SpeechStrings {
    override val playButton: String = "Play audio"
    override val autoPlayTitle: String = "Play word audio after answering"
    override val autoPlayMessage: String = "Speaks the reading of the word when a card is answered"
    override val noVoiceMessage: String =
        "No Japanese voice is installed. Add one in Android settings under " +
                "Text-to-speech output, then come back to play word audio"
    override val engineTitle: String = "Speech engine"
    override val engineAutomatic: String = "Automatic"
    override fun engineAutomaticUsing(engine: String): String = "Automatic ($engine)"
    override val engineCannotSpeak: String = "This engine can't speak Japanese. Install a " +
            "Japanese voice for it, or choose another engine"
    override val voiceTitle: String = "Voice"
    override val voiceDefault: String = "Engine default"
}

object EnglishWordReadingStrings : WordReadingStrings {
    override val chooserTitle: String = "Reading"
    override val chooserMessage: String =
        "This word has more than one reading. Choose the one the card tests"
    override val changeConfirmTitle: String = "Change the reading?"
    override val changeConfirmMessage: (String, String) -> String = { word, newReading ->
        "You have already practised $word. Its review history and schedule stay as they are, " +
                "but from now on the card tests $newReading"
    }
    override val changeConfirmAccept: String = "Change reading"
    override val changeConfirmCancel: String = "Keep the current reading"
}

object EnglishClaudeSetsStrings : ClaudeSetsStrings {
    override val sectionTitle: String = "From Claude"
    override val setSummary: (Int, Int, Int) -> String = { matched, total, due ->
        "$matched of $total items matched your cards, $due due"
    }
    override val setNothingMatched: (Int) -> String = { total ->
        if (total == 1) "The item doesn't match any of your cards"
        else "None of the $total items match your cards"
    }
    override val chooseTypeTitle: String = "Practise as"
    override val chooseTypeOption: (String, Int) -> String = { type, count -> "$type ($count)" }
    override val chooseTypeCancel: String = "Cancel"
    override val suggestionSummary: (Int) -> String = { "Suggested words: $it" }
    override val suggestionDismiss: String = "Dismiss"
    override val suggestionMissing: String = "This suggestion is no longer in the file"
    override val suggestionAddSelected: (Int) -> String = { "Add $it to a deck" }
    override val suggestionAlreadyInDeck: String = "Already in a deck"
    override val suggestionCantAdd: String = "No reading given, so it can't be added"
    override val addDialogTitle: (Int) -> String = { if (it == 1) "Add 1 word to a deck" else "Add $it words to a deck" }
    override val addDialogNewDeck: String = "New deck"
    override val addDialogNewDeckHint: String = "Deck title"
    override val addDialogAdd: String = "Add"
    override val addDialogCancel: String = "Cancel"
    override val addDialogDone: (Int) -> String = { if (it == 1) "Added 1 word" else "Added $it words" }
}

object EnglishDeckListStrings : DeckListStrings {
    override val importMenuItem: String = "Import a list"
    override val shareMenuItem: String = "Share the list"
    override val saveMenuItem: String = "Save the list to a file"
    override val menuContentDescription: String = "More"
    override val importTitle: String = "Import a list"
    override val importWordsHint: String =
        "One word per line: the written form, then optionally a tab or comma and the kana reading."
    override val importLettersHint: String = "One character per line."
    override val importPlaceholder: String = "Paste the list here"
    override val openFile: String = "Open a text or CSV file"
    override val check: String = "Check the list"
    override val nothingFound: String = "There is nothing in the list"
    override val matchedTitle: (Int) -> String = { "Found ($it)" }
    override val ambiguousTitle: (Int) -> String = { "Choose the reading ($it)" }
    override val ambiguousHint: String = "Nothing is added for these until you choose"
    override val unmatchedTitle: (Int) -> String = { "Not found ($it)" }
    override val newLettersTitle: (Int) -> String = { "To add ($it)" }
    override val alreadyInDeck: String = "Already in this deck"
    override val addButton: (Int) -> String = { "Add $it to the deck" }
    override val added: (Int) -> String = { if (it == 1) "Added 1 item" else "Added $it items" }
    override val backToInput: String = "Edit the list"
    override val exportFileName: (String) -> String = { "$it.txt" }
    override val exportEmpty: String = "The deck is empty"
}

object EnglishTextAnalysisStrings : TextAnalysisStrings {
    override val configurationTitle: String = "Analysis"
    override val onDeviceTitle: String = "On this device"
    override val onDeviceDescription: String = "Kuromoji with the IPADIC dictionary. Works offline; no account needed."
    override val onDeviceUnavailable: String = "Not available on this platform"
    override val close: String = "Close"
    override val title: String = "Text analysis"
    override val historyTitle: String = "Recent"
    override val historyEmpty: String = "Nothing analysed yet"
    override val showHistory: String = "Recent analyses"
    override val showAnalysis: String = "Back to analysis"
    override val settings: String = "How text is analysed"
    override val inputPlaceholder: String = "Japanese text to analyse"
    override val analyse: String = "Analyse"
    override val characterCount: (count: Int, limit: Int) -> String = { count, limit -> "$count/$limit" }
    override val emptyMessage: String = "Type or paste Japanese text, or select text in another app and choose Kanji Dojo."
    override val error: (message: String) -> String = { "Couldn't analyse the text: $it" }
    override val hideKnownFurigana: String = "Hide furigana for words I know"
    override val wordsTitle: (count: Int) -> String = { if (it == 1) "1 word" else "$it words" }
    override val noWords: String = "No dictionary words in this text"
    override val statusKnown: String = "Known"
    override val statusInDeck: String = "In a deck"
    override val statusNew: String = "New"
    override val tickedCount: (count: Int) -> String = { "$it ticked" }
    override val addWords: String = "Add new words to a deck…"
    override val addKanji: String = "Add kanji to a letter deck…"
    override val lookupNoJapanese: String = "No Japanese in the selected text"
    override val paste: String = "Paste"
    override val pasteEmpty: String = "There is no text on the clipboard"
}

object EnglishInfoExtrasStrings : InfoExtrasStrings {
    override val vocabGroupOn: (String) -> String = { "On: $it" }
    override val vocabGroupKun: (String) -> String = { "Kun: $it" }
    override val vocabGroupOther: String = "Other"
    override val historyTitle: String = "My history"
    override val historyEmpty: String = "You haven't practised this yet"
    override val practiceTypeName: (SrsPracticeType) -> String = {
        when (it) {
            SrsPracticeType.LetterWriting -> "Writing"
            SrsPracticeType.LetterReading -> "Reading"
            SrsPracticeType.VocabFlashcard -> "Flashcard"
            SrsPracticeType.VocabReadingPicker -> "Reading picker"
            SrsPracticeType.VocabWriting -> "Writing"
            SrsPracticeType.VocabMeaningQuiz -> "Meaning quiz"
            SrsPracticeType.VocabReverseQuiz -> "Reverse quiz"
            SrsPracticeType.SentenceReading -> EnglishSentenceStrings.practiceTypeName
        }
    }
    override val status: (FsrsCardStatus) -> String = {
        when (it) {
            FsrsCardStatus.New -> "New"
            FsrsCardStatus.Learning -> "Learning"
            FsrsCardStatus.Review -> "Review"
            FsrsCardStatus.Relearning -> "Relearning"
        }
    }
    override val due: (String) -> String = { "Due $it" }
    override val lapses: (Int) -> String = { "$it lapses" }
    override val reviews: (Long) -> String = { "$it reviews" }
    override val passRate: (Int?) -> String = { if (it == null) "No pass rate yet" else "Pass rate $it%" }
    override val lastReviews: String = "Last reviews"
    override val reviewLine: (String, String, String) -> String = { date, grade, seconds ->
        "$date  $grade  $seconds s"
    }
    override val gradeName: (Int) -> String = {
        when (it) {
            1 -> "Again"
            2 -> "Hard"
            3 -> "Good"
            4 -> "Easy"
            else -> it.toString()
        }
    }
    override val decksTitle: String = "In my decks"
    override val lookalikesTitle: String = "Lookalikes"
}

object EnglishTypefaceStrings : TypefaceStrings {
    override val varyTitle: String = "Vary the typeface on cards"
    override val varyMessage: String =
        "Shows the word or kanji being asked about in a different typeface each time: the system one, Mincho or a textbook style"
    override val modeOff: String = "Off"
    override val modeEveryCard: String = "Every card"
    override val modeMoreAsILearn: String = "More as I learn them"
    override val modeMoreAsILearnMessage: String =
        "Shows cards you know well in other typefaces more often, and new cards in the usual one."
}


object EnglishWidgetStrings : WidgetStrings {
    override val reviewDueShortcut: String = "Review due"
    override val nothingDue: String = "Nothing due"
    override val streakDays: (Int) -> String = { if (it == 1) "1 day streak" else "$it day streak" }
    override val pinShortcut: String = "Add to home screen"
    override val pinUnsupported: String = "This launcher can't add shortcuts"
    override val pinnedShortcutLabel: (String) -> String = { it }
}

object EnglishPitchAccentStrings : PitchAccentStrings {
    override val settingTitle: String = "Show pitch accent"
    override val settingMessage: String =
        "Draws a line over the high morae of a word's reading, with a mark where the pitch drops"
    override val accentNumber: (Int) -> String = { "[$it]" }
}
