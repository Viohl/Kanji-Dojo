package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontFamily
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
    val enabled by produceState(false) { value = preferences.varyCardTypeface.get() }
    if (!enabled) return null

    val typefaceIndex = rememberSaveable(cardKey) { pickCardTypeface().ordinal }
    return when (CardTypeface.entries[typefaceIndex]) {
        CardTypeface.System -> null
        CardTypeface.Mincho -> FontFamily(Font(Res.font.noto_serif_jp_regular))
        CardTypeface.Textbook -> FontFamily(Font(Res.font.klee_one_regular))
    }
}
