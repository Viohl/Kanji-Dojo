import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.copyTo
import io.ktor.utils.io.streams.asByteWriteChannel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import ua.syt0r.kanji.core.backup.BackupInfo
import ua.syt0r.kanji.core.backup.JvmBackupArchiveHandler
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Goes through the real zip handler, the part of a backup that touches the database file. */
class BackupRoundTripTest {

    private lateinit var directory: File

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        directory = Files.createTempDirectory("kd-backup-test").toFile()
    }

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun backupAndRestore(database: File, version: Long): File = runBlocking {
        val handler = JvmBackupArchiveHandler()
        val zip = File(directory, "backup.zip")
        handler.writeBackupZip(
            backupInfo = BackupInfo(version, 0, "database.sqlite"),
            preferences = JsonObject(emptyMap()),
            database = PlatformFile(database),
            output = PlatformFile(zip)
        )

        val restored = File(directory, "restored.sqlite")
        handler.readBackupZip(PlatformFile(zip)) { data ->
            restored.outputStream().use {
                val channel = it.asByteWriteChannel()
                (data.databaseReadChannel as ByteReadChannel).copyTo(channel)
                channel.flushAndClose()
            }
        }
        restored
    }

    @Test
    fun reviewAnswerSurvivesBackupAndRestore() {
        val database = File(directory, "user_data.sqlite")
        JdbcSqliteDriver("jdbc:sqlite:${database.absolutePath}").use { driver ->
            UserDataDatabase.Schema.create(driver)
            UserDataDatabase(driver).userDataQueries
                .upsertReviewAnswer(1000, "12", 11, "食", "た", "しょく", 1500)
        }

        val restored = backupAndRestore(database, UserDataDatabase.Schema.version)

        JdbcSqliteDriver("jdbc:sqlite:${restored.absolutePath}").use { driver ->
            assertEquals(UserDataDatabase.Schema.version, driver.userVersion())
            assertEquals(
                listOf("1000|12|11|食|た|しょく|1500"),
                driver.queryList("SELECT * FROM review_answer;") { cursor ->
                    (0..6).joinToString("|") { cursor.getString(it).orEmpty() }
                }
            )
        }
    }

    @Test
    fun olderBackupUpgradesOnRestore() {
        val database = File(directory, "user_data.sqlite")
        JdbcSqliteDriver("jdbc:sqlite:${database.absolutePath}").use { driver ->
            UserDataDatabase.Schema.create(driver)
            driver.execAll(
                "DROP TABLE review_answer;",
                "PRAGMA user_version = 13;",
                """
                INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
                VALUES ('日', 0, 2, 12.5, 4.25, 9, 6, 123456, 86400000);
                """
            )
        }

        val restored = backupAndRestore(database, 13)

        // What the platform handlers do when connecting to the restored file
        JdbcSqliteDriver("jdbc:sqlite:${restored.absolutePath}").use { driver ->
            UserDataDatabase.Schema.migrate(
                driver,
                driver.userVersion(),
                UserDataDatabase.Schema.version,
                *realMigrationHooks()
            )
            assertEquals(UserDataDatabase.Schema.version, driver.userVersion())
            assertEquals(0, driver.queryLong("SELECT COUNT(*) FROM review_answer;"))
            assertEquals(0, driver.queryLong("SELECT lapses FROM fsrs_card;"))
        }
    }

}
