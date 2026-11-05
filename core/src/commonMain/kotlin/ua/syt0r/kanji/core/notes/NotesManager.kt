package ua.syt0r.kanji.core.notes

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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.user_data.database.ItemNoteRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import kotlin.time.Duration.Companion.seconds

data class NotesFolderState(
    val folderUri: String?,
    val folderName: String?,
    val lastImportTime: Instant?
)

interface NotesManager {

    val folderState: StateFlow<NotesFolderState>

    fun observeNotes(target: NoteTarget): Flow<ItemNotes>

    /** Claude's notes I haven't seen in their current form, as they change. */
    fun observeUnreadClaudeNotes(): Flow<List<UnreadClaudeNote>>

    /** This text of Claude's note has been on screen. */
    fun markClaudeNoteSeen(target: NoteTarget, text: String)

    /** For a note on a word the dictionary doesn't have, which no screen can ever show. */
    fun markUnopenableNoteSeen(note: UnreadClaudeNote)

    /** Saves (or deletes, when blank) my note in the background; never blocked by file export. */
    fun saveMyNote(target: NoteTarget, text: String)

    /** Sets or clears ([folderUri] = null) the notes folder. */
    fun setFolder(folderUri: String?)

    /** App started or returned to the foreground: import Claude's notes if the file changed. */
    fun onAppForeground()

    /** App went to the background: write any pending export right away. */
    fun onAppBackground()

}

