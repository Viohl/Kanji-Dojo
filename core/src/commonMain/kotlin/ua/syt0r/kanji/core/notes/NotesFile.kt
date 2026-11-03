package ua.syt0r.kanji.core.notes

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Format of `claude-notes.json` and `my-notes.json`. The author is implied by the file name.
 */
@Serializable
data class NotesFile(
    val version: Int,
    @SerialName("generated_at")
    val generatedAt: String? = null,
    val notes: List<NotesFileEntry>
) {
    companion object {
        const val CURRENT_VERSION = 1
        const val CLAUDE_NOTES_FILE_NAME = "claude-notes.json"
        const val MY_NOTES_FILE_NAME = "my-notes.json"
        const val MIME_TYPE = "application/json"
    }
}

@Serializable
data class NotesFileEntry(
    val type: String,
    val key: String,
    val text: String,
    /** Only for humans reading the file; ignored on import. */
    val label: String? = null
)

object NotesFileFormat {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        explicitNulls = false
    }

    /** Parses and validates a notes file; fails on malformed JSON, unknown version or bad entries. */
    fun parse(content: String): Result<NotesFile> = runCatching {
        val file = json.decodeFromString(NotesFile.serializer(), content)
        require(file.version == NotesFile.CURRENT_VERSION) {
            "Unsupported notes file version ${file.version}"
        }
        file.notes.forEachIndexed { index, entry ->
            require(NoteItemType.fromValue(entry.type) != null) {
                "Unknown type '${entry.type}' in entry $index"
            }
            require(entry.key.isNotEmpty()) { "Empty key in entry $index" }
        }
        file
    }

    fun encode(file: NotesFile): String = json.encodeToString(NotesFile.serializer(), file)

    /** ISO-8601 with the local UTC offset, e.g. `2026-11-04T12:00:00+13:00`. */
    fun formatTimestamp(
        instant: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): String {
        val dateTime = instant.toLocalDateTime(timeZone)
        val offset = timeZone.offsetAt(instant)
        fun Int.pad(length: Int = 2) = toString().padStart(length, '0')
        return dateTime.run {
            "${year.pad(4)}-${monthNumber.pad()}-${dayOfMonth.pad()}" +
                    "T${hour.pad()}:${minute.pad()}:${second.pad()}"
        } + offset.toString()
    }

}

/** Changes to apply to Claude's notes. Never contains notes by [NoteAuthor.Me]. */
data class ClaudeNotesImportChanges(
    val upserts: List<ItemNote>,
    val deletes: List<NoteTarget>
) {
    val isEmpty: Boolean get() = upserts.isEmpty() && deletes.isEmpty()
}

sealed interface ClaudeNotesImportPlan {
    data class Invalid(val reason: String) : ClaudeNotesImportPlan
    data class Apply(
        val file: NotesFile,
        val fingerprint: String,
        val changes: ClaudeNotesImportChanges
    ) : ClaudeNotesImportPlan
}

/**
 * Computes how Claude's notes must change so they match [file] exactly: entries that are new or
 * whose text differs are upserted, Claude's notes for items no longer in the file are deleted.
 * Notes written by me are ignored. Entries with blank text count as "no note". If the file lists
 * the same item twice, the last entry wins.
 */
fun computeClaudeNotesImport(
    file: NotesFile,
    currentNotes: List<ItemNote>,
    now: Instant
): ClaudeNotesImportChanges {
    val currentClaudeNotes = currentNotes
        .filter { it.author == NoteAuthor.Claude }
        .associateBy { it.target }

    val desired = LinkedHashMap<NoteTarget, String>()
    file.notes.forEach { entry ->
        val type = NoteItemType.fromValue(entry.type) ?: return@forEach
        val target = NoteTarget(type, entry.key)
        if (entry.text.isBlank()) desired.remove(target)
        else desired[target] = entry.text
    }

    val upserts = desired
        .filter { (target, text) -> currentClaudeNotes[target]?.text != text }
        .map { (target, text) -> ItemNote(target, NoteAuthor.Claude, text, now) }

    val deletes = currentClaudeNotes.keys.filter { it !in desired }

    return ClaudeNotesImportChanges(upserts, deletes)
}

/** Identifies a particular version of an imported file, to skip re-importing it. */
fun notesFileFingerprint(file: NotesFile, rawContent: String): String {
    return "${file.generatedAt}|${rawContent.length}|${rawContent.hashCode()}"
}

/** Parses [rawContent] and plans the import; a malformed file yields [ClaudeNotesImportPlan.Invalid]. */
fun planClaudeNotesImport(
    rawContent: String,
    currentNotes: List<ItemNote>,
    now: Instant
): ClaudeNotesImportPlan {
    val file = NotesFileFormat.parse(rawContent).getOrElse {
        return ClaudeNotesImportPlan.Invalid(it.message ?: it.toString())
    }
    return ClaudeNotesImportPlan.Apply(
        file = file,
        fingerprint = notesFileFingerprint(file, rawContent),
        changes = computeClaudeNotesImport(file, currentNotes, now)
    )
}

/** Builds `my-notes.json` content from my notes. */
fun buildMyNotesFile(
    myNotes: List<ItemNote>,
    labelProvider: (NoteTarget) -> String?,
    generatedAt: String
): NotesFile {
    val entries = myNotes
        .filter { it.author == NoteAuthor.Me && it.text.isNotBlank() }
        .sortedWith(compareBy({ it.target.type.ordinal }, { it.target.key }))
        .map { note ->
            NotesFileEntry(
                type = note.target.type.value,
                key = note.target.key,
                text = note.text,
                label = if (note.target.type == NoteItemType.Word) labelProvider(note.target) else null
            )
        }
    return NotesFile(
        version = NotesFile.CURRENT_VERSION,
        generatedAt = generatedAt,
        notes = entries
    )
}
