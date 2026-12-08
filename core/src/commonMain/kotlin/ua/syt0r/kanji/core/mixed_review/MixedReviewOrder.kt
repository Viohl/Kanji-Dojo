package ua.syt0r.kanji.core.mixed_review

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * The order a mixed review shows [cards] in, fixed when the session starts:
 * 1. modes alternate: no two neighbours share a mode where the mix allows it; where it doesn't,
 *    the cards outside the commonest mode are spread as evenly as possible;
 * 2. two cards that [areLookalikes] end up within two positions of each other, next to each other
 *    when their modes differ, otherwise with a card of another mode between them where there is
 *    one. Each card is paired with at most one other. This wins over rule 1;
 * 3. anything left open is decided by [random].
 */
fun <T> orderMixedReview(
    cards: List<T>,
    modeOf: (T) -> MixedReviewMode,
    areLookalikes: (T, T) -> Boolean,
    random: Random
): List<T> {
    if (cards.size < 2) return cards
    val n = cards.size
    val mode = { index: Int -> modeOf(cards[index]) }

    // Lookalike pairs, at most one per card
    val partner = IntArray(n) { -1 }
    (0 until n).flatMap { i -> (i + 1 until n).map { j -> i to j } }
        .filter { (i, j) -> areLookalikes(cards[i], cards[j]) }
        .shuffled(random)
        .forEach { (i, j) ->
            if (partner[i] == -1 && partner[j] == -1) {
                partner[i] = j
                partner[j] = i
            }
        }

    // One card of each pair is left out of the spreading and placed by its partner afterwards
    val held = (0 until n)
        .filter { partner[it] > it }
        .map { if (random.nextBoolean()) it else partner[it] }

    val sequence = spreadByMode((0 until n).filter { it !in held }, mode, random).toMutableList()

    val placedPairs = mutableListOf<Pair<Int, Int>>()
    held.shuffled(random).forEach { card ->
        val partnerIndex = sequence.indexOf(partner[card])
        // Inserting at a slot puts the card there and moves everything from it one along
        val slots = listOf(partnerIndex, partnerIndex + 1, partnerIndex - 1, partnerIndex + 2)
            .filter { it in 0..sequence.size }
            .distinct()
        val outsideOtherPairs = slots.filter { slot ->
            placedPairs.none { (a, b) ->
                val first = min(sequence.indexOf(a), sequence.indexOf(b))
                val second = max(sequence.indexOf(a), sequence.indexOf(b))
                slot in first + 1..second
            }
        }
        val scored = outsideOtherPairs.ifEmpty { slots }.map { slot ->
            val trial = sequence.toMutableList().apply { add(slot, card) }
            val distance = if (slot <= partnerIndex) partnerIndex + 1 - slot else slot - partnerIndex
            val sameMode = mode(card) == mode(partner[card])
            var score = sameModeNeighbours(trial, mode) * 10
            if (distance == 1 && sameMode) score += 4
            if (distance == 2) score += 1
            slot to score
        }
        val best = scored.minOf { it.second }
        val slot = scored.filter { it.second == best }.random(random).first
        sequence.add(slot, card)
        placedPairs += card to partner[card]
    }

    return sequence.map { cards[it] }
}

private fun sameModeNeighbours(sequence: List<Int>, mode: (Int) -> MixedReviewMode): Int =
    sequence.zipWithNext().count { (a, b) -> mode(a) == mode(b) }

/**
 * [items] in an order where no two neighbours share a mode, if the mix allows it. If one mode has
 * more than half the cards, the others are placed at even intervals among them.
 */
internal fun <T> spreadByMode(
    items: List<T>,
    mode: (T) -> MixedReviewMode,
    random: Random
): List<T> {
    if (items.size < 2) return items
    val byMode = items.groupBy(mode).mapValues { it.value.shuffled(random) }
    val (commonest, commonestItems) = byMode.maxBy { it.value.size }
    val n = items.size

    // Each mode's cards at even fractional positions with a random phase, so modes interleave
    fun interleaved(groups: Collection<List<T>>): MutableList<T> = groups
        .flatMap { group ->
            val phase = random.nextDouble()
            group.mapIndexed { i, item -> (i + phase) / group.size to item }
        }
        .sortedBy { it.first }
        .map { it.second }
        .toMutableList()

    if (commonestItems.size * 2 > n + 1) {
        // Some neighbours must share the commonest mode: spread the rest evenly among them
        val others = interleaved(byMode.filterKeys { it != commonest }.values)
        val positions = others.indices.map { k -> ((k + 0.5) * n / others.size).toInt().coerceIn(0, n - 1) }
        val result = MutableList<T?>(n) { null }
        positions.zip(others).forEach { (position, item) -> result[position] = item }
        val fill = commonestItems.iterator()
        return result.map { it ?: fill.next() }
    }

    val sequence = interleaved(byMode.values)
    repairNeighbours(sequence, mode)
    return sequence
}

/** Moves cards so that no two neighbours share a mode, as far as it can. */
private fun <T> repairNeighbours(sequence: MutableList<T>, mode: (T) -> MixedReviewMode) {
    var i = 1
    var steps = 0
    val maxSteps = sequence.size * sequence.size
    while (i < sequence.size && steps++ < maxSteps) {
        val previous = mode(sequence[i - 1])
        if (mode(sequence[i]) != previous) {
            i++
            continue
        }
        // Bring forward the next card of another mode
        val later = (i + 1 until sequence.size).firstOrNull { mode(sequence[it]) != previous }
        if (later != null) {
            sequence.add(i, sequence.removeAt(later))
            i++
            continue
        }
        // None left: move this card back into a gap between two cards of other modes
        val card = sequence[i]
        val gap = (1 until i - 1).firstOrNull {
            mode(sequence[it - 1]) != mode(card) && mode(sequence[it]) != mode(card)
        } ?: (if (mode(sequence[0]) != mode(card)) 0 else null)
        if (gap == null) {
            i++
            continue
        }
        sequence.removeAt(i)
        sequence.add(gap, card)
    }
}

/**
 * Whether two cards of a mixed review are lookalikes: two kanji that look alike, or two words
 * holding a pair of kanji that do. A kanji and a word are not compared.
 */
fun mixedReviewCardsAreLookalikes(
    first: MixedReviewCard,
    second: MixedReviewCard,
    kanjiOf: (MixedReviewCard) -> Set<String>,
    lookalikesOf: (String) -> Set<String>
): Boolean {
    if (first.mode.isLetter != second.mode.isLetter) return false
    val firstKanji = kanjiOf(first)
    val secondKanji = kanjiOf(second)
    return firstKanji.any { a ->
        secondKanji.any { b -> a != b && (b in lookalikesOf(a) || a in lookalikesOf(b)) }
    }
}
