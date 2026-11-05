package ua.syt0r.kanji.core.widget

/** Pins a shortcut that starts a deck's practice to the home screen. Bound on Android only. */
interface DeckShortcutPinner {
    fun isSupported(): Boolean

    /** False when the launcher can't pin shortcuts. */
    fun pin(isLetterDeck: Boolean, deckId: Long, title: String): Boolean
}
