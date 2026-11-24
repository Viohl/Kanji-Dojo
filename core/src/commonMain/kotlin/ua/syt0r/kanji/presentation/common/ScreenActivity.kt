package ua.syt0r.kanji.presentation.common

import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf

private object AlwaysActive : State<Boolean> {
    override val value: Boolean = true
}

/**
 * Whether the screen is in front of the user: false while the app is in the background or another
 * screen is open on top of it. Platforms that can tell provide it per screen (Android: from the
 * navigation entry's lifecycle); elsewhere the screen counts as always in front.
 */
val LocalScreenIsActive = compositionLocalOf<State<Boolean>> { AlwaysActive }
