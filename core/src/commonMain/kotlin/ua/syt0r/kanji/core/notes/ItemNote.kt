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
    val claude: ItemNote?,
    /** Claude's note is new, or has changed since it was last on screen. */
    val claudeIsUnread: Boolean = false
) {
    companion object {
        val Empty = ItemNotes(null, null)
    }
}

/** An item whose note from Claude hasn't been seen, with what's needed to name and open it. */
data class UnreadClaudeNote(
    val target: NoteTarget,
    val wordId: Long? = null,
    val kanjiReading: String? = null,
    val kanaReading: String? = null,
    /** False for a word the dictionary doesn't have, so that has no info screen to show the note. */
    val canOpen: Boolean = true
)

/** FNV-1a over the text's UTF-16 units: small, and the same on every platform and run. */
fun claudeNoteTextHash(text: String): String {
    var hash = -3750763034362895579L
    text.forEach { char ->
        hash = (hash xor char.code.toLong()) * 1099511628211L
    }
    return hash.toULong().toString(16)
}

/** Claude's notes that are new or whose text differs from what was last seen. */
fun findUnreadClaudeNotes(
    claudeNotes: List<ItemNote>,
    seenHashes: Map<NoteTarget, String>
): List<ItemNote> = claudeNotes.filter { seenHashes[it.target] != claudeNoteTextHash(it.text) }
