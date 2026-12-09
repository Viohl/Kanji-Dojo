package ua.syt0r.kanji.core.mixed_review

import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.LetterSrsManager
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.VocabSrsManager
import ua.syt0r.kanji.core.srs.dailyDueCards
import ua.syt0r.kanji.core.srs.fsrs.fsrsRetrievability
import kotlin.time.Duration.Companion.minutes

/** The practice types a mixed review draws from. Any other type stays out of it. */
enum class MixedReviewMode(val srsPracticeType: SrsPracticeType, val isLetter: Boolean) {
    KanjiWrite(SrsPracticeType.LetterWriting, isLetter = true),
    KanjiRead(SrsPracticeType.LetterReading, isLetter = true),
    WordFlashcard(SrsPracticeType.VocabFlashcard, isLetter = false),
    WordReading(SrsPracticeType.VocabReadingPicker, isLetter = false),
    WordWrite(SrsPracticeType.VocabWriting, isLetter = false);

    val practiceTypeValue: Long get() = srsPracticeType.value

    companion object {
        fun of(practiceType: Long): MixedReviewMode? = entries.find { it.practiceTypeValue == practiceType }
    }
}

/**
 * One due card. [itemKey] is the character for a letter card and the deck entry's id for a word
 * card, as in its [SrsCardKey]. [deckId] is the deck an ordinary review of the card would log.
 */
data class MixedReviewCard(
    val itemKey: String,
    val mode: MixedReviewMode,
    val deckId: Long,
    val card: SrsCard
) {
    val srsCardKey: SrsCardKey get() = SrsCardKey(itemKey, mode.practiceTypeValue)

    /** A kanji and a word are different items even when the word is written with the kanji. */
    val item: MixedReviewItem get() = MixedReviewItem(mode.isLetter, itemKey)
}

data class MixedReviewItem(val isLetter: Boolean, val key: String)

/** What a mixed review can choose from, and how many letter and word cards are left today. */
data class MixedReviewCandidates(
    val cards: List<MixedReviewCard>,
    /** What is left of the daily due limit, or null for no limit. */
    val letterDueLeft: Int?,
    val vocabDueLeft: Int?
)

/** The candidates in [modes] only; cards of other modes are neither chosen nor counted. */
fun MixedReviewCandidates.onlyModes(modes: Set<MixedReviewMode>): MixedReviewCandidates =
    copy(cards = cards.filter { it.mode in modes })

/** Every mode, for callers that don't choose. */
val AllMixedReviewModes: Set<MixedReviewMode> = MixedReviewMode.entries.toSet()

/**
 * How overdue [card] is relative to its interval: (now − (last review + interval)) / interval. Zero
 * when it has just fallen due, 1 when it has waited a whole interval longer.
 */
fun overdueRatio(card: SrsCard, now: Instant): Double {
    val lastReview = card.lastReview ?: return 0.0
    val interval = card.interval.coerceAtLeast(1.minutes)
    return (now - (lastReview + interval)) / interval
}

/** Most overdue first; then the less likely to be recalled; then the lower practice type. */
fun mixedReviewPriority(now: Instant): Comparator<MixedReviewCard> =
    compareByDescending<MixedReviewCard> { overdueRatio(it.card, now) }
        .thenBy { fsrsRetrievability(it.card.fsrsCard, now) }
        .thenBy { it.mode.practiceTypeValue }

/**
 * The cards of a mixed review, most overdue first:
 * - one card per item, the most overdue of its due cards (the others are left for later);
 * - at most [size] items;
 * - no more letter or word cards than are left of the daily limits;
 * - only cards in [modes]: an item whose most overdue card is in another mode comes up in its most
 *   overdue card among [modes], or not at all if it has none.
 */
