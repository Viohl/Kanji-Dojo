import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.dsl.module
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.DetailedJapaneseWord
import ua.syt0r.kanji.core.logger.LoggerConfiguration
import ua.syt0r.kanji.core.user_data.database.DatabaseMigrationState
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.migration.UserDataDatabaseMigrationProvider
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * The schema before `1.sqm`, the oldest one the migrations can start from. It isn't in the
 * migrations folder, so it is taken from `Practice.sq` in the commit that added `1.sqm` (7a49e9e0)
 * minus what `1.sqm` adds. It lives here because `*.sql` files are git-ignored.
 */
val V1_SCHEMA = listOf(
    """
    CREATE TABLE IF NOT EXISTS practice (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        name TEXT NOT NULL
    );
    """,
    """
    CREATE TABLE IF NOT EXISTS practice_entry (
        character TEXT NOT NULL,
        practice_id INTEGER NOT NULL,
        PRIMARY KEY(character, practice_id),
        FOREIGN KEY(practice_id) REFERENCES practice(id) ON UPDATE NO ACTION ON DELETE CASCADE
    );
    """,
    """
    CREATE TABLE IF NOT EXISTS writing_review (
        character TEXT NOT NULL,
        practice_id INTEGER NOT NULL,
        timestamp INTEGER NOT NULL,
        mistakes INTEGER NOT NULL,
        PRIMARY KEY(character, practice_id, timestamp, mistakes),
        FOREIGN KEY(practice_id) REFERENCES practice(id) ON UPDATE NO ACTION ON DELETE CASCADE
    );
    """
)

/**
 * Columns where a migrated database legitimately differs from a fresh install. `10.sqm` recreated
 * `vocab_deck_entry` with a nullable `kana_reading`, while `UserData.sq` declares it `NOT NULL`.
 * The app always writes a value, so this is harmless and is left alone on existing data.
 */
private val KNOWN_NULLABILITY_DRIFT = setOf("vocab_deck_entry.kana_reading")

data class ColumnShape(
    val name: String,
    val type: String,
    val notNull: Boolean,
    val default: String?,
    val primaryKeyPosition: Long
)

data class TableShape(
    val columns: List<ColumnShape>,
    val foreignKeys: Set<String>,
    val indexes: Set<String>
)

fun SqlDriver.execAll(vararg statements: String) {
    statements.forEach { execute(null, it.trimIndent(), 0) }
}

fun <T> SqlDriver.queryList(sql: String, row: (app.cash.sqldelight.db.SqlCursor) -> T): List<T> =
    executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            val rows = mutableListOf<T>()
            while (cursor.next().value) rows.add(row(cursor))
            QueryResult.Value(rows.toList())
        },
        parameters = 0
    ).value

fun SqlDriver.queryLong(sql: String): Long = queryList(sql) { it.getLong(0)!! }.single()

fun SqlDriver.hasTable(name: String): Boolean =
    queryLong("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = '$name';") > 0

fun SqlDriver.userVersion(): Long = queryLong("PRAGMA user_version;")

/** The structure of every app table, ignoring how the `CREATE TABLE` text happens to be written. */
fun SqlDriver.schemaShape(): Map<String, TableShape> {
    val tables = queryList(
        """
        SELECT name FROM sqlite_master
        WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata'
        """.trimIndent()
    ) { it.getString(0)!! }

    return tables.associateWith { table ->
        TableShape(
            columns = queryList(
                """SELECT name, type, "notnull", dflt_value, pk FROM pragma_table_info('$table')"""
            ) {
                val name = it.getString(0)!!
                ColumnShape(
                    name = name,
                    type = it.getString(1)!!,
                    notNull = it.getLong(2) == 1L && "$table.$name" !in KNOWN_NULLABILITY_DRIFT,
                    default = it.getString(3),
                    primaryKeyPosition = it.getLong(4)!!
                )
            },
            foreignKeys = queryList(
                """SELECT "table", "from", "to", on_update, on_delete FROM pragma_foreign_key_list('$table')"""
            ) { cursor -> (0..4).joinToString("|") { cursor.getString(it).orEmpty() } }.toSet(),
            indexes = queryList(
                """
                SELECT sql FROM sqlite_master
                WHERE type = 'index' AND tbl_name = '$table' AND sql IS NOT NULL
                """.trimIndent()
            ) { it.getString(0)!! }.toSet()
        )
    }
}

fun freshSchemaShape(): Map<String, TableShape> {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    UserDataDatabase.Schema.create(driver)
    return driver.schemaShape().also { driver.close() }
}

/** `Logger` resolves its output through Koin, which the app starts but tests don't. */
fun ensureTestKoinStarted() {
    if (GlobalContext.getOrNull() != null) return
    startKoin {
        modules(
            module {
                single { LoggerConfiguration(isEnabled = false) }
            }
        )
    }
}

/** The real hooks from [UserDataDatabaseMigrationProvider], with the app's services faked. */
fun realMigrationHooks(
    detailedWords: Map<Long, DetailedJapaneseWord> = emptyMap()
): Array<AfterVersion> = UserDataDatabaseMigrationProvider(
    preferences = object : DataStore<Preferences> {
        override val data: Flow<Preferences> = flowOf(emptyPreferences())
        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences = error("Migrations must not write preferences")
    },
    appDataRepository = fakeAppDataRepository(detailedWords),
    observable = object : UserDataDatabaseContract.MigrationObservable {
        private val _state = MutableStateFlow<DatabaseMigrationState>(DatabaseMigrationState.Idle)
        override val state: StateFlow<DatabaseMigrationState> = _state
        override fun updateState(updatedState: DatabaseMigrationState) {
            _state.value = updatedState
        }
    }
).invoke()

private fun fakeAppDataRepository(words: Map<Long, DetailedJapaneseWord>): AppDataRepository {
    return Proxy.newProxyInstance(
        AppDataRepository::class.java.classLoader,
        arrayOf(AppDataRepository::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getDetailedWord" -> words[args[0] as Long]
            else -> error("Migrations shouldn't call AppDataRepository.${method.name}")
        }
    } as AppDataRepository
}

fun File.sha256(): String = MessageDigest.getInstance("SHA-256")
    .digest(readBytes())
    .joinToString("") { "%02x".format(it) }

/**
 * Copies the database file, or the database inside a backup zip, into a new temporary directory.
 * The source is only ever read.
 */
fun copyDatabaseToTemp(source: File): File {
    val directory = Files.createTempDirectory("kd-migration-test").toFile()
    val target = File(directory, "user_data.sqlite")
    if (source.name.endsWith(".zip", ignoreCase = true)) {
        ZipFile(source).use { zip ->
            val entry = zip.entries().asSequence()
                .firstOrNull { !it.isDirectory && !it.name.endsWith(".json") }
                ?: error("No database in backup $source")
            zip.getInputStream(entry).use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
        }
    } else {
        source.copyTo(target)
        // A file taken from a live install can have recent writes still in its write-ahead log
        File(source.path + "-wal").takeIf { it.isFile }
            ?.copyTo(File(target.path + "-wal"))
    }
    return target
}
