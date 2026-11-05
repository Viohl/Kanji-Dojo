import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.user_data.database.DatabaseConnection
import ua.syt0r.kanji.core.user_data.database.DefaultUserDataDatabaseManager
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.sqldelight.SqlDelightVocabPracticeRepository
import ua.syt0r.kanji.core.user_data.database.use_case.UpdateLocalDataTimestampUseCase
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class VocabDeckDuplicatesTest {

    private val databaseFile = File.createTempFile("kd-dupes-test", ".sqlite")
        .apply { deleteOnExit() }

    private fun newDriver(): SqlDriver = JdbcSqliteDriver("jdbc:sqlite:${databaseFile.absolutePath}")

    private val repository: SqlDelightVocabPracticeRepository

    init {
        UserDataDatabase.Schema.create(newDriver())
        val manager = DefaultUserDataDatabaseManager(
            databasePlatformHandler = object : UserDataDatabaseContract.PlatformHandler {
                override suspend fun newConnection() =
                    newDriver().let { DatabaseConnection(it, UserDataDatabase(it)) }

                override fun getDatabaseAsFile(): PlatformFile = error("Not used")
                override suspend fun replaceDatabaseFile(content: ByteReadChannel) = error("Not used")
            },
            updateLocalDataTimestampUseCase = object : UpdateLocalDataTimestampUseCase {
                override suspend fun invoke() = Unit
            }
        )
        repository = SqlDelightVocabPracticeRepository(manager)
    }

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private fun word(kanji: String?, kana: String) = VocabCardData(kanji, kana, null, null)

    private fun deckId(title: String) = runBlocking {
        repository.getDecks().first { it.title == title }.id
    }

    @Test
    fun addingTheSameWordTwiceKeepsOneEntry() = runBlocking {
        repository.createDeck("a", listOf(word("御飯", "ごはん"), word("御飯", "ごはん")))
        val id = deckId("a")
        repository.addCard(id, word("御飯", "ごはん"))
        repository.addCard(id, word(null, "ごはん"))
        repository.addCard(id, word(null, "ごはん"))

        assertEquals(2, repository.getCardIdList(id).size)
    }

    @Test
    fun sameWordInDifferentDecksIsAllowed() = runBlocking {
        repository.createDeck("b1", listOf(word(null, "ね")))
        repository.createDeck("b2", listOf(word(null, "ね")))

        assertEquals(1, repository.getCardIdList(deckId("b1")).size)
        assertEquals(1, repository.getCardIdList(deckId("b2")).size)
    }

    @Test
    fun mergingDecksDropsWordsThatWereInBoth() = runBlocking {
        repository.createDeck("c1", listOf(word("橋", "はし"), word(null, "ね")))
        repository.createDeck("c2", listOf(word("橋", "はし"), word(null, "もっと")))
        repository.mergeDecks("merged", listOf(deckId("c1"), deckId("c2")))

        assertEquals(3, repository.getCardIdList(deckId("merged")).size)
    }

}
