package ua.syt0r.kanji.core.srs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.flow.merge
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

interface VocabSrsManager {
    val dataChangeFlow: SharedFlow<Unit>
    suspend fun getDecks(): VocabSrsDecksData
    /** Reload dependants if the study day has changed since the data was last built */
    suspend fun refreshIfDayChanged()
    suspend fun getDeck(deckId: Long): VocabSrsDeck
}

typealias VocabSrsDecksData = SrsDecksData<VocabSrsDeck, VocabPracticeType>
typealias VocabSrsDeckDescriptor = SrsDeckDescriptor<Long, VocabPracticeType>
typealias VocabSrsDeckProgress = SrsDeckProgress<Long>

data class VocabSrsDeck(
    override val id: Long,
    override val title: String,
    override val position: Int,
    override val items: List<Long>,
    override val lastReview: Instant?,
    override val progressMap: Map<VocabPracticeType, VocabSrsDeckProgress>
) : SrsDeckData<VocabPracticeType, Long>

class DefaultVocabSrsManager(
    private val practiceRepository: VocabPracticeRepository,
    private val srsCardRepository: SrsCardRepository,
    dailyLimitManager: DailyLimitManager,
    timeUtils: TimeUtils,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val deckSettingsManager: VocabDeckSettingsManager,
    private val letterPracticeRepository: LetterPracticeRepository,
    coroutineScope: CoroutineScope
) : SrsManager<Long, VocabPracticeType, VocabSrsDeck>(
    deckChangesFlow = practiceRepository.changesFlow,
    srsChangesFlow = srsCardRepository.changesFlow,
    dailyLimitManager = dailyLimitManager,
    timeUtils = timeUtils,
    appPreferences = appPreferences,
    coroutineScope = coroutineScope,
    extraChangesFlow = merge(deckSettingsManager.changesFlow, letterPracticeRepository.changesFlow)
), VocabSrsManager {

    override val practiceTypes: List<VocabPracticeType> = VocabPracticeType.entries

    override suspend fun getDecks(): VocabSrsDecksData {
        return getDecksInternal()
    }

    override suspend fun refreshIfDayChanged() = refreshIfDayChangedInternal()

    override suspend fun getDeck(deckId: Long): VocabSrsDeck {
        return getDecksInternal().decks.first { it.id == deckId }
    }

    override suspend fun getDeckDescriptors(): List<VocabSrsDeckDescriptor> {
        val deckSettings = deckSettingsManager.getAll()
        val decks = practiceRepository.getDecks()
        val unlock = if (decks.any { deckSettings[it.id]?.unlockByKanji == true }) loadUnlockData() else null
        return decks.map {
            val settings = deckSettings[it.id] ?: VocabDeckSettings()
            val items = practiceRepository.getCardIdList(it.id)
            val historyStats = reviewHistoryRepository
                .getReviewHistoryStatsForKeys(keys = items.map { it.toString() })

            val itemsDataMap = VocabPracticeType.entries.associateWith { practiceType ->
                // A mode the deck doesn't use has no cards: nothing new, due or done in it
                if (!settings.isEnabled(practiceType)) {
                    return@associateWith PracticeTypeDeckData<Long>(itemsData = emptyMap())
                }
                val itemsData: Map<Long, SrsCardData> = items.associateWith { wordId ->
                    val key = practiceType.toSrsKey(wordId)
                    val card = srsCardRepository.get(key)
                    val itemReviewStats = historyStats[wordId.toString()]
                    val practiceTypeStat = itemReviewStats?.practiceTypeToDataMap
                        ?.get(practiceType.srsPracticeType.value)
                    SrsCardData(
                        key = key,
                        card = card,
                        status = getSrsStatus(card),
                        lapses = card?.fsrsCard?.lapses ?: 0,
                        repeats = card?.fsrsCard?.repeats ?: 0,
                        firstReview = practiceTypeStat?.firstReview,
                        firstReviewSrsDate = practiceTypeStat?.firstReview?.toSrsDate(),
                        lastReview = card?.lastReview,
                        lastReviewSrsDate = card?.lastReview?.toSrsDate(),
                        expectedReviewDate = card?.expectedReview?.toSrsDate()
                    )
                }
                PracticeTypeDeckData(itemsData = itemsData)
            }

            VocabSrsDeckDescriptor(
                id = it.id,
                title = it.title,
                position = it.position,
                lastReview = historyStats
                    .flatMap { it.value.practiceTypeToDataMap.values }
                    .maxOfOrNull { it.lastReview },
                items = items,
                itemsData = itemsDataMap,
                waitingOnKanji = if (settings.unlockByKanji && unlock != null) {
                    findWordsWaitingOnKanji(
                        words = items.associateWith { id -> unlock.writtenForms[id] },
                        startedWords = unlock.startedWords,
                        knownKanji = unlock.knownKanji,
                        kanjiInLetterDecks = unlock.kanjiInLetterDecks,
                        includeKanjiNotInDecks = settings.unlockIncludeUnlistedKanji
                    )
                } else emptyMap()
            )
        }
    }

    private class UnlockData(
        val writtenForms: Map<Long, String?>,
        val startedWords: Set<Long>,
        val knownKanji: Set<String>,
        val kanjiInLetterDecks: Set<String>
    )

    private suspend fun loadUnlockData(): UnlockData {
        val cards = srsCardRepository.getAll()
        val vocabTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
        return UnlockData(
            writtenForms = practiceRepository.getAllCards().associate { it.cardId to it.data.kanjiReading },
            startedWords = cards.keys
                .filter { it.practiceType in vocabTypes }
                .mapNotNull { it.itemKey.toLongOrNull() }
                .toSet(),
            // A kanji is known once its reading card has graduated from learning
            knownKanji = cards
                .filter { (key, card) ->
                    key.practiceType == SrsPracticeType.LetterReading.value &&
                            card.fsrsCard.status == FsrsCardStatus.Review
                }
                .keys.map { it.itemKey }.toSet(),
            kanjiInLetterDecks = letterPracticeRepository.getDecks()
                .flatMap { letterPracticeRepository.getDeckCharacters(it.id) }
                .toSet()
        )
    }

    override suspend fun getDeckSortConfiguration(): DeckSortConfiguration {
        return DeckSortConfiguration(
            sortByReviewDate = appPreferences.vocabDashboardSortByTime.get()
        )
    }

    override suspend fun getDeckLimit(
        configuration: DailyLimitConfiguration,
        newDoneToday: Int,
        dueDoneToday: Int
    ): DeckLimit.EnabledDeckLimit {
        return when {
            configuration.isVocabLimitCombined -> DeckLimit.Combined(
                limit = configuration.vocabCombinedLimit,
                newDone = newDoneToday,
                dueDone = dueDoneToday
            )

            else -> DeckLimit.Separate(
                limitsMap = configuration.vocabSeparatedLimit
            )
        }
    }

    override suspend fun createDeck(
        deckDescriptor: VocabSrsDeckDescriptor,
        deckLimit: DeckLimit,
        currentSrsDate: LocalDate
    ): VocabSrsDeck {
        return VocabSrsDeck(
            id = deckDescriptor.id,
            title = deckDescriptor.title,
            position = deckDescriptor.position,
            lastReview = deckDescriptor.lastReview,
            items = deckDescriptor.items,
            progressMap = deckDescriptor.itemsData.mapValues { (practiceType, deckData) ->
                deckData.toProgress(deckLimit, practiceType, currentSrsDate, deckDescriptor.waitingOnKanji)
            }
        )
    }

}