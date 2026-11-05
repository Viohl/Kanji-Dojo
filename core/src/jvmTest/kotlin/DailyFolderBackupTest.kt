import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.LocalDateTime
import ua.syt0r.kanji.core.backup.BackupInfo
import ua.syt0r.kanji.core.backup.BackupManager
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.folder_sync.DefaultDailyFolderBackup
import ua.syt0r.kanji.core.user_data.database.DatabaseConnection
import ua.syt0r.kanji.core.user_data.database.DefaultUserDataDatabaseManager
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.use_case.UpdateLocalDataTimestampUseCase
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DailyFolderBackupTest {

    private val root = Files.createTempDirectory("kd-backups").toFile()
    private val folder = TestNotesFolder(root)
    private val folderUri = InMemoryProperty<String?>("content://folder")
    private val lastDate = InMemoryProperty<String?>(null)

    private var now = LocalDateTime(2026, 11, 5, 12, 0).toInstant(TimeZone.currentSystemDefault())
    private var backupCount = 0

    private val backupManager = object : BackupManager {
        override suspend fun backupTo(location: PlatformFile) {
            backupCount++
            location.javaFile.writeText("zip")
        }

        override suspend fun readInfoFrom(location: PlatformFile): BackupInfo = error("Not used")
        override suspend fun restoreFrom(location: PlatformFile) = error("Not used")
    }

    private val backup = DefaultDailyFolderBackup(
        folderUri = folderUri,
        lastBackupStudyDate = lastDate,
        dayStart = { LocalTime(4, 0) },
        folderAccess = folder,
        backupManager = backupManager,
        clock = object : Clock {
            override fun now(): Instant = now
        }
    )

    private fun at(day: Int, hour: Int) {
        now = LocalDateTime(2026, 11, day, hour, 0).toInstant(TimeZone.currentSystemDefault())
    }

    private fun backups() = root.resolve("backups").listFiles().orEmpty().map { it.name }.sorted()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun oncePerStudyDayNamedAfterIt() = runBlocking {
        at(5, 12)
        backup.backupIfNeeded()
        backup.backupIfNeeded()
        at(6, 1) // Still the study day of the 5th
        backup.backupIfNeeded()
        assertEquals(1, backupCount)
        assertEquals(listOf("kanji-dojo-2026-11-05.zip"), backups())

        at(6, 5)
        backup.backupIfNeeded()
        assertEquals(2, backupCount)
        assertEquals(listOf("kanji-dojo-2026-11-05.zip", "kanji-dojo-2026-11-06.zip"), backups())
    }

    @Test
    fun skippedWithoutAFolderAndDoneOnceThereIsOne() = runBlocking {
        folderUri.value = null
        backup.backupIfNeeded()
        assertEquals(0, backupCount)
        assertEquals(null, lastDate.value)

        folderUri.value = "content://folder"
        backup.backupIfNeeded()
        assertEquals(1, backupCount)
    }

    @Test
    fun failureIsRetriedOnTheNextForeground() = runBlocking {
        folder.failWrites = true
        backup.backupIfNeeded()
        assertEquals(null, lastDate.value)

        folder.failWrites = false
        backup.backupIfNeeded()
        assertEquals(listOf("kanji-dojo-2026-11-05.zip"), backups())
    }

    @Test
    fun writesToATemporaryNameAndKeepsTheNewestSeven() = runBlocking {
        val directory = root.resolve("backups").apply { mkdirs() }
        (1..9).forEach { directory.resolve("kanji-dojo-2026-10-0$it.zip").writeText("old") }
        directory.resolve("manual-backup.zip").writeText("mine")

        backup.backupIfNeeded()

        assertEquals(listOf("kanji-dojo-2026-11-05.zip.tmp"), folder.temporaryNamesSeen)
        assertEquals(
            (4..9).map { "kanji-dojo-2026-10-0$it.zip" } +
                    listOf("kanji-dojo-2026-11-05.zip", "manual-backup.zip"),
            backups()
        )
    }

    /** Backing up closes the connection: transactions must wait instead of hitting a closed one. */
    @Test
    fun transactionsSurviveABackupRunningAtTheSameTime() = runBlocking {
        val databaseFile = File.createTempFile("kd-gate", ".sqlite").apply { deleteOnExit() }
        fun newDriver() = JdbcSqliteDriver("jdbc:sqlite:${databaseFile.absolutePath}")
        newDriver().use { UserDataDatabase.Schema.create(it) }

        val manager = DefaultUserDataDatabaseManager(
            databasePlatformHandler = object : UserDataDatabaseContract.PlatformHandler {
                override suspend fun newConnection() =
                    newDriver().let { DatabaseConnection(it, UserDataDatabase(it)) }

                override fun getDatabaseAsFile(): PlatformFile = PlatformFile(databaseFile)
                override suspend fun replaceDatabaseFile(content: ByteReadChannel) = error("Not used")
            },
            updateLocalDataTimestampUseCase = object : UpdateLocalDataTimestampUseCase {
                override suspend fun invoke() = Unit
            }
        )

        withTimeout(60_000) {
            withContext(Dispatchers.Default) {
                val backups = List(20) { async { manager.withDisconnectedDatabase { } } }
                val reads = List(400) {
                    async { manager.readTransaction { getTotalReviewsCount().executeAsOne() } }
                }
                val results = reads.awaitAll()
                backups.awaitAll()
                assertTrue(results.all { it == 0L })
            }
        }
    }

}
