package ua.syt0r.kanji.core.user_data.database.sqldelight

import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.flags.ItemFlag
import ua.syt0r.kanji.core.flags.ItemFlagResolution
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.user_data.database.ItemFlagRepository
import ua.syt0r.kanji.core.user_data.database.ObservableUserDataRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.userdata.db.Item_flag

class SqlDelightItemFlagRepository(
    databaseManager: UserDataDatabaseContract.Manager
) : ObservableUserDataRepository(databaseManager), ItemFlagRepository {

    override suspend fun getFlags(target: NoteTarget): List<ItemFlag> = readTransaction {
        getItemFlags(target.type.value, target.key).executeAsList().mapNotNull { it.toDomain() }
    }

    override suspend fun getOpenFlags(): List<ItemFlag> = readTransaction {
        getOpenItemFlags().executeAsList().mapNotNull { it.toDomain() }
    }

    override suspend fun getAllFlags(): List<ItemFlag> = readTransaction {
        getAllItemFlags().executeAsList().mapNotNull { it.toDomain() }
    }

    override suspend fun add(flag: ItemFlag) = writeTransaction {
        insertItemFlag(
            id = flag.id,
            item_type = flag.target.type.value,
            item_key = flag.target.key,
            practice_type = flag.practiceType,
            text = flag.text,
            created_at = flag.createdAt.toEpochMilliseconds()
        )
    }

    override suspend fun updateText(id: String, text: String?) = writeTransaction {
        updateItemFlagText(text = text, id = id)
    }

    override suspend fun delete(id: String) = writeTransaction {
        deleteItemFlag(id)
    }

    override suspend fun resolve(resolutions: List<ItemFlagResolution>) {
        if (resolutions.isEmpty()) return
        writeTransaction {
            resolutions.forEach {
                resolveItemFlag(
                    resolvedAt = it.resolvedAt.toEpochMilliseconds(),
                    reply = it.reply,
                    id = it.id
                )
            }
        }
    }

    private fun Item_flag.toDomain(): ItemFlag? {
        val type = item_type?.let { NoteItemType.fromValue(it) }
        val key = item_key
        val createdAt = created_at
        if (type == null || key == null || createdAt == null) {
            Logger.e("Skipping flag $id with missing fields")
            return null
        }
        return ItemFlag(
            id = id,
            target = NoteTarget(type, key),
            practiceType = practice_type,
            text = text,
            createdAt = Instant.fromEpochMilliseconds(createdAt),
            resolvedAt = resolved_at?.let { Instant.fromEpochMilliseconds(it) },
            reply = reply
        )
    }

}