fun selectMixedReviewCards(
    candidates: MixedReviewCandidates,
    now: Instant,
    size: Int,
    modes: Set<MixedReviewMode> = AllMixedReviewModes
): List<MixedReviewCard> {
    val priority = mixedReviewPriority(now)
    val onePerItem = candidates.onlyModes(modes).cards
        .groupBy { it.item }
        .values
        .map { cards -> cards.minWith(priority) }
        .sortedWith(priority)

    var lettersLeft = candidates.letterDueLeft ?: Int.MAX_VALUE
    var wordsLeft = candidates.vocabDueLeft ?: Int.MAX_VALUE
    val chosen = mutableListOf<MixedReviewCard>()
    for (card in onePerItem) {
        if (chosen.size >= size) break
        if (card.mode.isLetter) {
            if (lettersLeft <= 0) continue
            lettersLeft--
        } else {
            if (wordsLeft <= 0) continue
            wordsLeft--
        }
        chosen += card
    }
    return chosen
}

/** How many items a mixed review could take right now, before its size is applied. */
fun countMixedReviewItems(
    candidates: MixedReviewCandidates,
    modes: Set<MixedReviewMode> = AllMixedReviewModes
): Int {
    val items = candidates.onlyModes(modes).cards.map { it.item }.distinct()
    val letters = items.count { it.isLetter }.coerceAtMost(candidates.letterDueLeft ?: Int.MAX_VALUE)
    val words = items.count { !it.isLetter }.coerceAtMost(candidates.vocabDueLeft ?: Int.MAX_VALUE)
    return letters + words
}

/** How many items are due in each mode, within what is left of the daily limits. */
fun countMixedReviewItemsByMode(candidates: MixedReviewCandidates): Map<MixedReviewMode, Int> =
    MixedReviewMode.entries.associateWith { mode ->
        val left = (if (mode.isLetter) candidates.letterDueLeft else candidates.vocabDueLeft)
            ?: Int.MAX_VALUE
        candidates.cards.count { it.mode == mode }.coerceAtMost(left)
    }

/**
 * Collects the due cards of the mixed review's practice types from every deck, by the same rule
 * as the daily reviews on the home screen. New cards are never included.
 */
class MixedReviewCandidateLoader(
    private val letterSrsManager: LetterSrsManager,
    private val vocabSrsManager: VocabSrsManager,
    private val srsCardRepository: SrsCardRepository
) {

    suspend fun load(): MixedReviewCandidates {
        val letterDecks = letterSrsManager.getDecks()
        val vocabDecks = vocabSrsManager.getDecks()
        val srsCards = srsCardRepository.getAll()

        val cards = buildList {
            MixedReviewMode.entries.forEach { mode ->
                val due: List<Pair<String, Long>> = when (mode.isLetter) {
                    true -> letterDecks.dailyDueCards(mode.letterPracticeType())
                    false -> vocabDecks.dailyDueCards(mode.vocabPracticeType())
                        .map { (cardId, deckId) -> cardId.toString() to deckId }
                }
                due.forEach { (itemKey, deckId) ->
                    val card = srsCards[SrsCardKey(itemKey, mode.practiceTypeValue)] ?: return@forEach
                    add(MixedReviewCard(itemKey, mode, deckId, card))
                }
            }
        }

        return MixedReviewCandidates(
            cards = cards,
            letterDueLeft = letterDecks.dailyProgress.totalLeftover.due
                .takeIf { letterDecks.dailyLimitEnabled },
            vocabDueLeft = vocabDecks.dailyProgress.totalLeftover.due
                .takeIf { vocabDecks.dailyLimitEnabled }
        )
    }

    private fun MixedReviewMode.letterPracticeType(): LetterPracticeType =
        LetterPracticeType.entries.first { it.srsPracticeType == srsPracticeType }

    private fun MixedReviewMode.vocabPracticeType(): VocabPracticeType =
        VocabPracticeType.entries.first { it.srsPracticeType == srsPracticeType }

}

/** The modes named in the stored preference; names it doesn't know are ignored. */
fun Set<String>.toMixedReviewModes(): Set<MixedReviewMode> =
    MixedReviewMode.entries.filter { it.name in this }.toSet()
