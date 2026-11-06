package ua.syt0r.kanji.core.notes

import ua.syt0r.kanji.core.app_data.AppDataRepository
import org.koin.core.module.Module
import ua.syt0r.kanji.core.claude_sets.ClaudeSetsManager
import ua.syt0r.kanji.core.claude_sets.DefaultClaudeSetsManager
import ua.syt0r.kanji.core.flags.DefaultItemFlagManager
import ua.syt0r.kanji.core.flags.ItemFlagManager
import ua.syt0r.kanji.core.folder_sync.DailyFolderBackup
import ua.syt0r.kanji.core.folder_sync.DefaultDailyFolderBackup
import ua.syt0r.kanji.core.folder_sync.DefaultPracticeSessionExporter
import ua.syt0r.kanji.core.folder_sync.PracticeSessionExporter
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.widget.DueSummaryProvider
import ua.syt0r.kanji.core.widget.WidgetAwareSessionRecorder
import ua.syt0r.kanji.core.widget.WidgetRefresher
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** [NotesFolderAccess] is provided by each platform module. */
fun Module.addNotesDefinitions() {

    single<NotesManager> {
        DefaultNotesManager(
            repository = get(),
            appPreferences = get(),
            folderAccess = get(),
            vocabPracticeRepository = get(),
            appDataRepository = get(),
            databaseManager = get()
        )
    }

    single<ItemFlagManager> {
        DefaultItemFlagManager(
            repository = get(),
            appPreferences = get(),
            folderAccess = get(),
            vocabPracticeRepository = get(),
            appDataRepository = get(),
            notesManager = get(),
            databaseManager = get()
        )
    }

    single<ClaudeSetsManager> {
        DefaultClaudeSetsManager(
            appPreferences = get(),
            folderAccess = get(),
            vocabPracticeRepository = get(),
            letterPracticeRepository = get(),
            srsCardRepository = get(),
            getSrsStatus = get(),
            notesManager = get(),
            databaseManager = get()
        )
    }

    single<PracticeSessionExporter> {
        val preferences = get<PreferencesContract.AppPreferences>()
        DefaultPracticeSessionExporter(
            folderUri = preferences.notesFolderUri,
            pending = preferences.pendingSessionExports,
            folderAccess = get(),
            reviewHistoryRepository = get(),
            fsrsCardRepository = get(),
            vocabPracticeRepository = get(),
            sentenceText = { id -> get<AppDataRepository>().getSentence(id)?.sentence?.value }
        )
    }

    single<PracticeSessionRecorder> {
        WidgetAwareSessionRecorder(
            delegate = get<PracticeSessionExporter>(),
            widgetRefresher = getOrNull<WidgetRefresher>()
        )
    }

    single {
        DueSummaryProvider(
            sentenceSrsManager = get(),
            letterSrsManager = get(),
            vocabSrsManager = get(),
            appPreferences = get(),
            reviewHistoryRepository = get(),
            timeUtils = get()
        )
    }

    single<DailyFolderBackup> {
        val preferences = get<PreferencesContract.AppPreferences>()
        DefaultDailyFolderBackup(
            folderUri = preferences.notesFolderUri,
            lastBackupStudyDate = preferences.dailyBackupLastStudyDate,
            dayStart = { preferences.getDayStart() },
            folderAccess = get(),
            backupManager = get()
        )
    }

}
