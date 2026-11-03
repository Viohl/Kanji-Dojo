package ua.syt0r.kanji.core.notes

import org.koin.core.module.Module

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

}
