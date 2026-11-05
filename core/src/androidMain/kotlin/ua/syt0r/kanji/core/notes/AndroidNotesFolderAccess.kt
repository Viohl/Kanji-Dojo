package ua.syt0r.kanji.core.notes

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.syt0r.kanji.core.file.PlatformFile

/** Reads and writes files in a folder picked with ACTION_OPEN_DOCUMENT_TREE. */
class AndroidNotesFolderAccess(
    private val contentResolver: ContentResolver
) : NotesFolderAccess {

    private class Child(val documentId: String, val name: String, val isDirectory: Boolean)

    override suspend fun readFile(
        folderUri: String,
        fileName: String
    ): String? = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folderUri)
        val child = listChildren(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
            .find { !it.isDirectory && it.name == fileName }
            ?: return@withContext null
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, child.documentId)
        contentResolver.openInputStream(documentUri)?.use { it.readBytes().decodeToString() }
            ?: throw IllegalStateException("Can't open $fileName")
    }

    override suspend fun writeFile(
        folderUri: String,
        fileName: String,
        content: String,
        subfolder: String?
    ) = writeFileFrom(folderUri, fileName, subfolder) { file ->
        // "wt" truncates, in case the provider hands back an existing document
        contentResolver.openOutputStream(file.uri, "wt")?.use {
            it.write(content.encodeToByteArray())
        } ?: throw IllegalStateException("Can't open $fileName for writing")
    }

    override suspend fun writeFileFrom(
        folderUri: String,
        fileName: String,
        subfolder: String?,
        write: suspend (PlatformFile) -> Unit
    ) = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folderUri)
        val parentId = resolveParent(treeUri, subfolder, create = true)!!
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
        val temporaryName = "$fileName.tmp"

        deleteChild(treeUri, parentId, temporaryName)

        // Not the real type: a provider may append the extension of the type to the name it's given
        val temporaryUri = DocumentsContract.createDocument(
            contentResolver,
            parentUri,
            "application/octet-stream",
            temporaryName
        ) ?: throw IllegalStateException("Can't create $temporaryName")

        try {
            write(PlatformFile(temporaryUri))
        } catch (e: Throwable) {
            runCatching { DocumentsContract.deleteDocument(contentResolver, temporaryUri) }
            throw e
        }

        // A rename onto an existing name would pick a new one, such as "name (1).json"
        deleteChild(treeUri, parentId, fileName)
        DocumentsContract.renameDocument(contentResolver, temporaryUri, fileName)

        // The call returns null when the document's ID doesn't change, so check by name
        val isInPlace = listChildren(treeUri, parentId).any { !it.isDirectory && it.name == fileName }
        if (!isInPlace) throw IllegalStateException("Can't rename $temporaryName to $fileName")
    }

    override suspend fun listFiles(
        folderUri: String,
        subfolder: String
    ): List<String> = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folderUri)
        val parentId = resolveParent(treeUri, subfolder, create = false)
            ?: return@withContext emptyList()
        listChildren(treeUri, parentId).filterNot { it.isDirectory }.map { it.name }
    }

    override suspend fun deleteFile(
        folderUri: String,
        fileName: String,
        subfolder: String?
    ) = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folderUri)
        val parentId = resolveParent(treeUri, subfolder, create = false)
            ?: return@withContext
        deleteChild(treeUri, parentId, fileName)
    }

    override fun getFolderDisplayName(folderUri: String): String? {
        val treeUri = Uri.parse(folderUri)
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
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

    /** The document ID of the root or of [subfolder]; null if it's missing and not to be created. */
    private fun resolveParent(treeUri: Uri, subfolder: String?, create: Boolean): String? {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        if (subfolder == null) return rootId

        listChildren(treeUri, rootId)
            .find { it.isDirectory && it.name == subfolder }
            ?.let { return it.documentId }
        if (!create) return null

        val created = DocumentsContract.createDocument(
            contentResolver,
            DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId),
            DocumentsContract.Document.MIME_TYPE_DIR,
            subfolder
        ) ?: throw IllegalStateException("Can't create folder $subfolder")
        return DocumentsContract.getDocumentId(created)
    }

    private fun deleteChild(treeUri: Uri, parentId: String, name: String) {
        listChildren(treeUri, parentId)
            .filter { !it.isDirectory && it.name == name }
            .forEach {
                DocumentsContract.deleteDocument(
                    contentResolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, it.documentId)
                )
            }
    }

    private fun listChildren(treeUri: Uri, parentId: String): List<Child> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val cursor = contentResolver.query(childrenUri, projection, null, null, null)
            ?: throw IllegalStateException("Can't list notes folder")
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    add(
                        Child(
                            documentId = it.getString(0),
                            name = it.getString(1),
                            isDirectory = it.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                        )
                    )
                }
            }
        }
    }

}
