package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.Font
import org.koin.compose.koinInject
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.srs.StabilityRamp
import ua.syt0r.kanji.core.user_data.preferences.PreferencesCardTypefaceMode
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.klee_one_regular
import ua.syt0r.kanji.noto_serif_jp_regular
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.isChosen

/** The typefaces a card's prompt can be drawn in when the user varies them. */
enum class CardTypeface { System, Mincho, Textbook }

/** "More as I learn them": the chance of another typeface rises from 0 at 3 days' stability... */
val TypefaceFamiliarityRamp = StabilityRamp(lowerDays = 3.0, upperDays = 45.0)

/** ...to this at 45 days. */
const val MAX_OTHER_TYPEFACE_CHANCE = 0.75

private val OtherTypefaces = listOf(CardTypeface.Mincho, CardTypeface.Textbook)

/** The entry a draw uniform in [0, 1) picks, each equally likely. */
private fun <T> List<T>.pick(draw: Double): T = get((draw * size).toInt().coerceIn(0, lastIndex))

/**
 * The typeface for the prompt of [showing] under [mode]:
 * - Off: the system one.
 * - Every card: any of the three, equally likely.
 * - More as I learn them: the system one, unless chosen otherwise with a chance that rises with how
 *   well the card is known ([TypefaceFamiliarityRamp], up to [MAX_OTHER_TYPEFACE_CHANCE]); then
 *   either of the other two, equally likely.
 */
fun chooseCardTypeface(mode: PreferencesCardTypefaceMode, showing: CardShowing): CardTypeface =
    when (mode) {
        PreferencesCardTypefaceMode.Off -> CardTypeface.System
        PreferencesCardTypefaceMode.EveryCard -> CardTypeface.entries.pick(showing.typefacePickDraw)
        PreferencesCardTypefaceMode.MoreAsILearn -> {
            val chance = MAX_OTHER_TYPEFACE_CHANCE * showing.familiarity(TypefaceFamiliarityRamp)
            if (isChosen(showing.typefaceDraw, chance)) OtherTypefaces.pick(showing.typefacePickDraw)
            else CardTypeface.System
        }
    }

/**
 * The typeface for the prompt of the card on screen, or null for the normal font. The choice comes
 * from the draws of [showing], made once by the queue, so it holds while the card stays on screen:
 * recomposition, rotation and coming back from an info screen included. Use it for the prompt
 * only: answers, notes and the rest of the UI keep the normal font.
 */
@Composable
fun rememberCardPromptFontFamily(showing: CardShowing): FontFamily? {
    val preferences = koinInject<PreferencesContract.PracticePreferences>()
    // Read before the first frame (a preference read is quick), not in an effect, so the card never
    // shows in the normal font first. The setting can't change while a card is on screen.
    val mode = remember(showing) { runBlocking { preferences.cardTypefaceMode.get() } }
    return when (chooseCardTypeface(mode, showing)) {
        CardTypeface.System -> null
        CardTypeface.Mincho -> FontFamily(Font(Res.font.noto_serif_jp_regular))
        CardTypeface.Textbook -> FontFamily(Font(Res.font.klee_one_regular))
    }
}
