package ua.syt0r.kanji.core.widget

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import ua.syt0r.kanji.core.sentences.SentencePlan
import ua.syt0r.kanji.core.sentences.SentenceSrsManager
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.LetterSrsManager
import ua.syt0r.kanji.core.srs.PracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.VocabSrsManager
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.studyDayStartInstant
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.user_data.preferences.getDailyReviewTarget
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.StudyTarget
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationCard
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import kotlin.time.Duration.Companion.days

data class TypeDue(val target: StudyTarget, val dueCount: Int)

/** What the home-screen widget shows. */
data class DueSummary(
    val types: List<TypeDue>,
    /** Graded sentences due and new today; null when there is neither. */
    val sentences: SentencePlan?,
    val reviewsToday: Int,
    val dailyTarget: Int,
    val currentStreak: Int
)

data class ShortcutDeck(val isLetterDeck: Boolean, val deckId: Long, val title: String)

/** Reads the due cards, today's reviews and the streak for the widget and app shortcuts. */
class DueSummaryProvider(
    private val letterSrsManager: LetterSrsManager,
    private val vocabSrsManager: VocabSrsManager,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val timeUtils: TimeUtils,
    private val sentenceSrsManager: SentenceSrsManager
) {

    suspend fun load(): DueSummary {
        letterSrsManager.refreshIfDayChanged()
        vocabSrsManager.refreshIfDayChanged()

        val dayStart = appPreferences.getDayStart()
        val today = timeUtils.now().toStudyDate(dayStart)

        val shown = shownTargets()
        val types = shown.map { TypeDue(it, dueCards(it).size) }

        val reviewsToday = reviewHistoryRepository.getReviews(
            start = today.studyDayStartInstant(dayStart),
            end = today.plus(1, DateTimeUnit.DAY).studyDayStartInstant(dayStart)
        ).size

        val streaks = reviewHistoryRepository.getStreaks(dayStart)

        return DueSummary(
            types = types,
            sentences = sentencePlan().takeIf { it.dueCount + it.newCount > 0 },
            reviewsToday = reviewsToday,
            dailyTarget = appPreferences.getDailyReviewTarget(),
            currentStreak = DueSummaryLogic.currentStreakLength(streaks, today)
        )
    }

    /** Today's graded sentences; empty if they can't be worked out. */
    suspend fun sentencePlan(): SentencePlan =
        runCatching { sentenceSrsManager.getPlan() }.getOrDefault(SentencePlan(emptyList(), emptyList()))

    /**
     * The practice types in use: those enabled on the dashboard, in its order. Until any is
     * enabled, every type with a deck.
     */
    suspend fun shownTargets(): List<StudyTarget> {
        val hasLetterDecks = letterSrsManager.getDecks().decks.isNotEmpty()
        val hasVocabDecks = vocabSrsManager.getDecks().decks.isNotEmpty()
        val vocabDecks = vocabSrsManager.getDecks().decks
        fun StudyTarget.hasDecks() = when (practiceType) {
            is LetterPracticeType -> hasLetterDecks
            // The extra modes only count where a deck uses them
            is VocabPracticeType -> hasVocabDecks && vocabDecks.any {
                it.progressMap.getValue(practiceType).itemsData.isNotEmpty()
            }
        }

        val saved = appPreferences.generalDashboardStudyTargets.get()
        val enabled = saved.mapNotNull { (name, enabled) ->
            StudyTarget.entries.find { it.name == name }?.takeIf { enabled }
        }
        return (enabled.ifEmpty { StudyTarget.entries }).filter { it.hasDecks() }
    }

    /** The cards a due-only review of [target] starts with, across all decks. */
    suspend fun dueCards(target: StudyTarget): List<PracticeConfigurationCard> {
        return when (val practiceType = target.practiceType) {
            is LetterPracticeType -> {
                val data = letterSrsManager.getDecks()
                val leftover = data.dailyProgress.leftoversByPracticeTypeMap
                    .getValue(practiceType).due
                DueSummaryLogic.combineDueCards(
                    decks = data.decks.map { it.id to it.progressMap.getValue(practiceType) },
                    dueLeftover = leftover
                ).map { (letter, deckId) -> LetterPracticeScreenConfiguration.Card(letter, deckId) }
            }

            is VocabPracticeType -> {
                val data = vocabSrsManager.getDecks()
                val leftover = data.dailyProgress.leftoversByPracticeTypeMap
                    .getValue(practiceType).due
                DueSummaryLogic.combineDueCards(
                    decks = data.decks.map { it.id to it.progressMap.getValue(practiceType) },
                    dueLeftover = leftover
                ).map { (cardId, deckId) -> VocabPracticeScreenConfiguration.Card(cardId, deckId) }
            }
        }
    }

    /** The deck's new and due cards for a practice type, as the decks dashboards start them. */
    suspend fun deckCards(
        isLetterDeck: Boolean,
        deckId: Long,
        practiceType: PracticeType
    ): List<PracticeConfigurationCard> {
        return when {
            isLetterDeck && practiceType is LetterPracticeType -> {
                val deck = letterSrsManager.getDecks().decks.find { it.id == deckId }
                    ?: return emptyList()
                val progress = deck.progressMap.getValue(practiceType)
                (progress.dailyDue + progress.dailyNew).distinct()
                    .map { LetterPracticeScreenConfiguration.Card(it, deckId) }
            }

            !isLetterDeck && practiceType is VocabPracticeType -> {
                val deck = vocabSrsManager.getDecks().decks.find { it.id == deckId }
                    ?: return emptyList()
                val progress = deck.progressMap.getValue(practiceType)
                (progress.dailyDue + progress.dailyNew).distinct()
                    .map { VocabPracticeScreenConfiguration.Card(it, deckId) }
            }

            else -> emptyList()
        }
    }

    /** Decks with the most reviews in the last 90 days that still exist, most-used first. */
    suspend fun mostUsedDecks(limit: Int): List<ShortcutDeck> {
        val now = timeUtils.now()
        val reviews = reviewHistoryRepository.getReviews(start = now - 90.days, end = now)
        val letterDecks = letterSrsManager.getDecks().decks.associateBy { it.id }
        val vocabDecks = vocabSrsManager.getDecks().decks.associateBy { it.id }
        return DueSummaryLogic.mostUsedDecks(reviews, limit = Int.MAX_VALUE)
            .mapNotNull {
                val title = if (it.isLetterDeck) letterDecks[it.deckId]?.title
                else vocabDecks[it.deckId]?.title
                title?.let { t -> ShortcutDeck(it.isLetterDeck, it.deckId, t) }
            }
            .take(limit)
    }

}
