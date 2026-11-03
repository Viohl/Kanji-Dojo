package ua.syt0r.kanji.core.notes

import kotlinx.datetime.Instant

enum class NoteItemType(val value: String) {
    Letter("letter"),
    Word("word");

    companion object {
        fun fromValue(value: String): NoteItemType? = entries.find { it.value == value }
    }
}

enum class NoteAuthor(val value: String) {
    Me("me"),
    Claude("claude");

    companion object {
        fun fromValue(value: String): NoteAuthor? = entries.find { it.value == value }
    }
}

/** Identifies the kanji, kana or word a note is attached to. */
data class NoteTarget(
    val type: NoteItemType,
    val key: String
) {

    companion object {

        fun letter(character: String) = NoteTarget(NoteItemType.Letter, character)

        /**
         * Words are keyed by their dictionary word ID so a note follows the word across decks.
         * Words without a dictionary ID fall back to `kanji_reading|kana_reading`.
         */
        fun word(wordId: Long?, kanjiReading: String?, kanaReading: String): NoteTarget {
            val key = wordId?.toString() ?: "${kanjiReading.orEmpty()}|$kanaReading"
            return NoteTarget(NoteItemType.Word, key)
        }

    }

}

data class ItemNote(
    val target: NoteTarget,
    val author: NoteAuthor,
    val text: String,
    val updatedAt: Instant
)

/** Both notes on a single item; either may be absent. */
data class ItemNotes(
    val mine: ItemNote?,
    val claude: ItemNote?
) {
    companion object {
        val Empty = ItemNotes(null, null)
    }
}
