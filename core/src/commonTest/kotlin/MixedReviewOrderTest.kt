import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode.KanjiRead
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode.KanjiWrite
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode.WordFlashcard
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode.WordReading
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode.WordWrite
import ua.syt0r.kanji.core.mixed_review.MixedReviewCard
import ua.syt0r.kanji.core.mixed_review.mixedReviewCardsAreLookalikes
import ua.syt0r.kanji.core.mixed_review.orderMixedReview
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.days
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MixedReviewOrderTest {

    private data class Card(val key: String, val mode: MixedReviewMode)

    private fun cards(vararg counts: Pair<MixedReviewMode, Int>): List<Card> =
        counts.flatMap { (mode, count) -> (1..count).map { Card("${mode.name}$it", mode) } }

    private fun order(
        cards: List<Card>,
        seed: Int,
        lookalikes: Set<Set<String>> = emptySet()
    ) = orderMixedReview(
        cards = cards,
        modeOf = { it.mode },
        areLookalikes = { a, b -> setOf(a.key, b.key) in lookalikes },
        random = Random(seed)
    )

    private fun List<Card>.sameModeNeighbours() = zipWithNext().count { (a, b) -> a.mode == b.mode }

    @Test
    fun noTwoNeighboursShareAModeInABalancedMix() {
        val mixes = listOf(
            cards(KanjiRead to 10, WordReading to 10),
            cards(KanjiWrite to 7, WordReading to 7, WordFlashcard to 6),
            cards(KanjiWrite to 4, KanjiRead to 4, WordFlashcard to 4, WordReading to 4, WordWrite to 4),
            cards(WordReading to 10, KanjiRead to 5, WordWrite to 5),
            cards(WordReading to 6, KanjiRead to 5)
        )
        mixes.forEach { mix ->
            repeat(100) { seed ->
                val ordered = order(mix, seed)
                assertEquals(mix.toSet(), ordered.toSet())
                assertEquals(mix.size, ordered.size)
                assertEquals(0, ordered.sameModeNeighbours(), "seed $seed: ${ordered.map { it.mode }}")
            }
        }
    }

    @Test
    fun anUnbalancedMixSpreadsTheMinorityEvenly() {
        val mix = cards(WordReading to 20, KanjiRead to 1, WordFlashcard to 1)
        repeat(100) { seed ->
            val ordered = order(mix, seed)
            val positions = ordered.withIndex().filter { it.value.mode != WordReading }.map { it.index }
            assertEquals(2, positions.size)
            // 22 cards and 2 minority cards: one in each half, 11 apart
            assertEquals(11, positions[1] - positions[0], "seed $seed: $positions")
            assertTrue(positions[0] in 4..6)
        }

        val wider = cards(WordReading to 24, KanjiWrite to 3, WordWrite to 3)
        repeat(100) { seed ->
            val positions = order(wider, seed).withIndex()
                .filter { it.value.mode != WordReading }.map { it.index }
            val gaps = positions.zipWithNext { a, b -> b - a }
            // 30 cards, 6 minority cards: every 5th
            assertTrue(gaps.all { it == 5 }, "seed $seed: $positions")
        }
    }

    @Test
    fun aLookalikePairEndsUpWithinTwoPositions() {
        val mix = cards(KanjiRead to 6, WordReading to 6, WordFlashcard to 6)
        repeat(100) { seed ->
            val random = Random(seed)
            val first = mix.random(random)
            val second = (mix - first).random(random)
            val ordered = order(mix, seed, lookalikes = setOf(setOf(first.key, second.key)))
            val distance = abs(ordered.indexOf(first) - ordered.indexOf(second))
            assertTrue(distance in 1..2, "seed $seed: $distance")
            assertEquals(mix.toSet(), ordered.toSet())
        }
    }

    @Test
    fun lookalikesOfDifferentModesSitNextToEachOther() {
        val mix = cards(KanjiRead to 5, KanjiWrite to 5)
        repeat(100) { seed ->
            val pair = setOf("KanjiRead2", "KanjiWrite4")
            val ordered = order(mix, seed, lookalikes = setOf(pair))
            val indices = ordered.withIndex().filter { it.value.key in pair }.map { it.index }
            assertEquals(1, indices[1] - indices[0], "seed $seed")
        }
    }

    @Test
    fun lookalikesOfTheSameModeGetACardOfAnotherModeBetweenThem() {
        val mix = cards(KanjiRead to 5, WordReading to 5)
        repeat(100) { seed ->
            val pair = setOf("KanjiRead1", "KanjiRead3")
            val ordered = order(mix, seed, lookalikes = setOf(pair))
            val indices = ordered.withIndex().filter { it.value.key in pair }.map { it.index }
            assertEquals(2, indices[1] - indices[0], "seed $seed")
            assertEquals(WordReading, ordered[indices[0] + 1].mode)
        }
    }

    @Test
    fun severalPairsAllStayClose() {
        val mix = cards(KanjiRead to 8, WordReading to 8, KanjiWrite to 4)
        val pairs = listOf(
            "KanjiRead1" to "KanjiRead2",
            "WordReading1" to "WordReading5",
            "KanjiWrite1" to "KanjiRead7"
        )
        repeat(100) { seed ->
            val ordered = order(mix, seed, lookalikes = pairs.map { setOf(it.first, it.second) }.toSet())
            pairs.forEach { (a, b) ->
                val distance = abs(ordered.indexOfFirst { it.key == a } - ordered.indexOfFirst { it.key == b })
                assertTrue(distance in 1..2, "seed $seed, $a/$b: $distance")
            }
        }
    }

    @Test
    fun twoKanjiOrTwoWordsAreComparedButNotAKanjiAndAWord() {
        val card = { key: String, mode: MixedReviewMode ->
            MixedReviewCard(key, mode, 1, mixedReviewTestCard)
        }
        val kanji = mapOf("1" to setOf("末", "日"), "2" to setOf("未"), "3" to setOf("月"))
        val kanjiOf = { c: MixedReviewCard -> if (c.mode.isLetter) setOf(c.itemKey) else kanji.getValue(c.itemKey) }
        val lookalikesOf = { k: String -> if (k == "末") setOf("未") else emptySet() }
        fun alike(a: MixedReviewCard, b: MixedReviewCard) = mixedReviewCardsAreLookalikes(a, b, kanjiOf, lookalikesOf)

        // Either direction of the lookalike data counts
        assertTrue(alike(card("末", KanjiRead), card("未", KanjiWrite)))
        assertTrue(alike(card("未", KanjiRead), card("末", KanjiRead)))
        assertTrue(alike(card("1", WordReading), card("2", WordFlashcard)))
        assertFalse(alike(card("1", WordReading), card("3", WordReading)))
        assertFalse(alike(card("末", KanjiRead), card("2", WordReading)))
    }

    @Test
    fun theOrderIsFixedByTheRandom() {
        val mix = cards(KanjiRead to 5, WordReading to 5, WordWrite to 5)
        assertEquals(order(mix, 7), order(mix, 7))
    }

    @Test
    fun smallQueuesAreLeftAlone() {
        assertEquals(emptyList(), order(emptyList(), 1))
        val one = cards(KanjiRead to 1)
        assertEquals(one, order(one, 1))
    }

}

private val mixedReviewTestCard = SrsCard(
    FsrsCard(FsrsCardStatus.Review, FsrsCardParams.New, 1.days, lapses = 0, repeats = 1)
)
