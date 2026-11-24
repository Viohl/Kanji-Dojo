import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.preferences.DataStorePreferencesManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultPreferencesBackupManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesCardTypefaceMode
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** "Vary the typeface on cards" going from on/off to three choices, on upgrade and on restore. */
class CardTypefacePreferenceTest {

    private val directory: File = Files.createTempDirectory("kd-prefs-test").toFile()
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

    private fun openDataStore(name: String): DataStore<Preferences> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }
        return PreferenceDataStoreFactory.create(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            scope = scope,
            produceFile = { File(directory, "$name.preferences_pb") }
        )
    }

    private fun manager(dataStore: DataStore<Preferences>) = DataStorePreferencesManager(
        dataStore = dataStore,
        timeUtils = timeUtils,
        migrationManager = DefaultUserPreferencesMigrationManager(dataStore)
    )

    private val legacyKey = booleanPreferencesKey("vary_card_typeface")

    /** Writes the old boolean into a store, then reopens it the way an upgraded app would. */
    private fun upgradedFrom(legacyValue: Boolean?): DataStorePreferencesManager = runBlocking {
        val name = "upgrade-$legacyValue"
        val old = openDataStore("$name-old")
        old.edit {
            if (legacyValue != null) it[legacyKey] = legacyValue
            it[booleanPreferencesKey("shuffle")] = false
        }
        // Another file with the same contents, as only one store may have a file open
        File(directory, "$name-old.preferences_pb").copyTo(File(directory, "$name.preferences_pb"))
        manager(openDataStore(name))
    }

    @Test
    fun upgradeTurnsOnIntoEveryCard(): Unit = runBlocking {
        val manager = upgradedFrom(true)
        assertEquals(PreferencesCardTypefaceMode.EveryCard, manager.practicePreferences.cardTypefaceMode.get())
    }

    @Test
    fun upgradeKeepsOffAsOff(): Unit = runBlocking {
        assertEquals(PreferencesCardTypefaceMode.Off, upgradedFrom(false).practicePreferences.cardTypefaceMode.get())
        assertEquals(PreferencesCardTypefaceMode.Off, upgradedFrom(null).practicePreferences.cardTypefaceMode.get())
    }

    @Test
    fun backupCarriesTheNewValueAndNotTheOldKey(): Unit = runBlocking {
        val source = manager(openDataStore("source"))
        source.practicePreferences.cardTypefaceMode.set(PreferencesCardTypefaceMode.MoreAsILearn)
        val exported = DefaultPreferencesBackupManager(source, source, timeUtils).exportPreferences()
        assertEquals(JsonPrimitive("MoreAsILearn"), exported["card_typeface_mode"])
        assertNull(exported["vary_card_typeface"])

        val targetStore = openDataStore("target")
        val target = manager(targetStore)
        DefaultPreferencesBackupManager(target, target, timeUtils).importPreferences(exported)
        assertEquals(PreferencesCardTypefaceMode.MoreAsILearn, target.practicePreferences.cardTypefaceMode.get())
    }

    @Test
    fun restoringAnOldBackupTurnsItsBooleanIntoAMode(): Unit = runBlocking {
        val store = openDataStore("old-backup")
        val manager = manager(store)
        manager.practicePreferences.cardTypefaceMode.set(PreferencesCardTypefaceMode.MoreAsILearn)
        val backupManager = DefaultPreferencesBackupManager(manager, manager, timeUtils)

        backupManager.importPreferences(JsonObject(mapOf("vary_card_typeface" to JsonPrimitive(true))))
        assertEquals(PreferencesCardTypefaceMode.EveryCard, manager.practicePreferences.cardTypefaceMode.get())
        assertFalse(store.data.first().contains(legacyKey))

        backupManager.importPreferences(JsonObject(mapOf("vary_card_typeface" to JsonPrimitive(false))))
        assertEquals(PreferencesCardTypefaceMode.Off, manager.practicePreferences.cardTypefaceMode.get())
        assertFalse(store.data.first().contains(legacyKey))
    }

}
