package ua.syt0r.kanji.presentation.screen.main.screen.info.use_case

import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.database.FsrsCardRepository
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.info.CardHistory
import ua.syt0r.kanji.presentation.screen.main.screen.info.ItemDeckLink
import ua.syt0r.kanji.presentation.screen.main.screen.info.ItemHistoryData
import ua.syt0r.kanji.presentation.screen.main.screen.info.RecentReview

/** The user's own cards for an item and the decks that hold it, for the info screens. */
class InfoLoadItemHistoryUseCase(
    private val fsrsCardRepository: FsrsCardRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val letterPracticeRepository: LetterPracticeRepository,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val appPreferences: PreferencesContract.AppPreferences
) {

    companion object {
        const val RECENT_REVIEWS = 10
    }

    suspend fun forLetter(letter: String): ItemHistoryData = ItemHistoryData(
        cards = LetterPracticeType.srsPracticeTypeValues.mapNotNull { getCard(letter, it) },
        decks = letterPracticeRepository.getDecksContainingCharacter(letter).map {
            ItemDeckLink(it.id, it.name, isLetterDeck = true)
        }
    )

    suspend fun forWord(wordId: Long, kanji: String?, kana: String): ItemHistoryData = ItemHistoryData(
        cards = VocabPracticeType.srsPracticeTypeValues.mapNotNull { getCard(wordId.toString(), it) },
        decks = vocabPracticeRepository.getDecksContainingWord(kanji, kana).let { ids ->
            val decks = vocabPracticeRepository.getDecks().associateBy { it.id }
            ids.mapNotNull { decks[it] }.map { ItemDeckLink(it.id, it.title, isLetterDeck = false) }
        }
    )

    private suspend fun getCard(key: String, practiceType: Long): CardHistory? {
        val card = fsrsCardRepository.get(SrsCardKey(key, practiceType))
        val reviews = reviewHistoryRepository.getRecentReviews(key, practiceType, RECENT_REVIEWS)
        if (card == null && reviews.isEmpty()) return null

        val dayStart = appPreferences.getDayStart()
        val stats = reviewHistoryRepository.getPassStats(key, practiceType)
        return CardHistory(
            practiceType = SrsPracticeType.values().first { it.value == practiceType },
            status = card?.status,
            dueDate = card?.lastReview?.plus(card.interval)?.toStudyDate(dayStart),
            lapses = card?.lapses ?: 0,
            reviewCount = stats.total,
            passRatePercent = if (stats.total == 0L) null else (stats.passes * 100 / stats.total).toInt(),
            recentReviews = reviews.map {
                RecentReview(
                    date = it.timestamp.toStudyDate(dayStart),
                    grade = it.grade,
                    answerTime = it.duration
                )
            }
        )
    }

}