@OptIn(FlowPreview::class)
class DefaultNotesManager(
    private val repository: ItemNoteRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val folderAccess: NotesFolderAccess,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val appDataRepository: AppDataRepository,
    databaseManager: UserDataDatabaseContract.Manager,
    private val clock: Clock = Clock.System,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : NotesManager {

    companion object {
        private val ExportDebounce = 3.seconds
    }

    private val _folderState = MutableStateFlow(NotesFolderState(null, null, null))
    override val folderState: StateFlow<NotesFolderState> = _folderState

    // Saves are processed one at a time, in the order they were made
    private val saveQueue = Channel<Pair<NoteTarget, String>>(Channel.UNLIMITED)

    // Serialises all reads and writes of files in the notes folder
    private val fileMutex = Mutex()
    private val exportPending = MutableStateFlow(false)
    private val exportRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    init {
        coroutineScope.launch { refreshFolderState() }

        coroutineScope.launch {
            for ((target, text) in saveQueue) {
                runCatching { persistMyNote(target, text) }
                    .onFailure { Logger.e("Failed to save note for $target: ${it.message}") }
            }
        }

        coroutineScope.launch {
            exportRequests.debounce(ExportDebounce).collect { exportIfPending() }
        }

        // A restored backup replaces all notes: re-import Claude's file and re-export mine
        coroutineScope.launch {
            databaseManager.databaseChangeEvents.collect {
                Logger.d("Database replaced, resyncing notes")
                appPreferences.notesLastImportFingerprint.set(null)
                importClaudeNotes()
                // Don't let a backup without my notes (e.g. from before notes existed) wipe
                // the copy in my-notes.json; it's rewritten on my next change instead
                if (repository.getAllByAuthor(NoteAuthor.Me).isNotEmpty()) requestExport()
            }
        }
    }

    override fun observeNotes(target: NoteTarget): Flow<ItemNotes> {
        return repository.changesFlow
            .onStart { emit(Unit) }
            .map {
                val notes = repository.getNotes(target)
                val claude = notes.find { it.author == NoteAuthor.Claude }
                ItemNotes(
                    mine = notes.find { it.author == NoteAuthor.Me },
                    claude = claude,
                    claudeIsUnread = claude != null && findUnreadClaudeNotes(
                        claudeNotes = listOf(claude),
                        seenHashes = repository.getClaudeNotesSeen()
                    ).isNotEmpty()
                )
            }
    }

    override fun observeUnreadClaudeNotes(): Flow<List<UnreadClaudeNote>> {
        return repository.changesFlow
            .onStart { emit(Unit) }
            .map {
                val unread = findUnreadClaudeNotes(
                    claudeNotes = repository.getAllByAuthor(NoteAuthor.Claude),
                    seenHashes = repository.getClaudeNotesSeen()
                )
                describeUnreadNotes(unread.map { it.target })
            }
    }

    override fun markClaudeNoteSeen(target: NoteTarget, text: String) {
        coroutineScope.launch {
            runCatching { repository.setClaudeNoteSeen(target, claudeNoteTextHash(text)) }
                .onFailure { Logger.e("Failed to mark note on $target as seen: ${it.message}") }
        }
    }

    override fun markUnopenableNoteSeen(note: UnreadClaudeNote) {
        coroutineScope.launch {
            val text = repository.getNotes(note.target)
                .find { it.author == NoteAuthor.Claude }
                ?.text
                ?: return@launch
            markClaudeNoteSeen(note.target, text)
        }
    }

    private suspend fun describeUnreadNotes(targets: List<NoteTarget>): List<UnreadClaudeNote> {
        if (targets.none { it.type == NoteItemType.Word }) return targets.map { UnreadClaudeNote(it) }

        val deckWords = runCatching { vocabPracticeRepository.getAllCards() }
            .getOrDefault(emptyList())
            .filter { it.data.dictionaryId != null }
            .associateBy { it.data.dictionaryId.toString() }

        return targets.map { target ->
            val separatorIndex = target.key.indexOf('|')
            when {
                target.type == NoteItemType.Letter -> UnreadClaudeNote(target)

                separatorIndex != -1 -> {
                    val kanji = target.key.substring(0, separatorIndex).takeIf { it.isNotEmpty() }
                    val kana = target.key.substring(separatorIndex + 1)
                    val isKnown = runCatching {
                        appDataRepository.findWords(null, kanji, kana).isNotEmpty()
                    }.getOrDefault(false)
                    UnreadClaudeNote(target, null, kanji, kana, isKnown)
                }

                else -> {
                    val wordId = target.key.toLongOrNull()
                    val deckWord = deckWords[target.key]?.data
                    val reading = if (deckWord != null || wordId == null) null else runCatching {
                        appDataRepository.findWords(wordId, null, null).firstOrNull()?.reading
                    }.getOrNull()
                    val kanji = deckWord?.kanjiReading ?: reading?.kanjiReading
                    val kana = deckWord?.kanaReading ?: reading?.kanaReading
                    UnreadClaudeNote(target, wordId, kanji, kana, wordId != null && kana != null)
                }
            }
        }
    }

    override fun saveMyNote(target: NoteTarget, text: String) {
        saveQueue.trySend(target to text)
    }

    private suspend fun persistMyNote(target: NoteTarget, text: String) {
        val normalized = text.trim()
        val existing = repository.getNotes(target).find { it.author == NoteAuthor.Me }
        when {
            normalized.isEmpty() && existing == null -> return
            normalized.isEmpty() -> repository.delete(target, NoteAuthor.Me)
            existing?.text == normalized -> return
            else -> repository.upsert(ItemNote(target, NoteAuthor.Me, normalized, clock.now()))
        }
        requestExport()
    }

    override fun setFolder(folderUri: String?) {
        coroutineScope.launch {
            fileMutex.withLock {
                val previous = appPreferences.notesFolderUri.get()
                if (previous != null && previous != folderUri) {
                    runCatching { folderAccess.releaseFolder(previous) }
                }
                appPreferences.notesFolderUri.set(folderUri)
                appPreferences.notesLastImportFingerprint.set(null)
                appPreferences.notesLastImportTime.set(null)
            }
            refreshFolderState()
            if (folderUri != null) {
                importClaudeNotes()
                requestExport()
            }
        }
    }

    override fun onAppForeground() {
        coroutineScope.launch {
            refreshFolderState()
            importClaudeNotes()
        }
    }

    override fun onAppBackground() {
        coroutineScope.launch { exportIfPending() }
    }

    private suspend fun refreshFolderState() {
        val folderUri = appPreferences.notesFolderUri.get()
        _folderState.value = NotesFolderState(
            folderUri = folderUri,
            folderName = folderUri?.let { runCatching { folderAccess.getFolderDisplayName(it) }.getOrNull() },
            lastImportTime = appPreferences.notesLastImportTime.get()
        )
    }

    private suspend fun importClaudeNotes() = fileMutex.withLock {
        val folderUri = appPreferences.notesFolderUri.get() ?: return@withLock

        val content = try {
            folderAccess.readFile(folderUri, NotesFile.CLAUDE_NOTES_FILE_NAME)
        } catch (e: Throwable) {
            Logger.e("Can't read ${NotesFile.CLAUDE_NOTES_FILE_NAME}: ${e.message}")
            return@withLock
        }

        if (content == null) {
            Logger.d("${NotesFile.CLAUDE_NOTES_FILE_NAME} not found, keeping existing notes")
            return@withLock
        }

        val now = clock.now()
        val currentNotes = repository.getAllByAuthor(NoteAuthor.Claude)
        when (val plan = planClaudeNotesImport(content, currentNotes, now)) {
            is ClaudeNotesImportPlan.Invalid -> {
                Logger.e("Malformed ${NotesFile.CLAUDE_NOTES_FILE_NAME}, keeping existing notes: ${plan.reason}")
            }

            is ClaudeNotesImportPlan.Apply -> {
                if (plan.fingerprint == appPreferences.notesLastImportFingerprint.get()) {
                    Logger.d("${NotesFile.CLAUDE_NOTES_FILE_NAME} unchanged since last import")
                    return@withLock
                }
                val changes = plan.changes
                try {
                    repository.applyChanges(
                        upserts = changes.upserts,
                        deletes = changes.deletes.map { it to NoteAuthor.Claude }
                    )
                } catch (e: Throwable) {
                    Logger.e("Failed to apply Claude's notes: ${e.message}")
                    return@withLock
                }
                Logger.d("Imported Claude's notes: ${changes.upserts.size} upserted, ${changes.deletes.size} deleted")
                appPreferences.notesLastImportFingerprint.set(plan.fingerprint)
                appPreferences.notesLastImportTime.set(now)
                _folderState.value = _folderState.value.copy(lastImportTime = now)
            }
        }
    }

    private fun requestExport() {
        exportPending.value = true
        exportRequests.tryEmit(Unit)
    }

    private suspend fun exportIfPending() = fileMutex.withLock {
        if (!exportPending.compareAndSet(expect = true, update = false)) return@withLock
        val folderUri = appPreferences.notesFolderUri.get() ?: return@withLock
        try {
            val myNotes = repository.getAllByAuthor(NoteAuthor.Me)
            val labels = resolveWordLabels(myNotes.map { it.target })
            val file = buildMyNotesFile(
                myNotes = myNotes,
                labelProvider = { labels[it] },
                generatedAt = NotesFileFormat.formatTimestamp(clock.now())
            )
            folderAccess.writeFile(
                folderUri = folderUri,
                fileName = NotesFile.MY_NOTES_FILE_NAME,
                content = NotesFileFormat.encode(file)
            )
            Logger.d("Exported ${file.notes.size} notes to ${NotesFile.MY_NOTES_FILE_NAME}")
        } catch (e: Throwable) {
            // Retried on the next change or when the app goes to the background
            exportPending.value = true
            Logger.e("Failed to export my notes: ${e.message}")
        }
    }

    private suspend fun resolveWordLabels(targets: List<NoteTarget>): Map<NoteTarget, String> {
        val wordTargets = targets.filter { it.type == NoteItemType.Word }
        if (wordTargets.isEmpty()) return emptyMap()

        val deckLabels: Map<String, String> = runCatching {
            vocabPracticeRepository.getAllCards()
                .mapNotNull { card ->
                    val id = card.data.dictionaryId ?: return@mapNotNull null
                    id.toString() to formatLabel(card.data.kanjiReading, card.data.kanaReading)
                }
                .toMap()
        }.getOrDefault(emptyMap())

        return wordTargets.associateWith { target ->
            val separatorIndex = target.key.indexOf('|')
            when {
                separatorIndex != -1 -> formatLabel(
                    kanji = target.key.substring(0, separatorIndex).takeIf { it.isNotEmpty() },
                    kana = target.key.substring(separatorIndex + 1)
                )

                else -> deckLabels[target.key] ?: target.key.toLongOrNull()?.let { id ->
                    runCatching {
                        appDataRepository.findWords(id, null, null).firstOrNull()
                    }.getOrNull()?.reading?.let { formatLabel(it.kanjiReading, it.kanaReading) }
                }
            }
        }.filterValues { it != null }.mapValues { it.value!! }
    }

    private fun formatLabel(kanji: String?, kana: String): String =
        listOfNotNull(kanji, kana).joinToString(" ")

}
