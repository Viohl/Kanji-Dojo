package ua.syt0r.kanji.core.user_data.preferences

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.core.folder_sync.PendingSessionExports
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty


interface PreferencesContract {

    interface AppPreferences {

        val refreshToken: SuspendedProperty<String?>
        val idToken: SuspendedProperty<String?>
        val userInfo: SuspendedProperty<PreferencesUserInfo?>
        val subscriptionAlert: SuspendedProperty<String?>

        val localDataId: SuspendedProperty<String>
        val localDataTimestamp: SuspendedProperty<Instant?>
        val lastSyncedDataInfo: SuspendedProperty<PreferencesSyncDataInfo?>

        val analyticsEnabled: SuspendedProperty<Boolean>

        val practiceType: SuspendedProperty<PreferencesLetterPracticeType>
        val filterNew: SuspendedProperty<Boolean>
        val filterDue: SuspendedProperty<Boolean>
        val filterDone: SuspendedProperty<Boolean>
        val sortOption: SuspendedProperty<PreferencesLetterSortOption>

        val isSortDescending: SuspendedProperty<Boolean>

        val practicePreviewLayout: SuspendedProperty<PreferencesDeckDetailsLetterLayout>

        val kanaGroupsEnabled: SuspendedProperty<Boolean>

        val theme: SuspendedProperty<PreferencesTheme>

        val dailyLimitEnabled: SuspendedProperty<Boolean>
        val dailyLimitConfigurationJson: SuspendedProperty<String>

        /** Settings of each vocab deck, as JSON; see VocabDeckSettingsManager. */
        val vocabDeckSettingsJson: SuspendedProperty<String>

        val reminderEnabled: SuspendedProperty<Boolean>
        val reminderTime: SuspendedProperty<LocalTime>

        val defaultHomeTab: SuspendedProperty<PreferencesDefaultHomeTab>

        val lastAppVersionWhenChangesDialogShown: SuspendedProperty<String>
        val tutorialSeen: SuspendedProperty<Boolean>
        val generalDashboardStudyTargets: SuspendedProperty<Map<String, Boolean>>

        val notesFolderUri: SuspendedProperty<String?>
        val notesLastImportFingerprint: SuspendedProperty<String?>
        val notesLastImportTime: SuspendedProperty<Instant?>
        val pendingSessionExports: SuspendedProperty<PendingSessionExports?>
        val dailyBackupLastStudyDate: SuspendedProperty<String?>

        /** Ids of the suggestions in claude-sets.json that I have dismissed. */
        val dismissedClaudeSuggestionIds: SuspendedProperty<Set<String>>

        /** Searches that led to a result, the latest first. Kept on this device only. */
        val searchHistory: SuspendedProperty<List<String>>

        val speechEngine: SuspendedProperty<String?>
        val speechVoice: SuspendedProperty<String?>

        val letterDashboardPracticeType: SuspendedProperty<PreferencesLetterPracticeType>
        val letterDashboardSortByTime: SuspendedProperty<Boolean>

        val vocabDashboardPracticeType: SuspendedProperty<PreferencesVocabPracticeType>
        val vocabDashboardSortByTime: SuspendedProperty<Boolean>

        val dailyResetTime: SuspendedProperty<LocalTime>

        /** How many study days back "Recently learnt" goes: 3, 7 or 14 */
        val recentlyLearntDays: SuspendedProperty<Int>

        /** New graded sentences introduced per study day, 0 to 30 */
        val sentenceNewPerDay: SuspendedProperty<Int>

        /** Informational only: reviews per study day to aim for, shown on the dashboard and widget */
        val dailyReviewTarget: SuspendedProperty<Int>
    }

    interface PracticePreferences {

        val shuffle: SuspendedProperty<Boolean>
        val newCardsOrder: SuspendedProperty<PreferencesNewCardsOrder>

        val noTranslationLayout: SuspendedProperty<Boolean>
        val leftHandMode: SuspendedProperty<Boolean>
        val altStrokeEvaluator: SuspendedProperty<Boolean>

        val highlightRadicals: SuspendedProperty<Boolean>
        val kanaAutoPlay: SuspendedProperty<Boolean>

        val writingInputMethod: SuspendedProperty<PreferencesLetterPracticeWritingInputMode>
        val writingRomajiInsteadOfKanaWords: SuspendedProperty<Boolean>

