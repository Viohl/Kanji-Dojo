package ua.syt0r.kanji.core.notes

import ua.syt0r.kanji.core.file.PlatformFile

/**
 * Platform access to the user-chosen notes folder (Android: a SAF document tree), which Syncthing
 * shares with Io. Every write goes to `<name>.tmp` and is renamed into place, so that Syncthing
 * never sends half a file; see `briefs/PHASE-4-FOLDER-CONTRACT.md`.
 */
interface NotesFolderAccess {

    /** Returns the file's content, or null if it doesn't exist. Throws on access errors. */
    suspend fun readFile(folderUri: String, fileName: String): String?

    /** Creates or replaces the file, creating [subfolder] if needed. Throws on access errors. */
    suspend fun writeFile(
        folderUri: String,
        fileName: String,
        content: String,
        subfolder: String? = null
    )

    /** Same as [writeFile], for content that [write] puts into the file it is given. */
    suspend fun writeFileFrom(
        folderUri: String,
        fileName: String,
        subfolder: String?,
        write: suspend (PlatformFile) -> Unit
    )

    /** Names of the files in [subfolder]; empty if it doesn't exist. Throws on access errors. */
    suspend fun listFiles(folderUri: String, subfolder: String): List<String>

    /** Deletes the file if it exists. Throws on access errors. */
    suspend fun deleteFile(folderUri: String, fileName: String, subfolder: String? = null)

    /** Human readable name of the folder, if it can be resolved. */
    fun getFolderDisplayName(folderUri: String): String?

    /** Gives up any persisted access to the folder. */
    fun releaseFolder(folderUri: String)

}

/** For platforms without a notes folder (desktop, iOS): import and export are skipped. */
object NoOpNotesFolderAccess : NotesFolderAccess {
    override suspend fun readFile(folderUri: String, fileName: String): String? = null
    override suspend fun writeFile(
        folderUri: String,
        fileName: String,
        content: String,
        subfolder: String?
    ) = Unit

    override suspend fun writeFileFrom(
        folderUri: String,
        fileName: String,
        subfolder: String?,
        write: suspend (PlatformFile) -> Unit
    ) = Unit

    override suspend fun listFiles(folderUri: String, subfolder: String): List<String> = emptyList()
    override suspend fun deleteFile(folderUri: String, fileName: String, subfolder: String?) = Unit
    override fun getFolderDisplayName(folderUri: String): String? = null
    override fun releaseFolder(folderUri: String) = Unit
}
