import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

class ItemNoteMigrationTest {

    private fun JdbcSqliteDriver.userVersion(): Long = executeQuery(
        identifier = null,
        sql = "PRAGMA user_version;",
        mapper = { cursor -> app.cash.sqldelight.db.QueryResult.Value(if (cursor.next().value) cursor.getLong(0)!! else 0L) },
        parameters = 0
    ).value

    private fun UserDataDatabase.roundTripNote() {
        userDataQueries.upsertItemNote("letter", "味", "me", "mine", 1)
        userDataQueries.upsertItemNote("letter", "味", "claude", "claude's", 2)
        userDataQueries.upsertItemNote("letter", "味", "me", "mine v2", 3)
        val notes = userDataQueries.getItemNotes("letter", "味").executeAsList()
        assertEquals(setOf("mine v2", "claude's"), notes.map { it.text }.toSet())
        userDataQueries.deleteItemNotesByAuthor("claude")
        assertEquals(listOf("mine v2"), userDataQueries.getItemNotesByAuthor("me").executeAsList().map { it.text })
        assertEquals(emptyList(), userDataQueries.getItemNotesByAuthor("claude").executeAsList())
    }

    @Test
    fun freshInstallHasNotesTable() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        UserDataDatabase.Schema.create(driver)
        UserDataDatabase(driver).roundTripNote()
    }

    @Test
    fun upgradeFrom12AddsNotesTableAndKeepsData() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        // Build a version 12 database: the current schema without the tables added since
        UserDataDatabase.Schema.create(driver)
        driver.execute(null, "DROP TABLE item_note;", 0)
        driver.execute(null, "DROP TABLE item_flag;", 0)
        driver.execute(null, "DROP TABLE suspended_sentence;", 0)
        driver.execute(null, "DROP TABLE claude_note_seen;", 0)
        driver.execute(null, "ALTER TABLE review_history DROP COLUMN session_kind;", 0)
        driver.execute(null, "PRAGMA user_version = 12;", 0)
        driver.execute(null, "INSERT INTO letter_deck(name, position) VALUES ('deck', 0);", 0)

        UserDataDatabase.Schema.migrate(driver, 12, UserDataDatabase.Schema.version)

        assertEquals(UserDataDatabase.Schema.version, driver.userVersion())
        val database = UserDataDatabase(driver)
        assertEquals(listOf("deck"), database.userDataQueries.getAllLetterDecks().executeAsList().map { it.name })
        database.roundTripNote()
    }

}
