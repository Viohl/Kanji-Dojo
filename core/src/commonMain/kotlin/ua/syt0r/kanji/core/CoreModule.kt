package ua.syt0r.kanji.core

import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisContract
import ua.syt0r.kanji.core.japanese.analysis.TextLookupResolver
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTextAnalyzer
import kotlinx.serialization.json.Json
import org.koin.dsl.binds
import org.koin.dsl.module
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.analytics.PrintAnalyticsManager
import ua.syt0r.kanji.core.app_data.AppDataDatabaseProvider
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.backup.BackupManager
import ua.syt0r.kanji.core.notes.addNotesDefinitions
import ua.syt0r.kanji.core.backup.BackupRestoreCompletionNotifier
import ua.syt0r.kanji.core.backup.BackupRestoreEventsProvider
import ua.syt0r.kanji.core.backup.BackupRestoreObservable
import ua.syt0r.kanji.core.backup.DefaultBackupManager
import ua.syt0r.kanji.core.feedback.DefaultFeedbackManager
import ua.syt0r.kanji.core.feedback.DefaultFeedbackUserDataProvider
import ua.syt0r.kanji.core.feedback.FeedbackManager
import ua.syt0r.kanji.core.feedback.FeedbackUserDataProvider
import ua.syt0r.kanji.core.japanese.CharacterClassifier
import ua.syt0r.kanji.core.japanese.DefaultCharacterClassifier
import ua.syt0r.kanji.core.japanese.DefaultLookalikeKanjiSource
import ua.syt0r.kanji.core.japanese.LookalikeKanjiSource
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.sentences.applySentenceDefinitions
import ua.syt0r.kanji.core.srs.applySrsDefinitions
import ua.syt0r.kanji.core.sync.addSyncDefinitions
import ua.syt0r.kanji.core.theme_manager.ThemeManager
import ua.syt0r.kanji.core.time.DefaultTimeUtils
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.addUserDataDatabaseDefinitions
import ua.syt0r.kanji.core.user_data.preferences.BackupPropertiesHolder
import ua.syt0r.kanji.core.user_data.preferences.DataStorePreferencesManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultPreferencesBackupManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import ua.syt0r.kanji.core.kanji_parts.KanjiPartsSource
import ua.syt0r.kanji.core.user_data.preferences.PreferencesBackupManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.user_data.preferences.PreferencesManager
import ua.syt0r.kanji.core.user_data.preferences.UserPreferencesMigrationManager

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
val coreModule = module {

    applySrsDefinitions()
    applySentenceDefinitions()
    addNetworkClientsDefinitions()
    addSyncDefinitions()
    addAccountDefinitions()
    addUserDataDatabaseDefinitions()
    addNotesDefinitions()

    single<LookalikeKanjiSource> {
        DefaultLookalikeKanjiSource(
            appDataRepository = get(),
            reviewHistoryRepository = get(),
            knownGroupsText = { Res.readBytes("files/lookalike-kanji.txt").decodeToString() },
            shapesText = { Res.readBytes("files/lookalike-shapes.txt").decodeToString() }
        )
    }

    single {
        KanjiPartsSource(
            appDataRepository = get(),
            namesText = { Res.readBytes("files/component-names.txt").decodeToString() },
            soundsText = { Res.readBytes("files/component-sounds.txt").decodeToString() }
        )
    }

    single {
        ua.syt0r.kanji.core.pitch.PitchAccentDictionary(
            loadText = {
                ua.syt0r.kanji.core.pitch.gunzip(Res.readBytes("files/accents.txt.gz")).decodeToString()
            }
        )
    }

    single<AnalyticsManager> { PrintAnalyticsManager() }

    single<AppDataRepository> {
        val deferredDatabase = get<AppDataDatabaseProvider>().provideAsync()
        SqlDelightAppDataRepository(deferredDatabase)
    }

    factory<PreferencesBackupManager> {
        DefaultPreferencesBackupManager(
            preferencesManager = get(),
            backupPropertiesHolder = get(),
            timeUtils = get()
        )
    }

    single<UserPreferencesMigrationManager> {
        DefaultUserPreferencesMigrationManager(
            dataStore = get()
        )
    }

    single {
        DataStorePreferencesManager(
            dataStore = get(),
            migrationManager = get(),
            timeUtils = get()
        )
    } binds arrayOf(
        PreferencesManager::class,
        BackupPropertiesHolder::class
    )

    single<PreferencesContract.AppPreferences> { get<PreferencesManager>().appPreferences }

    single<PreferencesContract.PracticePreferences> { get<PreferencesManager>().practicePreferences }

    single { BackupRestoreObservable() } binds arrayOf(
        BackupRestoreCompletionNotifier::class,
        BackupRestoreEventsProvider::class
    )

    factory<BackupManager> {
        DefaultBackupManager(
            userDataDatabaseManager = get(),
            preferencesBackupManager = get(),
            archiveHandler = get(),
            restoreCompletionNotifier = get()
        )
    }

    factory<TimeUtils> { DefaultTimeUtils }

    single<ThemeManager> {
        ThemeManager(appPreferences = get())
    }

    single<CharacterClassifier> { DefaultCharacterClassifier(appDataRepository = get()) }

    single { JapaneseTextAnalyzer(tokenizer = get(), appDataRepository = get()) }

    factory {
        TextLookupResolver(
            appDataRepository = get(),
            maxTextLength = TextAnalysisContract.INPUT_LIMIT
        )
    }

    single<Json> { Json.Default }

    single<NetworkApi> {
        DefaultNetworkApi(
            networkClients = get(),
            json = Json { ignoreUnknownKeys = true }
        )
    }

    factory<FeedbackManager> {
        DefaultFeedbackManager(
            networkApi = get(),
            userDataProvider = get()
        )
    }

    factory<FeedbackUserDataProvider> {
        DefaultFeedbackUserDataProvider()
    }

    single {
        VocabCardResolver(
            vocabPracticeRepository = get(),
            appDataRepository = get()
        )
    }

}