        val readingRomajiFuriganaForKanaWords: SuspendedProperty<Boolean>

        /** Replaced by [vocabFlashcardFront], and read only until that is first chosen. */
        val vocabFlashcardMeaningInFront: SuspendedProperty<Boolean>
        val vocabReadingPickerShowMeaning: SuspendedProperty<Boolean>
        val vocabReadingPickerTypedDeckIds: SuspendedProperty<Set<Long>>
        /** Replaced by [vocabWritingQuestion], and read only until that is first chosen. */
        val vocabWritingShowKanaReading: SuspendedProperty<Boolean>

        // What each side of a word card shows, as the names of its parts; empty until first chosen
        val vocabFlashcardFront: SuspendedProperty<Set<String>>
        val vocabFlashcardBack: SuspendedProperty<Set<String>>
        val vocabMeaningQuizQuestion: SuspendedProperty<Set<String>>
        val vocabReverseQuizQuestion: SuspendedProperty<Set<String>>
        val vocabWritingQuestion: SuspendedProperty<Set<String>>

        val vocabSentenceFurigana: SuspendedProperty<Boolean>
        val vocabAutoPlayAudio: SuspendedProperty<Boolean>

        /** Which typeface the prompt of a card is drawn in: always the usual one, any, or by familiarity. */
        val cardTypefaceMode: SuspendedProperty<PreferencesCardTypefaceMode>
        val showPitchAccent: SuspendedProperty<Boolean>

        /** Shows notes in full instead of collapsing long ones to two lines. */
        val expandNotesByDefault: SuspendedProperty<Boolean>

        /** Practice cards show on readings in katakana. Display only: stored readings stay in hiragana. */
        val onReadingsInKatakana: SuspendedProperty<Boolean>

        /** Reading cards say whether the part being asked takes its on or its kun reading. */
        val showAskedReadingKind: SuspendedProperty<Boolean>

        /**
         * Reading cards in decks without typing are sometimes asked by typing, more often the better
         * the word is known.
         */
        val typedRecallKnown: SuspendedProperty<Boolean>

        /** "Narrow the options after a pause" in the multiple-choice reading picker. */
        val narrowOptionsDelay: SuspendedProperty<PreferencesNarrowOptionsDelay>

        /** How many due items a mixed review takes, most overdue first. */
        val mixedReviewSize: SuspendedProperty<PreferencesMixedReviewSize>

        /** The [ua.syt0r.kanji.core.mixed_review.MixedReviewMode] names a mixed review covers. */
        val mixedReviewTypes: SuspendedProperty<Set<String>>

    }

}

/**
 * "Vary the typeface on cards". Stored under `card_typeface_mode`; the boolean it replaced,
 * `vary_card_typeface`, becomes [EveryCard] when on and [Off] when off.
 */
enum class PreferencesCardTypefaceMode { Off, EveryCard, MoreAsILearn }

/** How long the reading picker waits before half the wrong options fade; [Off] never. */
enum class PreferencesNarrowOptionsDelay(val seconds: Int?) {
    Off(null), Seconds6(6), Seconds10(10), Seconds15(15), Seconds20(20)
}

/** "Mixed review size": how many items a mixed review takes. */
enum class PreferencesMixedReviewSize(val size: Int) {
    Ten(10), Twenty(20), Thirty(30), Fifty(50)
}

enum class PreferencesNewCardsOrder { First, Last, Mixed }
enum class PreferencesLetterPracticeType { Writing, Reading }
enum class PreferencesLetterSortOption { AddOrder, Frequency, Name, ReviewTime }
enum class PreferencesDeckDetailsLetterLayout { Character, Groups }
enum class PreferencesTheme { System, Light, Dark, Amoled }
enum class PreferencesLetterPracticeWritingInputMode { Stroke, Character }
enum class PreferencesVocabPracticeType { Flashcard, ReadingPicker, Writing, MeaningQuiz, ReverseQuiz }
enum class PreferencesDefaultHomeTab { GeneralDashboard, Letters, Vocab }

@Serializable
data class PreferencesSyncDataInfo(
    val dataId: String,
    val dataVersion: Long,
    val dataTimestamp: Long?
)


@Serializable
data class PreferencesUserInfo(
    val email: String,
    val subscriptionEnabled: Boolean,
    val subscriptionDue: Long?
)
