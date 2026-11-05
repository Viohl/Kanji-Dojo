package ua.syt0r.kanji.core.user_data.database.sqldelight

import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.ItemNote
import ua.syt0r.kanji.core.notes.NoteAuthor
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.user_data.database.ItemNoteRepository
import ua.syt0r.kanji.core.user_data.database.ObservableUserDataRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.userdata.db.Item_note

class SqlDelightItemNoteRepository(
    databaseManager: UserDataDatabaseContract.Manager
) : ObservableUserDataRepository(databaseManager), ItemNoteRepository {

    override suspend fun getNotes(target: NoteTarget): List<ItemNote> = readTransaction {
        getItemNotes(target.type.value, target.key).executeAsList().mapNotNull { it.toDomain() }
    }

    override suspend fun upsert(note: ItemNote) = writeTransaction {
        upsertNote(note)
    }

    override suspend fun delete(target: NoteTarget, author: NoteAuthor) = writeTransaction {
        deleteItemNote(target.type.value, target.key, author.value)
    }

    override suspend fun getAllByAuthor(author: NoteAuthor): List<ItemNote> = readTransaction {
        getItemNotesByAuthor(author.value).executeAsList().mapNotNull { it.toDomain() }
    }

    override suspend fun deleteAllByAuthor(author: NoteAuthor) = writeTransaction {
        deleteItemNotesByAuthor(author.value)
    }

    override suspend fun getClaudeNotesSeen(): Map<NoteTarget, String> = readTransaction {
        getClaudeNotesSeen().executeAsList().mapNotNull { row ->
            NoteItemType.fromValue(row.item_type)?.let { NoteTarget(it, row.item_key) to row.text_hash }
        }.toMap()
    }

    override suspend fun setClaudeNoteSeen(target: NoteTarget, textHash: String) = writeTransaction {
        upsertClaudeNoteSeen(target.type.value, target.key, textHash)
    }

    override suspend fun applyChanges(
        upserts: List<ItemNote>,
        deletes: List<Pair<NoteTarget, NoteAuthor>>
    ) {
        if (upserts.isEmpty() && deletes.isEmpty()) return
        writeTransaction {
            deletes.forEach { (target, author) ->
                deleteItemNote(target.type.value, target.key, author.value)
            }
            upserts.forEach { upsertNote(it) }
        }
    }

    private fun ua.syt0r.kanji.core.userdata.db.UserDataQueries.upsertNote(note: ItemNote) {
        upsertItemNote(
            item_type = note.target.type.value,
            item_key = note.target.key,
            author = note.author.value,
            text = note.text,
            updated_at = note.updatedAt.toEpochMilliseconds()
        )
    }

    private fun Item_note.toDomain(): ItemNote? {
        val type = NoteItemType.fromValue(item_type)
        val author = NoteAuthor.fromValue(author)
        if (type == null || author == null) {
            Logger.e("Skipping note with unknown type[$item_type] or author[${this.author}]")
            return null
        }
        return ItemNote(
            target = NoteTarget(type, item_key),
            author = author,
            text = text,
            updatedAt = Instant.fromEpochMilliseconds(updated_at)
        )
    }

}
