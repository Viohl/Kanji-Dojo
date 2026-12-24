package ua.syt0r.kanji.presentation.screen.main.screen.practice_common

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import ua.syt0r.kanji.core.srs.CardFamiliarity
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.StabilityRamp
import kotlin.random.Random

/**
 * One showing of a card: the card as it was when it came up, and the random draws for every choice
 * made from how well it is known. The draws are made once, when the queue creates the showing, so a
 * choice can't change on recomposition, on returning from an info screen, or when undo steps back
 * within the card or brings a graded card back. A card that comes back after Again is a new showing,
 * with new draws.
 */
data class CardShowing(
    val card: SrsCard,
    /** Uniform in [0, 1): whether the prompt gets a typeface other than the usual one. */
    val typefaceDraw: Double,
    /** Uniform in [0, 1): which of the typefaces on offer it gets. */
    val typefacePickDraw: Double,
    /** Uniform in [0, 1): whether a reading card is asked by typing. */
    val typedRecallDraw: Double
) {

    /**
     * My note was opened as a hint before answering. It belongs to the showing, so it stays open
     * across parts, undo and a visit to an info screen, and starts closed when the card comes back.
     */
    val isNoteHintOpen: MutableState<Boolean> = mutableStateOf(false)

    fun familiarity(ramp: StabilityRamp): Double = CardFamiliarity.of(card, ramp)

    companion object {
        fun draw(card: SrsCard, random: Random) = CardShowing(
            card = card,
            typefaceDraw = random.nextDouble(),
            typefacePickDraw = random.nextDouble(),
            typedRecallDraw = random.nextDouble()
        )
    }

}

/** True with probability [chance], decided by a [draw] uniform in [0, 1). A chance of 0 is never. */
fun isChosen(draw: Double, chance: Double): Boolean = draw < chance
