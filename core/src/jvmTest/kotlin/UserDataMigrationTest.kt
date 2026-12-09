import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.app_data.data.DetailedVocabReading
import ua.syt0r.kanji.core.app_data.data.DetailedVocabSense
import ua.syt0r.kanji.core.srs.fsrs.DefaultFsrsScheduler
import ua.syt0r.kanji.core.srs.fsrs.Fsrs5
import ua.syt0r.kanji.core.srs.fsrs.FsrsReviewRating
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
                // The hook after version 10 needs the real dictionary, which tests don't have
                val message = "$KD_TEST_DB_VARIABLE is v$startVersion, and this check supports " +
                        "v$OLDEST_REAL_DATA_VERSION or later"
                if (startVersion < OLDEST_REAL_DATA_VERSION) println("[$KD_TEST_DB_VARIABLE] $message")
                assumeTrue(startVersion >= OLDEST_REAL_DATA_VERSION) { message }

                val before = RealDataSnapshot.takeFrom(driver)

                // A database older than v14 has no answer log yet, so give the rebuild some rows,
                // from its own reviews, on the copy
                var seededAnswers = emptyList<String>()
                val seedAnswers = AfterVersion(13) {
                    it.execAll(
                        """
                        INSERT INTO review_answer(timestamp, key, practice_type, tested_part, chosen_answer, correct_answer, answer_ms)
                        SELECT timestamp, key, practice_type, 'part', 'chosen', 'correct', duration
                        FROM review_history ORDER BY timestamp DESC LIMIT 200;
                        """
                    )
                    seededAnswers = RealDataSnapshot.takeFrom(it).reviewAnswers
                }

                UserDataDatabase.Schema.migrate(
                    driver,
                    startVersion,
                    currentVersion,
                    seedAnswers,
                    *realMigrationHooks()
                )

                assertEquals(currentVersion, driver.userVersion())
                assertEquals(freshSchemaShape(), driver.schemaShape())

                val after = RealDataSnapshot.takeFrom(driver)
                assertEquals(before.reviewHistory, after.reviewHistory)
                assertEquals(before.cardsWithoutLapses, after.cardsWithoutLapses)
                assertEquals(before.reviewAnswers + seededAnswers, after.reviewAnswers)
                driver.assertFlagTableRoundTrips()
                // Only rows that came through the rebuild: later ones can be any part, typed or not
                if (startVersion < ANSWER_PARTS_VERSION) driver.assertAnswersArePickedFirstParts()
                driver.assertNoMoreLapsesThanAgains()
                // Only straight after the recount: later lapses come from the card's stored status,
                // which a replay can't always reproduce for cards with incomplete early history
                if (startVersion < RECOUNT_VERSION) driver.assertLapsesMatchReplay()
                // Every review from before mixed review counts as an ordinary one
                if (startVersion < SESSION_KIND_VERSION) {
                    assertEquals(0, driver.queryLong("SELECT COUNT(*) FROM review_history WHERE session_kind != 'single';"))
                }
                println(
                    "[$KD_TEST_DB_VARIABLE] upgraded a copy from v$startVersion to v$currentVersion: " +
                            "${after.reviewHistory.size} reviews, ${after.cardsWithoutLapses.size} cards, " +
                            "${after.reviewAnswers.size} logged answers (${seededAnswers.size} seeded), " +
                            "lapses ${before.totalLapses} -> ${after.totalLapses}"
                )
            }
        } finally {
            copy.parentFile.deleteRecursively()
        }

        assertEquals(sourceHash, source.sha256(), "$KD_TEST_DB_VARIABLE file was modified")
    }

    @Test
    fun recountReplaysHistoryAndChangesOnlyLapses() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        driver.execAll(
            "DROP TABLE item_flag;",
            "DROP TABLE claude_note_seen;",
            "DROP TABLE suspended_sentence;",
            "ALTER TABLE review_history DROP COLUMN session_kind;",
            "PRAGMA user_version = 13;"
        )

        // Inflated lapses, as the old scheduler left them; grades are 1 Again .. 4 Easy
        driver.insertCard("twoLapses", 0, lapses = 9)
        driver.insertHistory("twoLapses", 0, 1, 3, 1, 2, 3, 3, 1)
        driver.insertCard("easyThenAgain", 1, lapses = 9)
        driver.insertHistory("easyThenAgain", 1, 4, 1)
        driver.insertCard("neverInReview", 10, lapses = 9)
        driver.insertHistory("neverInReview", 10, 1, 1, 2, 1)
        driver.insertCard("noHistory", 11, lapses = 9)
        driver.insertCard("twoLapses", 12, lapses = 9) // Same key, its own history
        driver.insertHistory("twoLapses", 12, 3, 3)
        driver.insertHistory("historyWithoutCard", 0, 1, 3, 1)

        // Inserted newest first: the replay must order by timestamp, not by row
        driver.insertCard("outOfOrder", 0, lapses = 9)
        listOf(3000L to 1, 1000L to 4, 2000L to 3).forEach { (timestamp, grade) ->
            driver.insertReview("outOfOrder", 0, timestamp, grade)
        }

        val before = RealDataSnapshot.takeFrom(driver)
        UserDataDatabase.Schema.migrate(driver, 13, currentVersion, *realMigrationHooks())

        assertEquals(
            mapOf(
                "twoLapses|0" to 2L,
                "easyThenAgain|1" to 1L,
                "neverInReview|10" to 0L,
                "noHistory|11" to 0L,
                "twoLapses|12" to 0L,
                "outOfOrder|0" to 1L
            ),
            driver.queryList("SELECT key, practice_type, lapses FROM fsrs_card;") {
                "${it.getString(0)}|${it.getLong(1)}" to it.getLong(2)!!
            }.toMap()
        )

        val after = RealDataSnapshot.takeFrom(driver)
        assertEquals(before.cardsWithoutLapses, after.cardsWithoutLapses)
        assertEquals(before.reviewHistory, after.reviewHistory)
        driver.assertNoMoreLapsesThanAgains()
        driver.assertLapsesMatchReplay()
    }

    @Test
    fun answerLogRebuildKeepsRowsAndAllowsSeveralParts() {
        val driver = createV1Database()
        UserDataDatabase.Schema.migrate(driver, 1, 14, *seedCallbacks, *realMigrationHooks(detailedWords))
        assertEquals(14, driver.userVersion())
        driver.execAll(
            """
            INSERT INTO review_answer(timestamp, key, practice_type, tested_part, chosen_answer, correct_answer, answer_ms)
            VALUES (1000, '12', 11, '問', 'もう', 'もん', 1500), (2000, '12', 11, NULL, NULL, NULL, NULL);
            """
        )

        UserDataDatabase.Schema.migrate(driver, 14, currentVersion)

        assertEquals(
            listOf("1000|12|11|問|もう|もん|1500|0|pick", "2000|12|11|||||0|pick"),
            driver.queryList("SELECT * FROM review_answer ORDER BY timestamp;") { cursor ->
                (0..8).joinToString("|") { cursor.getString(it).orEmpty() }
            }
        )

        // Several parts of one review now fit, and the primary key still catches a repeat
        driver.execAll(
            """
            INSERT INTO review_answer(timestamp, key, practice_type, part_index, answer_mode)
            VALUES (1000, '12', 11, 1, 'typed');
            """
        )
        assertEquals(3, driver.queryLong("SELECT COUNT(*) FROM review_answer;"))
        assertFailsWith<Exception> {
            driver.execAll(
                "INSERT INTO review_answer(timestamp, key, practice_type, part_index) VALUES (1000, '12', 11, 1);"
            )
        }
    }

    @Test
    fun flagTableIsAddedAndKeepsOtherData() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        driver.execAll(
            "DROP TABLE item_flag;",
            "DROP TABLE claude_note_seen;",
            "DROP TABLE suspended_sentence;",
            "ALTER TABLE review_answer DROP COLUMN narrowed;",
            "ALTER TABLE review_history DROP COLUMN session_kind;",
            "PRAGMA user_version = 15;",
            "INSERT INTO letter_deck(name, position) VALUES ('deck', 0);"
        )
        driver.insertCard("日", 0, lapses = 1)
        driver.insertReview("日", 0, 1000, 3)

        UserDataDatabase.Schema.migrate(driver, 15, currentVersion, *realMigrationHooks())

        assertEquals(currentVersion, driver.userVersion())
        assertEquals(freshSchemaShape(), driver.schemaShape())
        assertEquals(1, driver.queryLong("SELECT COUNT(*) FROM letter_deck;"))
        assertEquals(1, driver.queryLong("SELECT COUNT(*) FROM fsrs_card;"))
        assertEquals(1, driver.queryLong("SELECT COUNT(*) FROM review_history;"))
        driver.assertFlagTableRoundTrips()
    }

    @Test
    fun suspendedSentenceTableIsAddedByTheStepFrom16() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        driver.execAll(
            "DROP TABLE suspended_sentence;",
            "ALTER TABLE review_answer DROP COLUMN narrowed;",
            "ALTER TABLE review_history DROP COLUMN session_kind;",
            "PRAGMA user_version = 16;"
        )
        driver.insertCard("日", 0, lapses = 1)

        UserDataDatabase.Schema.migrate(driver, 16, currentVersion, *realMigrationHooks())

        assertEquals(currentVersion, driver.userVersion())
        assertEquals(freshSchemaShape(), driver.schemaShape())
        assertEquals(1, driver.queryLong("SELECT COUNT(*) FROM fsrs_card;"))
        val queries = UserDataDatabase(driver).userDataQueries
        queries.suspendSentence(123, 5)
        queries.suspendSentence(456, 9)
        assertEquals(listOf(456L, 123L), queries.getSuspendedSentences().executeAsList().map { it.tatoeba_id })
        queries.restoreSentence(456)
        assertEquals(listOf(123L), queries.getSuspendedSentences().executeAsList().map { it.tatoeba_id })
    }

    /** A new table, empty after any upgrade, whose queries work on the upgraded schema. */
    private fun SqlDriver.assertFlagTableRoundTrips() {
        assertEquals(0, queryLong("SELECT COUNT(*) FROM item_flag;"))
        val queries = UserDataDatabase(this).userDataQueries
        queries.insertItemFlag("id-1", "word", "1169870", 11, "why?", 5)
        queries.resolveItemFlag(resolvedAt = 6, reply = "because", id = "id-1")
        queries.insertItemFlag("id-2", "word", "1169870", null, null, 7)
        assertEquals(listOf("id-2"), queries.getOpenItemFlags().executeAsList().map { it.id })
        assertEquals(
            listOf("id-2", "id-1"),
            queries.getItemFlags("word", "1169870").executeAsList().map { it.id }
        )
        assertEquals(
            "because",
            queries.getItemFlags("word", "1169870").executeAsList().last().reply
        )
        queries.deleteItemFlag("id-1") // Only an open flag can be removed
        queries.deleteItemFlag("id-2")
        assertEquals(listOf("id-1"), queries.getAllItemFlags().executeAsList().map { it.id })
        execAll("DELETE FROM item_flag;")

        assertEquals(0, queryLong("SELECT COUNT(*) FROM claude_note_seen;"))
        queries.upsertClaudeNoteSeen("letter", "味", "abc")
        queries.upsertClaudeNoteSeen("letter", "味", "def")
        assertEquals(listOf("def"), queries.getClaudeNotesSeen().executeAsList().map { it.text_hash })
        execAll("DELETE FROM claude_note_seen;")
    }

    private fun SqlDriver.assertAnswersArePickedFirstParts() {
        assertEquals(
            0,
            queryLong("SELECT COUNT(*) FROM review_answer WHERE part_index != 0 OR answer_mode != 'pick';")
        )
    }

    private fun SqlDriver.insertCard(key: String, practiceType: Long, lapses: Long) = execAll(
        """
        INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
        VALUES ('$key', $practiceType, 2, 12.5, 4.25, $lapses, 6, 123456, 86400000);
        """
    )

    private fun SqlDriver.insertHistory(key: String, practiceType: Long, vararg grades: Int) {
        grades.forEachIndexed { index, grade ->
            insertReview(key, practiceType, 1000L * (index + 1), grade)
        }
    }

    private fun SqlDriver.insertReview(key: String, practiceType: Long, timestamp: Long, grade: Int) = execAll(
        """
        INSERT INTO review_history(key, practice_type, timestamp, duration, grade, mistakes, deck_id)
        VALUES ('$key', $practiceType, $timestamp, 1000, $grade, 0, 1);
        """
    )

    private fun SqlDriver.reviewsByCard(): Map<Pair<String, Long>, List<Pair<Long, Int>>> = queryList(
        "SELECT key, practice_type, timestamp, grade FROM review_history ORDER BY timestamp;"
    ) {
        Triple(it.getString(0)!! to it.getLong(1)!!, it.getLong(2)!!, it.getLong(3)!!.toInt())
    }.groupBy({ it.first }, { it.second to it.third })

    private fun SqlDriver.cardLapses(): List<Pair<Pair<String, Long>, Int>> = queryList(
        "SELECT key, practice_type, lapses FROM fsrs_card;"
    ) { (it.getString(0)!! to it.getLong(1)!!) to it.getLong(2)!!.toInt() }

    private fun SqlDriver.assertNoMoreLapsesThanAgains() {
        val reviews = reviewsByCard()
        cardLapses().forEach { (card, lapses) ->
            val agains = reviews[card].orEmpty()
                .count { (_, grade) -> grade == FsrsReviewRating.Again.grade }
            assertTrue(lapses <= agains, "$card has $lapses lapses but $agains Again grades")
        }
    }

    /** Checks the hook's status machine against the app's real scheduler. */
    private fun SqlDriver.assertLapsesMatchReplay() {
        val reviews = reviewsByCard()
        val scheduler = DefaultFsrsScheduler(Fsrs5())
        cardLapses().forEach { (card, lapses) ->
            val replayed = reviews[card].orEmpty().fold(scheduler.newCard()) { fsrsCard, (timestamp, grade) ->
                val answers = scheduler.schedule(fsrsCard, Instant.fromEpochMilliseconds(timestamp))
                when (grade) {
                    FsrsReviewRating.Again.grade -> answers.again
                    FsrsReviewRating.Hard.grade -> answers.hard
                    FsrsReviewRating.Good.grade -> answers.good
                    else -> answers.easy
                }
            }
            assertEquals(replayed.lapses, lapses, "Lapses of $card differ from the scheduler's replay")
        }
    }

    /** What the real-data check compares before and after upgrading. */
    private class RealDataSnapshot(
        val reviewHistory: List<String>,
        val cardsWithoutLapses: List<String>,
        val reviewAnswers: List<String>,
        val totalLapses: Long,
    ) {
        companion object {
            fun takeFrom(driver: SqlDriver) = RealDataSnapshot(
                reviewHistory = driver.queryList(
                    """
                    SELECT key, practice_type, timestamp, duration, grade, mistakes, deck_id
                    FROM review_history ORDER BY key, practice_type, timestamp;
                    """.trimIndent()
                ) { cursor -> (0..6).joinToString("|") { cursor.getString(it).orEmpty() } },
                cardsWithoutLapses = driver.queryList(
                    """
                    SELECT key, practice_type, status, repeats, last_review, interval, stability, difficulty
                    FROM fsrs_card ORDER BY key, practice_type;
                    """.trimIndent()
                ) { cursor ->
                    (0..5).joinToString("|") { cursor.getString(it).orEmpty() } +
                            "|${cursor.getDouble(6)}|${cursor.getDouble(7)}"
                },
                // Empty before the upgrade that adds the table
                reviewAnswers = if (driver.hasTable("review_answer")) {
                    driver.queryList("SELECT * FROM review_answer ORDER BY timestamp, key, practice_type;") { cursor ->
                        (0..6).joinToString("|") { cursor.getString(it).orEmpty() }
                    }
                } else {
                    emptyList()
                },
                totalLapses = driver.queryLong("SELECT IFNULL(SUM(lapses), 0) FROM fsrs_card;")
            )
        }
    }

    private companion object {
        const val WORD_ID = 1000L
        const val OLDEST_REAL_DATA_VERSION = 11L
        const val RECOUNT_VERSION = 14L
        const val ANSWER_PARTS_VERSION = 15L
        const val SESSION_KIND_VERSION = 19L
        const val KD_TEST_DB_VARIABLE = "KD_TEST_DB"
    }

    @Test
    fun narrowedColumnIsAddedByTheStepFrom17AndOlderRowsAreZero() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        driver.execAll(
            "ALTER TABLE review_answer DROP COLUMN narrowed;",
            "ALTER TABLE review_history DROP COLUMN session_kind;",
            "PRAGMA user_version = 17;",
            """
            INSERT INTO review_answer(timestamp, key, practice_type, tested_part, chosen_answer, correct_answer, answer_ms, part_index, answer_mode)
            VALUES (1000, '12', 11, '問', 'もう', 'もん', 1500, 0, 'pick'), (1000, '12', 11, '質', 'しつ', 'しつ', 900, 1, 'typed');
            """
        )

        UserDataDatabase.Schema.migrate(driver, 17, currentVersion, *realMigrationHooks())

        assertEquals(currentVersion, driver.userVersion())
        assertEquals(freshSchemaShape(), driver.schemaShape())
        assertEquals(
            listOf("0|問|0", "1|質|0"),
            driver.queryList("SELECT part_index, tested_part, narrowed FROM review_answer ORDER BY part_index;") {
                "${it.getLong(0)}|${it.getString(1)}|${it.getLong(2)}"
            }
        )

        // New rows record it
        UserDataDatabase(driver).userDataQueries.upsertReviewAnswer(2000, "12", 11, "問", "もん", "もん", 700, 0, "pick", 1)
        assertEquals(1, driver.queryLong("SELECT narrowed FROM review_answer WHERE timestamp = 2000;"))
    }

    @Test
    fun sessionKindIsAddedByTheStepFrom18AndOlderReviewsAreSingle() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        driver.execAll(
            "ALTER TABLE review_history DROP COLUMN session_kind;",
            "PRAGMA user_version = 18;"
        )
        driver.insertReview("日", 0, 1000, 3)
        driver.insertReview("12", 11, 2000, 1)

        UserDataDatabase.Schema.migrate(driver, 18, currentVersion, *realMigrationHooks())

        assertEquals(19, currentVersion)
        assertEquals(19, driver.userVersion())
        assertEquals(freshSchemaShape(), driver.schemaShape())
        assertEquals(
            listOf("日|0|1000|3|single", "12|11|2000|1|single"),
            driver.queryList(
                "SELECT key, practice_type, timestamp, grade, session_kind FROM review_history ORDER BY timestamp;"
            ) { "${it.getString(0)}|${it.getLong(1)}|${it.getLong(2)}|${it.getLong(3)}|${it.getString(4)}" }
        )

        // New rows record it
        UserDataDatabase(driver).userDataQueries.upsertReview("月", 1, 3000, 1500, 3, 0, 1, "mixed")
        assertEquals(
            "mixed",
            driver.queryList("SELECT session_kind FROM review_history WHERE timestamp = 3000;") { it.getString(0)!! }.single()
        )
    }

}
