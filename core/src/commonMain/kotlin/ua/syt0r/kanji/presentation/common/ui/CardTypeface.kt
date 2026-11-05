package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.Font
import org.koin.compose.koinInject
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.klee_one_regular
import ua.syt0r.kanji.noto_serif_jp_regular
import kotlin.random.Random

/** The typefaces a card's prompt can be drawn in when the user varies them. */
enum class CardTypeface { System, Mincho, Textbook }

/** Which of [count] typefaces a review gets; [random] is injectable for tests. */
fun pickCardTypeface(random: Random = Random): CardTypeface =
    CardTypeface.entries[random.nextInt(CardTypeface.entries.size)]

/**
 * The typeface for the prompt of the card on screen, or null for the normal font, which is also what
 * it is while "Vary the typeface on cards" is off. The pick is made once per [cardKey] and kept
 * while that card stays on screen, rotation included. Use it for the prompt only: answers, notes
 * and the rest of the UI keep the normal font.
 */
@Composable
fun rememberCardPromptFontFamily(cardKey: Any?): FontFamily? {
    val preferences = koinInject<PreferencesContract.PracticePreferences>()
    // Read before the first frame (a preference read is quick), not in an effect, so the card never
    // shows in the normal font first. The setting can't change while a card is on screen.
    val enabled = remember(cardKey) { runBlocking { preferences.varyCardTypeface.get() } }
    if (!enabled) return null

    val typefaceIndex = rememberSaveable(cardKey) { pickCardTypeface().ordinal }
    return when (CardTypeface.entries[typefaceIndex]) {
        CardTypeface.System -> null
        CardTypeface.Mincho -> FontFamily(Font(Res.font.noto_serif_jp_regular))
        CardTypeface.Textbook -> FontFamily(Font(Res.font.klee_one_regular))
    }
}
