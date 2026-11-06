package ua.syt0r.kanji.core.user_data.database.sqldelight

import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.user_data.database.ObservableUserDataRepository
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract

class SqlDelightSuspendedSentenceRepository(
    databaseManager: UserDataDatabaseContract.Manager
) : ObservableUserDataRepository(databaseManager), SuspendedSentenceRepository {

    override suspend fun getAll(): List<Pair<Long, Long>> = readTransaction {
        getSuspendedSentences().executeAsList().map { it.tatoeba_id to it.suspended_at }
    }

    override suspend fun suspend(tatoebaId: Long, at: Instant) = writeTransaction {
        suspendSentence(tatoebaId, at.toEpochMilliseconds())
    }

    override suspend fun restore(tatoebaId: Long) = writeTransaction {
        restoreSentence(tatoebaId)
    }

}
