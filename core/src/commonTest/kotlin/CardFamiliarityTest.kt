import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.srs.CardFamiliarity
import ua.syt0r.kanji.core.srs.StabilityRamp
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

class CardFamiliarityTest {

    private val ramp = StabilityRamp(lowerDays = 10.0, upperDays = 30.0)

    private fun card(status: FsrsCardStatus, stability: Double?) = FsrsCard(
        status = status,
        params = if (stability == null) FsrsCardParams.New else FsrsCardParams.Existing(
            difficulty = 5.0,
            stability = stability,
            reviewTime = Instant.fromEpochMilliseconds(0)
        ),
        interval = 1.days,
        lapses = 0,
        repeats = 3
    )

    @Test
    fun newCardIsZero() {
        assertEquals(0.0, CardFamiliarity.of(card(FsrsCardStatus.New, null), ramp))
    }

    @Test
    fun learningAndRelearningCardsAreZeroWhateverTheirStability() {
        assertEquals(0.0, CardFamiliarity.of(card(FsrsCardStatus.Learning, 100.0), ramp))
        assertEquals(0.0, CardFamiliarity.of(card(FsrsCardStatus.Relearning, 100.0), ramp))
    }

    @Test
    fun zeroAtAndBelowTheLowerBound() {
        assertEquals(0.0, CardFamiliarity.of(card(FsrsCardStatus.Review, 10.0), ramp))
        assertEquals(0.0, CardFamiliarity.of(card(FsrsCardStatus.Review, 2.0), ramp))
    }

    @Test
    fun oneAtAndAboveTheUpperBound() {
        assertEquals(1.0, CardFamiliarity.of(card(FsrsCardStatus.Review, 30.0), ramp))
        assertEquals(1.0, CardFamiliarity.of(card(FsrsCardStatus.Review, 400.0), ramp))
    }

    @Test
    fun halfwayIsHalf() {
        assertEquals(0.5, CardFamiliarity.of(card(FsrsCardStatus.Review, 20.0), ramp), 1e-9)
    }

}
