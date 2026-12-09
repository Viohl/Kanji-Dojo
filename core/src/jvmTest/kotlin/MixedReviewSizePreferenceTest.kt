import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.JsonPrimitive
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.mixed_review.toMixedReviewModes
import ua.syt0r.kanji.core.user_data.preferences.DataStorePreferencesManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultPreferencesBackupManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesMixedReviewSize
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Mixed review size": 20 unless set, and carried by preference backups. */
class MixedReviewSizePreferenceTest {

    private val directory: File = Files.createTempDirectory("kd-mixed-size-test").toFile()
    private val scopes = mutableListOf<CoroutineScope>()

    private val timeUtils = object : TimeUtils {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_800_000_000_000)
        override fun getCurrentTime(): LocalDateTime = error("Not used")
    }

    @AfterTest
    fun tearDown() {
        scopes.forEach { it.cancel() }
        directory.deleteRecursively()
    }

    private fun manager(name: String): DataStorePreferencesManager {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            scope = scope,
            produceFile = { File(directory, "$name.preferences_pb") }
        )
        return DataStorePreferencesManager(
            dataStore = dataStore,
            timeUtils = timeUtils,
            migrationManager = DefaultUserPreferencesMigrationManager(dataStore)
        )
    }

    @Test
    fun defaultIsTwenty(): Unit = runBlocking {
        val size = manager("fresh").practicePreferences.mixedReviewSize.get()
        assertEquals(PreferencesMixedReviewSize.Twenty, size)
        assertEquals(20, size.size)
    }

    @Test
    fun backupCarriesTheSize(): Unit = runBlocking {
        val source = manager("source")
        source.practicePreferences.mixedReviewSize.set(PreferencesMixedReviewSize.Fifty)
        val exported = DefaultPreferencesBackupManager(source, source, timeUtils).exportPreferences()
        assertEquals(JsonPrimitive("Fifty"), exported["mixed_review_size"])

        val target = manager("target")
        DefaultPreferencesBackupManager(target, target, timeUtils).importPreferences(exported)
        assertEquals(PreferencesMixedReviewSize.Fifty, target.practicePreferences.mixedReviewSize.get())
    }

    @Test
    fun typesDefaultToAllFiveAndAreWrittenAndRead(): Unit = runBlocking {
        val prefs = manager("types").practicePreferences
        assertEquals(MixedReviewMode.entries.toSet(), prefs.mixedReviewTypes.get().toMixedReviewModes())

        prefs.mixedReviewTypes.set(setOf("KanjiRead", "WordWrite"))
        assertEquals(
            setOf(MixedReviewMode.KanjiRead, MixedReviewMode.WordWrite),
            prefs.mixedReviewTypes.get().toMixedReviewModes()
        )
    }

    @Test
    fun backupCarriesTheTypes(): Unit = runBlocking {
        val source = manager("types-source")
        source.practicePreferences.mixedReviewTypes.set(setOf("WordFlashcard"))
        val exported = DefaultPreferencesBackupManager(source, source, timeUtils).exportPreferences()
        assertEquals(true, exported.containsKey("mixed_review_types"))

        val target = manager("types-target")
        DefaultPreferencesBackupManager(target, target, timeUtils).importPreferences(exported)
        assertEquals(
            setOf(MixedReviewMode.WordFlashcard),
            target.practicePreferences.mixedReviewTypes.get().toMixedReviewModes()
        )
    }

}
