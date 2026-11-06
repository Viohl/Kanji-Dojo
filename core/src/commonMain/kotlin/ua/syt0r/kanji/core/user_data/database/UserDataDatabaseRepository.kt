package ua.syt0r.kanji.core.user_data.database

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import ua.syt0r.kanji.core.flags.ItemFlag
import ua.syt0r.kanji.core.flags.ItemFlagResolution
import ua.syt0r.kanji.core.notes.ItemNote
import ua.syt0r.kanji.core.notes.NoteAuthor
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import kotlin.time.Duration

interface ObservableRepository {
    val changesFlow: SharedFlow<Unit>
}

interface LetterPracticeRepository : ObservableRepository {
    suspend fun createDeck(title: String, characters: List<String>)
    suspend fun createDeckAndMerge(title: String, deckIdToMerge: List<Long>)
    suspend fun updateDeckPositions(deckIdToPositionMap: Map<Long, Int>)
    suspend fun deleteDeck(id: Long)
    suspend fun updateDeck(
        id: Long,
        title: String,
        charactersToAdd: List<String>,
        charactersToRemove: List<String>,
    )

    suspend fun getDecks(): List<LetterDeck>
    suspend fun getDeck(id: Long): LetterDeck
    suspend fun getDeckCharacters(id: Long): List<String>
    suspend fun getDecksContainingCharacter(character: String): List<LetterDeck>
}

interface VocabPracticeRepository : ObservableRepository {
    suspend fun createDeck(title: String, words: List<VocabCardData>)
    suspend fun mergeDecks(newDeckTitle: String, deckIdToMerge: List<Long>)
    suspend fun updateDeckPositions(deckIdToPositionMap: Map<Long, Int>)
    suspend fun deleteDeck(id: Long)
    suspend fun getDecks(): List<VocabDeck>
    suspend fun getDecksContainingWord(kanji: String?, kana: String): List<Long>

    suspend fun updateDeck(
        id: Long,
        title: String,
        cardsToAdd: List<VocabCardData>,
        cardsToUpdate: List<SavedVocabCard>,
        cardsToRemove: List<Long>
    )

    suspend fun addCard(deckId: Long, data: VocabCardData)
    suspend fun deleteCard(id: Long)
    suspend fun getCardIdList(deckId: Long): List<Long>
    suspend fun getAllCards(): List<SavedVocabCard>
}

interface FsrsCardRepository : ObservableRepository {
    suspend fun get(key: SrsCardKey): FsrsCard?
    suspend fun getAll(): Map<SrsCardKey, FsrsCard>
    suspend fun update(key: SrsCardKey, card: FsrsCard)

    /**
     * Reverses one grade in a single transaction: puts back [previousCard], removing the row if it
     * was still new, and deletes the review and answer log rows saved at [reviewTimestamp].
     */
    suspend fun undoReview(key: SrsCardKey, previousCard: FsrsCard, reviewTimestamp: Instant)
}

interface ReviewHistoryRepository {
    suspend fun addReview(item: ReviewHistoryItem, answers: List<ReviewAnswerItem> = emptyList())
    suspend fun getReviews(start: Instant, end: Instant): List<ReviewHistoryItem>
    suspend fun getAnswers(start: Instant, end: Instant): List<ReviewAnswerRow>

    /** Newest first, for every part of the item. */
    suspend fun getWrongAnswers(key: String, practiceType: Long): List<WrongReviewAnswer>

    /** Readings picked wrongly, across all items, for a part of a word or a kanji, as asked about. */
    suspend fun getWrongAnswersForPart(testedPart: String): List<WrongReviewAnswer>

    /** Newest first. */
    suspend fun getRecentReviews(key: String, practiceType: Long, limit: Int): List<ReviewHistoryItem>

    /** Reviews graded Hard, Good or Easy count as passes. */
    suspend fun getPassStats(key: String, practiceType: Long): ReviewPassStats

    suspend fun getFirstReviewTime(key: String, practiceType: Long): Instant?

    /** The cards first reviewed at or after [since], with the time of that first review. */
    suspend fun getCardsFirstReviewedSince(since: Instant): List<CardFirstReview>
    suspend fun getDeckLastReview(deckId: Long, practiceTypes: List<Long>): Instant?
    suspend fun getTotalReviewsCount(): Long
    suspend fun getTotalReviewCount(key: String, practiceType: Long): Long
    suspend fun getUniqueReviewItemsCount(practiceTypes: List<Long>): Long
    suspend fun getTotalPracticeTime(singleReviewDurationLimit: Long): Duration
    suspend fun getStreaks(timeOffset: LocalTime): List<StreakData>
    suspend fun getReviewHistoryStatsForKeys(
        keys: List<String>
    ): Map<String, ReviewHistoryStatItem>
}

interface TextAnalysisRepository : ObservableRepository {
    /** Adds [data], replacing an earlier analysis of the same text, and keeps the [keepLatest] newest. */
    suspend fun add(data: TextAnalysisData, keepLatest: Int)
    suspend fun getCount(): Long
    suspend fun get(offset: Long, limit: Long): List<TextAnalysisData>
}

interface ItemFlagRepository : ObservableRepository {
    suspend fun getFlags(target: NoteTarget): List<ItemFlag>
    suspend fun getOpenFlags(): List<ItemFlag>
    suspend fun getAllFlags(): List<ItemFlag>
    suspend fun add(flag: ItemFlag)
    suspend fun updateText(id: String, text: String?)
    suspend fun delete(id: String)
    suspend fun resolve(resolutions: List<ItemFlagResolution>)
}

interface ItemNoteRepository : ObservableRepository {
    suspend fun getNotes(target: NoteTarget): List<ItemNote>
    suspend fun upsert(note: ItemNote)
    suspend fun delete(target: NoteTarget, author: NoteAuthor)
    suspend fun getAllByAuthor(author: NoteAuthor): List<ItemNote>
    suspend fun deleteAllByAuthor(author: NoteAuthor)
    suspend fun getClaudeNotesSeen(): Map<NoteTarget, String>
    suspend fun setClaudeNoteSeen(target: NoteTarget, textHash: String)

    /** Applies deletes then upserts in a single transaction. */
    suspend fun applyChanges(upserts: List<ItemNote>, deletes: List<Pair<NoteTarget, NoteAuthor>>)
}


/** Graded sentences hidden for good; the sentences themselves live in the dictionary. */
interface SuspendedSentenceRepository : ObservableRepository {
    /** Tatoeba ids with when each was hidden (epoch milliseconds), latest first. */
    suspend fun getAll(): List<Pair<Long, Long>>
    suspend fun suspend(tatoebaId: Long, at: Instant)
    suspend fun restore(tatoebaId: Long)
}
