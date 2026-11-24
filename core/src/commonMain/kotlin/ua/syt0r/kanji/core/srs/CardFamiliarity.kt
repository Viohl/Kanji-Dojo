package ua.syt0r.kanji.core.srs

import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus

/**
 * A linear ramp on FSRS stability, in days: 0 at [lowerDays] and below, 1 at [upperDays] and above.
 * Each caller keeps its own, as a named constant next to where it is used.
 */
data class StabilityRamp(val lowerDays: Double, val upperDays: Double) {
    init {
        require(upperDays > lowerDays) { "The upper bound must be above the lower one" }
    }
}

/**
 * How well a card is known, from 0 to 1, built from its FSRS state: 0 for new, learning and
 * relearning cards, and for a card in review a [StabilityRamp] on its stability. The one measure
 * used wherever practice adapts to how well a card is known.
 */
object CardFamiliarity {

    fun of(card: FsrsCard, ramp: StabilityRamp): Double {
        if (card.status != FsrsCardStatus.Review) return 0.0
        val stability = (card.params as? FsrsCardParams.Existing)?.stability ?: return 0.0
        return ((stability - ramp.lowerDays) / (ramp.upperDays - ramp.lowerDays)).coerceIn(0.0, 1.0)
    }

    fun of(card: SrsCard, ramp: StabilityRamp): Double = of(card.fsrsCard, ramp)

}
