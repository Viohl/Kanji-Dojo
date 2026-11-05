package ua.syt0r.kanji.core.folder_sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import ua.syt0r.kanji.core.backup.BackupManager
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.NotesFolderAccess
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import ua.syt0r.kanji.core.time.toStudyDate

const val BackupsSubfolder = "backups"
const val BackupsToKeep = 7

fun dailyBackupFileName(studyDate: LocalDate): String = "kanji-dojo-$studyDate.zip"

private val dailyBackupNameRegex = Regex("""kanji-dojo-(\d{4}-\d{2}-\d{2})\.zip""")

/**
 * All but the newest [BackupsToKeep] daily backups, going by the dates in their names, plus any
 * temporary file left behind by an interrupted write. Anything else in the folder is left alone.
 */
fun dailyBackupsToDelete(fileNames: List<String>): List<String> {
    val backups = fileNames.filter { dailyBackupNameRegex.matches(it) }.sortedDescending()
    val temporary = fileNames.filter {
        it.endsWith(".tmp") && dailyBackupNameRegex.matches(it.removeSuffix(".tmp"))
    }
    return backups.drop(BackupsToKeep) + temporary
}

interface DailyFolderBackup {
    /** The app came to the foreground: backs up unless already done for this study day. */
    fun onAppForeground()
}

class DefaultDailyFolderBackup(
    private val folderUri: SuspendedProperty<String?>,
    private val lastBackupStudyDate: SuspendedProperty<String?>,
    private val dayStart: suspend () -> LocalTime,
    private val folderAccess: NotesFolderAccess,
    private val backupManager: BackupManager,
    private val clock: Clock = Clock.System,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : DailyFolderBackup {

    private val mutex = Mutex()

    override fun onAppForeground() {
        coroutineScope.launch { backupIfNeeded() }
    }

    /** Failures are only logged; the next return to the foreground tries again. */
    suspend fun backupIfNeeded() = mutex.withLock {
        val uri = folderUri.get() ?: return@withLock
        val studyDate = clock.now().toStudyDate(dayStart())
        if (lastBackupStudyDate.get() == studyDate.toString()) return@withLock

        try {
            folderAccess.writeFileFrom(
                folderUri = uri,
                fileName = dailyBackupFileName(studyDate),
                subfolder = BackupsSubfolder,
                write = { backupManager.backupTo(it) }
            )
            lastBackupStudyDate.set(studyDate.toString())
            Logger.d("Wrote the daily backup for $studyDate")
        } catch (e: Throwable) {
            Logger.e("Failed to write the daily backup: ${e.message}")
            return@withLock
        }

        runCatching {
            dailyBackupsToDelete(folderAccess.listFiles(uri, BackupsSubfolder))
                .forEach { folderAccess.deleteFile(uri, it, BackupsSubfolder) }
        }.onFailure { Logger.e("Failed to delete old backups: ${it.message}") }
    }

}
