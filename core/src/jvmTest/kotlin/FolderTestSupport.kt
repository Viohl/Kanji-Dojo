import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.json.JsonPrimitive
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.notes.NotesFolderAccess
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import java.io.File

/** A property held in memory, standing in for one kept in the app's preferences. */
class InMemoryProperty<T>(var value: T, override val key: String = "test") : SuspendedProperty<T> {
    override val onModified: SharedFlow<T> = MutableSharedFlow()
    override suspend fun get(): T = value
    override suspend fun set(value: T) {
        this.value = value
    }

    override suspend fun isModified(): Boolean = false
    override suspend fun backup(): JsonPrimitive? = null
    override suspend fun restore(value: JsonPrimitive) = Unit
}

/** A notes folder on the local disk. Set [failWrites] to make it behave like a lost folder. */
class TestNotesFolder(private val root: File) : NotesFolderAccess {

    var failWrites = false
    var failDeletes = false
    val temporaryNamesSeen = mutableListOf<String>()

    fun file(path: String) = root.resolve(path)

    private fun parent(subfolder: String?) = subfolder?.let { root.resolve(it) } ?: root

    override suspend fun readFile(folderUri: String, fileName: String): String? =
        root.resolve(fileName).takeIf { it.exists() }?.readText()

    override suspend fun writeFile(
        folderUri: String,
        fileName: String,
        content: String,
        subfolder: String?
    ) = writeFileFrom(folderUri, fileName, subfolder) { it.javaFile.writeText(content) }

    override suspend fun writeFileFrom(
        folderUri: String,
        fileName: String,
        subfolder: String?,
        write: suspend (PlatformFile) -> Unit
    ) {
        if (failWrites) error("Folder unavailable")
        val directory = parent(subfolder).apply { mkdirs() }
        val temporary = directory.resolve("$fileName.tmp")
        temporaryNamesSeen += temporary.name
        write(PlatformFile(temporary))
        directory.resolve(fileName).delete()
        check(temporary.renameTo(directory.resolve(fileName)))
    }

    override suspend fun listFiles(folderUri: String, subfolder: String): List<String> =
        root.resolve(subfolder).listFiles().orEmpty().filter { it.isFile }.map { it.name }

    override suspend fun deleteFile(folderUri: String, fileName: String, subfolder: String?) {
        if (failDeletes) error("Folder unavailable")
        parent(subfolder).resolve(fileName).delete()
    }

    override fun getFolderDisplayName(folderUri: String): String? = null
    override fun releaseFolder(folderUri: String) = Unit
}
