import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.user_data.preferences.PreferencesCardTypefaceMode
import ua.syt0r.kanji.presentation.common.ui.CardTypeface
import ua.syt0r.kanji.presentation.common.ui.chooseCardTypeface
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

class CardTypefaceTest {

    private fun card(status: FsrsCardStatus, stability: Double) = SrsCard(
        FsrsCard(
            status = status,
            params = if (status == FsrsCardStatus.New) FsrsCardParams.New
            else FsrsCardParams.Existing(5.0, stability, Instant.fromEpochMilliseconds(0)),
            interval = 1.days,
            lapses = 0,
            repeats = 1
        )
    )

    private fun showings(card: SrsCard, count: Int = 2000): List<CardShowing> {
        val random = Random(7)
        return (1..count).map { CardShowing.draw(card, random) }
    }

    private fun share(mode: PreferencesCardTypefaceMode, card: SrsCard): Map<CardTypeface, Double> {
        val all = showings(card).map { chooseCardTypeface(mode, it) }
        return CardTypeface.entries.associateWith { typeface -> all.count { it == typeface } / all.size.toDouble() }
    }

    private val wellKnown = card(FsrsCardStatus.Review, 60.0)

    @Test
    fun offIsAlwaysTheSystemTypeface() {
        assertEquals(1.0, share(PreferencesCardTypefaceMode.Off, wellKnown).getValue(CardTypeface.System))
    }

    @Test
    fun everyCardPicksAllThreeEvenlyWhateverTheCard() {
        for (card in listOf(card(FsrsCardStatus.New, 0.0), wellKnown)) {
            val share = share(PreferencesCardTypefaceMode.EveryCard, card)
            CardTypeface.entries.forEach { assertEquals(1 / 3.0, share.getValue(it), 0.04) }
        }
    }

    @Test
    fun moreAsILearnKeepsNewAndShakyCardsInTheSystemTypeface() {
        listOf(
            card(FsrsCardStatus.New, 0.0),
            card(FsrsCardStatus.Learning, 100.0),
            card(FsrsCardStatus.Relearning, 100.0),
            card(FsrsCardStatus.Review, 3.0),
            card(FsrsCardStatus.Review, 1.0)
        ).forEach {
            assertEquals(1.0, share(PreferencesCardTypefaceMode.MoreAsILearn, it).getValue(CardTypeface.System))
        }
    }

    @Test
    fun moreAsILearnRisesToThreeQuartersSplitEvenly() {
        val known = share(PreferencesCardTypefaceMode.MoreAsILearn, wellKnown)
        assertEquals(0.25, known.getValue(CardTypeface.System), 0.04)
        assertEquals(0.375, known.getValue(CardTypeface.Mincho), 0.04)
        assertEquals(0.375, known.getValue(CardTypeface.Textbook), 0.04)

        // Halfway up the ramp (24 days), half of the top chance
        val halfway = share(PreferencesCardTypefaceMode.MoreAsILearn, card(FsrsCardStatus.Review, 24.0))
        assertEquals(1 - 0.375, halfway.getValue(CardTypeface.System), 0.04)
    }

    @Test
    fun theSameShowingAlwaysGetsTheSameTypeface() {
        showings(wellKnown, 50).forEach { showing ->
            val first = chooseCardTypeface(PreferencesCardTypefaceMode.MoreAsILearn, showing)
            repeat(5) { assertEquals(first, chooseCardTypeface(PreferencesCardTypefaceMode.MoreAsILearn, showing)) }
        }
    }

}
