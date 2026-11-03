package ua.syt0r.kanji.core.notes

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes files in a folder picked with ACTION_OPEN_DOCUMENT_TREE. */
class AndroidNotesFolderAccess(
    private val contentResolver: ContentResolver
) : NotesFolderAccess {

    override suspend fun readFile(
        folderUri: String,
        fileName: String
    ): String? = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folderUri)
        val documentUri = findChildDocument(treeUri, fileName) ?: return@withContext null
        contentResolver.openInputStream(documentUri)?.use { it.readBytes().decodeToString() }
            ?: throw IllegalStateException("Can't open $fileName")
    }

    override suspend fun writeFile(
        folderUri: String,
        fileName: String,
        content: String
    ) = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folderUri)
        val documentUri = findChildDocument(treeUri, fileName)
            ?: DocumentsContract.createDocument(
                contentResolver,
                treeDocumentUri(treeUri),
                NotesFile.MIME_TYPE,
                fileName
            )
            ?: throw IllegalStateException("Can't create $fileName")

        // "wt" truncates the existing file so a shorter export leaves no trailing bytes
        contentResolver.openOutputStream(documentUri, "wt")?.use {
            it.write(content.encodeToByteArray())
        } ?: throw IllegalStateException("Can't open $fileName for writing")
    }

    override fun getFolderDisplayName(folderUri: String): String? {
        val treeUri = Uri.parse(folderUri)
        val documentUri = treeDocumentUri(treeUri)
        val displayName = runCatching {
            contentResolver.query(
                documentUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
        // The tree document ID is usually readable, e.g. "primary:Sync/Kanji Dojo"
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        return documentId?.substringAfter(':')?.takeIf { it.isNotEmpty() } ?: displayName
    }

    override fun releaseFolder(folderUri: String) {
        val uri = Uri.parse(folderUri)
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val isPersisted = contentResolver.persistedUriPermissions.any { it.uri == uri }
        if (isPersisted) contentResolver.releasePersistableUriPermission(uri, flags)
    }

    private fun treeDocumentUri(treeUri: Uri): Uri {
        return DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
    }

    private fun findChildDocument(treeUri: Uri, fileName: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val cursor = contentResolver.query(childrenUri, projection, null, null, null)
            ?: throw IllegalStateException("Can't list notes folder")
        cursor.use {
            while (it.moveToNext()) {
                val isDirectory = it.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                if (it.getString(1) == fileName && !isDirectory) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, it.getString(0))
                }
            }
        }
        return null
    }

}
