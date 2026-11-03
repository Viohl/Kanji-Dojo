package ua.syt0r.kanji.core.notes

/** Platform access to the user-chosen notes folder (Android: a SAF document tree). */
interface NotesFolderAccess {

    /** Returns the file's content, or null if it doesn't exist. Throws on access errors. */
    suspend fun readFile(folderUri: String, fileName: String): String?

    /** Creates or overwrites the file. Throws on access errors. */
    suspend fun writeFile(folderUri: String, fileName: String, content: String)

    /** Human readable name of the folder, if it can be resolved. */
    fun getFolderDisplayName(folderUri: String): String?

    /** Gives up any persisted access to the folder. */
    fun releaseFolder(folderUri: String)

}

/** For platforms without a notes folder (desktop, iOS): import and export are skipped. */
object NoOpNotesFolderAccess : NotesFolderAccess {
    override suspend fun readFile(folderUri: String, fileName: String): String? = null
    override suspend fun writeFile(folderUri: String, fileName: String, content: String) = Unit
    override fun getFolderDisplayName(folderUri: String): String? = null
    override fun releaseFolder(folderUri: String) = Unit
}
