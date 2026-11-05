package ua.syt0r.kanji.core.flags

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.notes.NotesFileFormat
import ua.syt0r.kanji.core.notes.NotesFolderAccess
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.core.user_data.database.ItemFlagRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

interface ItemFlagManager {

    /** Every flag on the item, newest first. */
    fun observeFlags(target: NoteTarget): Flow<List<ItemFlag>>

    /** Flags the item, unless it already has an open flag. */
    fun flag(target: NoteTarget, practiceType: Long?, text: String?)

    /** Changes an open flag's text; blank text means none. */
    fun updateText(id: String, text: String)

    /** Removes an open flag. */
    fun remove(id: String)

    /** App started or returned to the foreground: picks up what Claude has dealt with. */
    fun onAppForeground()

    /** App went to the background: writes any pending export right away. */
    fun onAppBackground()

}

@OptIn(FlowPreview::class, ExperimentalUuidApi::class)
class DefaultItemFlagManager(
    private val repository: ItemFlagRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val folderAccess: NotesFolderAccess,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val appDataRepository: AppDataRepository,
    notesManager: NotesManager,
    databaseManager: UserDataDatabaseContract.Manager,
    private val clock: Clock = Clock.System,
    private val newId: () -> String = { Uuid.random().toHexDashString() },
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : ItemFlagManager {

    // Changes are made one at a time, in the order they were asked for
    private val changes = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private var exportedSinceStart = false
    private val fileMutex = Mutex()
    private val exportPending = MutableStateFlow(false)
    private val exportRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    init {
        coroutineScope.launch {
            for (change in changes) {
                runCatching { change() }
                    .onFailure { Logger.e("Failed to change a flag: ${it.message}") }
            }
        }

        coroutineScope.launch {
            exportRequests.debounce(1.seconds).collect { exportIfPending() }
        }

        // A restored backup has its own flags: apply Claude's file to them and re-export
        coroutineScope.launch {
            databaseManager.databaseChangeEvents.collect { syncWithFolder() }
        }

        // A folder has just been chosen; the first value is whatever's set at start-up
        coroutineScope.launch {
            notesManager.folderState
                .map { it.folderUri }
                .distinctUntilChanged()
                .drop(1)
                .collect { syncWithFolder() }
        }
    }

    override fun observeFlags(target: NoteTarget): Flow<List<ItemFlag>> {
        return repository.changesFlow
            .onStart { emit(Unit) }
            .map { repository.getFlags(target) }
    }

    override fun flag(target: NoteTarget, practiceType: Long?, text: String?) {
        changes.trySend {
            if (repository.getFlags(target).none { it.resolvedAt == null }) {
                repository.add(
                    ItemFlag(
                        id = newId(),
                        target = target,
                        practiceType = practiceType,
                        text = text?.trim()?.takeIf { it.isNotEmpty() },
                        createdAt = clock.now()
                    )
                )
                requestExport()
            }
        }
    }

    override fun updateText(id: String, text: String) {
        changes.trySend {
            repository.updateText(id, text.trim().takeIf { it.isNotEmpty() })
            requestExport()
        }
    }

    override fun remove(id: String) {
        changes.trySend {
            repository.delete(id)
            requestExport()
        }
    }

    override fun onAppForeground() {
        // The last run may have ended before a change reached the file
        if (!exportedSinceStart) {
            exportedSinceStart = true
            requestExport()
        }
        coroutineScope.launch { importDone() }
    }

    override fun onAppBackground() {
        coroutineScope.launch { exportIfPending() }
    }

    private suspend fun syncWithFolder() {
        importDone()
        requestExport()
    }

    private suspend fun importDone() {
        val changed = fileMutex.withLock {
            val folderUri = appPreferences.notesFolderUri.get() ?: return
            val fileName = ItemFlagFiles.FLAGS_DONE_FILE_NAME
            try {
                val content = folderAccess.readFile(folderUri, fileName) ?: return
                val file = ItemFlagFileFormat.parseDone(content).getOrElse {
                    Logger.e("Malformed $fileName, ignoring it: ${it.message}")
                    return
                }
                val resolutions = computeFlagResolutions(file, repository.getAllFlags(), clock.now())
                repository.resolve(resolutions)
                resolutions.isNotEmpty()
            } catch (e: Throwable) {
                Logger.e("Can't import $fileName: ${e.message}")
                false
            }
        }
        if (changed) requestExport()
    }

    private fun requestExport() {
        exportPending.value = true
        exportRequests.tryEmit(Unit)
    }

    private suspend fun exportIfPending() = fileMutex.withLock {
        if (!exportPending.compareAndSet(expect = true, update = false)) return@withLock
        val folderUri = appPreferences.notesFolderUri.get() ?: return@withLock
        try {
            val flags = repository.getOpenFlags()
            val written = resolveWrittenForms(flags.map { it.target })
            val file = buildMyFlagsFile(
                flags = flags,
                writtenProvider = { written[it] ?: it.key },
                generatedAt = NotesFileFormat.formatTimestamp(clock.now())
            )
            folderAccess.writeFile(
                folderUri = folderUri,
                fileName = ItemFlagFiles.MY_FLAGS_FILE_NAME,
                content = ItemFlagFileFormat.encode(file)
            )
            Logger.d("Exported ${file.flags.size} open flags")
        } catch (e: Throwable) {
            // Retried on the next change or when the app goes to the background
            exportPending.value = true
            Logger.e("Failed to export flags: ${e.message}")
        }
    }

    private suspend fun resolveWrittenForms(targets: List<NoteTarget>): Map<NoteTarget, String> {
        val cards = if (targets.any { it.type == NoteItemType.Word }) {
            runCatching { vocabPracticeRepository.getAllCards() }.getOrDefault(emptyList())
        } else emptyList()
        val deckForms = cards.mapNotNull { card ->
            val id = card.data.dictionaryId ?: return@mapNotNull null
            id.toString() to (card.data.kanjiReading ?: card.data.kanaReading)
        }.toMap()

        return targets.associateWith { target ->
            when {
                target.type == NoteItemType.Letter -> target.key
                '|' in target.key -> target.key.substringBefore('|').ifEmpty { target.key.substringAfter('|') }
                else -> deckForms[target.key] ?: target.key.toLongOrNull()?.let { id ->
                    runCatching { appDataRepository.findWords(id, null, null).firstOrNull() }
                        .getOrNull()
                        ?.reading
                        ?.let { it.kanjiReading ?: it.kanaReading }
                } ?: target.key
            }
        }
    }

}
