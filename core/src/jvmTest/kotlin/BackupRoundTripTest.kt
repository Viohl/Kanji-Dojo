import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.copyTo
import io.ktor.utils.io.streams.asByteWriteChannel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import ua.syt0r.kanji.core.backup.BackupInfo
import ua.syt0r.kanji.core.backup.BackupRestoreCompletionNotifier
import ua.syt0r.kanji.core.backup.DefaultBackupManager
import ua.syt0r.kanji.core.backup.JvmBackupArchiveHandler
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.user_data.database.DatabaseConnection
import ua.syt0r.kanji.core.user_data.database.DefaultUserDataDatabaseManager
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.use_case.UpdateLocalDataTimestampUseCase
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import ua.syt0r.kanji.core.user_data.preferences.PreferencesBackupManager
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Backup and restore through the real manager and zip handler, connecting the way
 * `JvmUserDataDatabasePlatformHandler` does but on a temporary file. The Android driver and zip
 * handler can't run on the JVM, so that path needs checking on a device.
 */
class BackupRoundTripTest {

    private lateinit var directory: File
    private lateinit var databaseFile: File

    private lateinit var manager: DefaultUserDataDatabaseManager
    private lateinit var backupManager: DefaultBackupManager

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        directory = Files.createTempDirectory("kd-backup-test").toFile()
        databaseFile = File(directory, "user_data.sqlite")

        manager = DefaultUserDataDatabaseManager(
            databasePlatformHandler = object : UserDataDatabaseContract.PlatformHandler {
                override suspend fun newConnection(): DatabaseConnection {
                    val driver = openDriver(databaseFile)
                    if (driver.userVersion() == 0L) {
                        UserDataDatabase.Schema.create(driver)
                    } else {
                        UserDataDatabase.Schema.migrate(
                            driver,
                            driver.userVersion(),
                            UserDataDatabase.Schema.version,
                            *realMigrationHooks()
                        )
                    }
                    return DatabaseConnection(driver, UserDataDatabase(driver))
                }

                override fun getDatabaseAsFile() = PlatformFile(databaseFile)

                override suspend fun replaceDatabaseFile(content: ByteReadChannel) {
                    databaseFile.outputStream().use {
                        val channel = it.asByteWriteChannel()
                        content.copyTo(channel)
                        channel.flushAndClose()
                    }
                }
            },
            updateLocalDataTimestampUseCase = object : UpdateLocalDataTimestampUseCase {
                override suspend fun invoke() = Unit
            }
        )

