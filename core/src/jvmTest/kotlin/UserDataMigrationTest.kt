import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.DetailedVocabReading
import ua.syt0r.kanji.core.app_data.data.DetailedVocabSense
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Runs every migration and hook. With `KD_TEST_DB` set, also upgrades a copy of a real database or
 * backup zip; see CLAUDE.md.
 */
class UserDataMigrationTest {

    private val currentVersion = UserDataDatabase.Schema.version

    init {
        ensureTestKoinStarted()
    }

    private val detailedWords = mapOf(
        WORD_ID to DetailedJapaneseWord(
            id = WORD_ID,
            senseList = listOf(
                DetailedVocabSense(
                    glossary = listOf("rice"),
                    partOfSpeechList = emptyList(),
                    readings = listOf(
                        DetailedVocabReading(
                            elementId = 1,
                            kanji = "御飯",
                            kana = "ごはん",
                            furigana = null,
                            info = emptySet(),
                            noKanji = false
                        )
                    )
                )
            )
        )
    )

    /** Data that older app versions would have added, inserted as soon as its table exists. */
    private val seedCallbacks = arrayOf(
        AfterVersion(2) {
            it.execAll(
                "INSERT INTO reading_review(character, practice_id, timestamp, mistakes) VALUES ('日', 1, 2000, 0);"
            )
        },
        AfterVersion(7) {
            it.execAll(
                "INSERT INTO vocab_deck(id, title) VALUES (1, 'Words');",
                "INSERT INTO vocab_deck_entry(word_id, deck_id) VALUES ($WORD_ID, 1);",
                """
                INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
                VALUES ('$WORD_ID', 'flashcard', 2, 5.0, 5.0, 0, 2, 3000, 86400000);
                """
            )
        },
        AfterVersion(9) {
            it.execAll(
                """
                INSERT INTO review_history(key, practice_type, timestamp, duration, grade, mistakes, deck_id)
                VALUES ('$WORD_ID', 10, 3000, 1000, 3, 0, 1);
                """
            )
        }
    )

    private fun createV1Database(): SqlDriver {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.execAll(*V1_SCHEMA.toTypedArray())
        driver.execAll(
            "PRAGMA user_version = 1;",
            "INSERT INTO practice(id, name) VALUES (1, 'Deck');",
            "INSERT INTO practice_entry(character, practice_id) VALUES ('日', 1);",
            "INSERT INTO writing_review(character, practice_id, timestamp, mistakes) VALUES ('日', 1, 1000, 0);",
            "INSERT INTO writing_review(character, practice_id, timestamp, mistakes) VALUES ('日', 1, 1500, 5);"
        )
        return driver
    }

    private fun SqlDriver.migrateAllFrom(version: Long) {
        UserDataDatabase.Schema.migrate(
            this,
            version,
            currentVersion,
            *seedCallbacks,
            *realMigrationHooks(detailedWords)
        )
    }

    @Test
    fun freshInstallIsAtCurrentVersion() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        // UserData.sq sets this itself; it must be bumped with every migration
        assertEquals(currentVersion, driver.userVersion())
    }

    @Test
    fun fullMigrationChainMatchesCurrentSchema() {
        val driver = createV1Database()
        driver.migrateAllFrom(1)

        assertEquals(currentVersion, driver.userVersion())
        assertEquals(freshSchemaShape(), driver.schemaShape())
    }

    @Test
    fun fullMigrationChainKeepsData() {
        val driver = createV1Database()
        driver.migrateAllFrom(1)

        assertEquals(
            listOf("Deck"),
            driver.queryList("SELECT name FROM letter_deck;") { it.getString(0)!! }
        )
        assertEquals(1, driver.queryLong("SELECT COUNT(*) FROM letter_deck_entry;"))

        // Letter reviews moved to review_history, with cards rebuilt from them by the hook
        assertEquals(
            listOf("日|0|1000|3", "日|0|1500|1", "日|1|2000|3"),
            driver.queryList(
                "SELECT key, practice_type, timestamp, grade FROM review_history WHERE practice_type < 10 ORDER BY timestamp;"
            ) { "${it.getString(0)}|${it.getLong(1)}|${it.getLong(2)}|${it.getLong(3)}" }
        )
        assertEquals(
            setOf("日|0", "日|1"),
            driver.queryList("SELECT key, practice_type FROM fsrs_card WHERE practice_type < 10;") {
                "${it.getString(0)}|${it.getLong(1)}"
            }.toSet()
        )

        // The vocab card and its review moved from the dictionary ID to the new card ID
        val cardId = driver.queryLong(
            "SELECT id FROM vocab_deck_entry WHERE word_id = $WORD_ID AND kanji_reading = '御飯' AND kana_reading = 'ごはん';"
        )
        assertEquals(
            listOf("$cardId"),
            driver.queryList("SELECT key FROM fsrs_card WHERE practice_type = 10;") { it.getString(0)!! }
        )
        assertEquals(
            listOf("$cardId"),
            driver.queryList("SELECT key FROM review_history WHERE practice_type = 10;") { it.getString(0)!! }
        )
    }

    @Test
    fun realDatabaseUpgradesWithoutChangingTheOriginal() {
        val path = System.getenv(KD_TEST_DB_VARIABLE)
        if (path.isNullOrBlank()) {
            println("[$KD_TEST_DB_VARIABLE] not set, skipping the real-data migration check")
        }
        assumeTrue(!path.isNullOrBlank()) { "$KD_TEST_DB_VARIABLE is not set" }

        val source = File(path!!)
        assertTrue(source.isFile, "$KD_TEST_DB_VARIABLE points at a missing file: $path")
        val sourceHash = source.sha256()

        val copy = copyDatabaseToTemp(source)
        try {
            JdbcSqliteDriver("jdbc:sqlite:${copy.absolutePath}").use { driver ->
                val startVersion = driver.userVersion()
                assertTrue(startVersion in 1..currentVersion, "Unexpected version $startVersion")
                val before = RealDataSnapshot.takeFrom(driver)

                UserDataDatabase.Schema.migrate(
                    driver,
                    startVersion,
                    currentVersion,
                    *realMigrationHooks()
                )

                assertEquals(currentVersion, driver.userVersion())
                assertEquals(freshSchemaShape(), driver.schemaShape())

                val after = RealDataSnapshot.takeFrom(driver)
                assertEquals(before.reviewHistory, after.reviewHistory)
                println("[$KD_TEST_DB_VARIABLE] upgraded a copy from v$startVersion to v$currentVersion: ${after.summary()}")
            }
        } finally {
            copy.parentFile.deleteRecursively()
        }

        assertEquals(sourceHash, source.sha256(), "$KD_TEST_DB_VARIABLE file was modified")
    }

    /** What the real-data check compares before and after upgrading. */
    private class RealDataSnapshot(
        val reviewHistory: List<String>,
        val cardCount: Int,
    ) {
        fun summary() = "${reviewHistory.size} reviews, $cardCount cards"

        companion object {
            fun takeFrom(driver: SqlDriver) = RealDataSnapshot(
                reviewHistory = driver.queryList(
                    """
                    SELECT key, practice_type, timestamp, duration, grade, mistakes, deck_id
                    FROM review_history ORDER BY key, practice_type, timestamp;
                    """.trimIndent()
                ) { cursor -> (0..6).joinToString("|") { cursor.getString(it).orEmpty() } },
                cardCount = driver.queryLong("SELECT COUNT(*) FROM fsrs_card;").toInt()
            )
        }
    }

    private companion object {
        const val WORD_ID = 1000L
        const val KD_TEST_DB_VARIABLE = "KD_TEST_DB"
    }

}