        backupManager = DefaultBackupManager(
            userDataDatabaseManager = manager,
            preferencesBackupManager = object : PreferencesBackupManager {
                override suspend fun exportPreferences() = JsonObject(emptyMap())
                override suspend fun importPreferences(jsonObject: JsonObject) = Unit
            },
            archiveHandler = JvmBackupArchiveHandler(),
            restoreCompletionNotifier = object : BackupRestoreCompletionNotifier {
                override suspend fun notify() = Unit
            }
        )
    }

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun openDriver(file: File): SqlDriver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")

    private fun answerRows(): List<String> = openDriver(databaseFile).use { driver ->
        driver.queryList("SELECT * FROM review_answer;") { cursor ->
            (0..6).joinToString("|") { cursor.getString(it).orEmpty() }
        }
    }

    @Test
    fun reviewAnswerSurvivesBackupAndRestore(): Unit = runBlocking {
        val zip = PlatformFile(File(directory, "backup.zip"))
        manager.writeTransaction { upsertReviewAnswer(1000, "12", 11, "食", "た", "しょく", 1500, 0, "pick", 0) }

        backupManager.backupTo(zip)
        assertEquals(UserDataDatabase.Schema.version, backupManager.readInfoFrom(zip).databaseVersion)

        // Changes after the backup must be gone once it's restored
        manager.writeTransaction {
            upsertReviewAnswer(2000, "13", 11, "飯", "めし", "はん", 900, 0, "pick", 0)
        }

        backupManager.restoreFrom(zip)

        assertEquals(listOf("1000|12|11|食|た|しょく|1500"), answerRows())
    }

    @Test
    fun olderBackupUpgradesOnRestore(): Unit = runBlocking {
        // A true v13 database, built by the migrations themselves
        val oldFile = File(directory, "old.sqlite")
        openDriver(oldFile).use { driver ->
            driver.execAll(*V1_SCHEMA.toTypedArray())
            driver.execAll("PRAGMA user_version = 1;")
            UserDataDatabase.Schema.migrate(driver, 1, 13, *realMigrationHooks())
            assertEquals(13, driver.userVersion())
            assertFalse(driver.hasTable("review_answer"))
            driver.execAll(
                """
                INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
                VALUES ('日', 0, 2, 12.5, 4.25, 9, 6, 123456, 86400000);
                """
            )
        }

        val zip = PlatformFile(File(directory, "old-backup.zip"))
        JvmBackupArchiveHandler().writeBackupZip(
            backupInfo = BackupInfo(13, 0, "database.sqlite"),
            preferences = JsonObject(emptyMap()),
            database = PlatformFile(oldFile),
            output = zip
        )

        backupManager.restoreFrom(zip)

        assertEquals(0, manager.readTransaction { getFsrsCards().executeAsOne().lapses })
        assertEquals(emptyList(), answerRows())
        manager.writeTransaction { upsertReviewAnswer(1000, "日", 0, "日", "ひ", "にち", 700, 0, "pick", 0) }
        assertEquals(1, answerRows().size)
        assertEquals(UserDataDatabase.Schema.version, openDriver(databaseFile).use { it.userVersion() })
    }

    private fun sessionKindRows(): List<String> = openDriver(databaseFile).use { driver ->
        driver.queryList("SELECT key, practice_type, timestamp, session_kind FROM review_history ORDER BY timestamp;") {
            "${it.getString(0)}|${it.getLong(1)}|${it.getLong(2)}|${it.getString(3)}"
        }
    }

    @Test
    fun sessionKindSurvivesBackupAndRestore(): Unit = runBlocking {
        val zip = PlatformFile(File(directory, "backup.zip"))
        manager.writeTransaction {
            upsertReview("日", 0, 1000, 1500, 3, 0, 1, "mixed")
            upsertReview("月", 0, 2000, 1500, 3, 0, 1, "single")
        }

        backupManager.backupTo(zip)
        manager.writeTransaction { upsertReview("火", 0, 3000, 1500, 3, 0, 1, "mixed") }
        backupManager.restoreFrom(zip)

        assertEquals(listOf("日|0|1000|mixed", "月|0|2000|single"), sessionKindRows())
    }

    @Test
    fun version18BackupRestoresWithReviewsAsSingle(): Unit = runBlocking {
        val oldFile = File(directory, "v18.sqlite")
        openDriver(oldFile).use { driver ->
            driver.execAll(*V1_SCHEMA.toTypedArray())
            driver.execAll("PRAGMA user_version = 1;")
            UserDataDatabase.Schema.migrate(driver, 1, 18, *realMigrationHooks())
            assertEquals(18, driver.userVersion())
            driver.execAll(
                """
                INSERT INTO review_history(key, practice_type, timestamp, duration, grade, mistakes, deck_id)
                VALUES ('日', 0, 1000, 1500, 3, 0, 1);
                """
            )
        }

        val zip = PlatformFile(File(directory, "v18-backup.zip"))
        JvmBackupArchiveHandler().writeBackupZip(
            backupInfo = BackupInfo(18, 0, "database.sqlite"),
            preferences = JsonObject(emptyMap()),
            database = PlatformFile(oldFile),
            output = zip
        )

        backupManager.restoreFrom(zip)

        assertEquals(UserDataDatabase.Schema.version, openDriver(databaseFile).use { it.userVersion() })
        assertEquals(listOf("日|0|1000|single"), sessionKindRows())
        manager.writeTransaction { upsertReview("月", 0, 2000, 1500, 3, 0, 1, "mixed") }
        assertEquals(listOf("日|0|1000|single", "月|0|2000|mixed"), sessionKindRows())
    }

}
