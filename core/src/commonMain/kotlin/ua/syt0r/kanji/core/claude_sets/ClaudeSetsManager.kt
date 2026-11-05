package ua.syt0r.kanji.core.claude_sets

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.NotesFolderAccess
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsItemStatus
import ua.syt0r.kanji.core.srs.use_case.GetSrsStatusUseCase
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** What the dashboard shows for a practice set from Claude. */
data class PracticeSetSummary(
    val set: ClaudePracticeSet,
    val matchedItemCount: Int,
    val skippedItemCount: Int,
    val dueCount: Int,
    val matches: PracticeSetMatches
)

interface ClaudeSetsManager {

    /** The practice sets in `claude-sets.json`, with how many of their items matched my cards. */
    fun observePracticeSets(): Flow<List<PracticeSetSummary>>

    /** The suggestions in the file that I haven't dismissed. */
    fun observeSuggestions(): Flow<List<ClaudeSuggestion>>

    suspend fun getSuggestion(id: String): ClaudeSuggestion?

    /** Remembered by id, so a suggestion that Io writes again stays away. */
    fun dismissSuggestion(id: String)

    /** App started or returned to the foreground: reads the file again. */
    fun onAppForeground()

}

class DefaultClaudeSetsManager(
    private val appPreferences: PreferencesContract.AppPreferences,
    private val folderAccess: NotesFolderAccess,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val letterPracticeRepository: LetterPracticeRepository,
    private val srsCardRepository: SrsCardRepository,
    private val getSrsStatus: GetSrsStatusUseCase,
    notesManager: NotesManager,
    databaseManager: UserDataDatabaseContract.Manager,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : ClaudeSetsManager {

    private val file = MutableStateFlow(ClaudeSetsFile(ClaudeSetsFile.CURRENT_VERSION))
    private val dismissedIds = MutableStateFlow<Set<String>?>(null)
    private val readMutex = Mutex()

    init {
        coroutineScope.launch { dismissedIds.value = appPreferences.dismissedClaudeSuggestionIds.get() }

        // A folder has just been chosen or cleared; the first value is the one set at start-up
        coroutineScope.launch {
            notesManager.folderState
                .map { it.folderUri }
                .distinctUntilChanged()
                .collect { reload() }
        }

        coroutineScope.launch {
            databaseManager.databaseChangeEvents.collect { reload() }
        }
    }

    override fun onAppForeground() {
        coroutineScope.launch { reload() }
    }

    /**
     * A missing file or no folder means there are no sets. A file that can't be read or isn't valid
     * changes nothing.
     */
    private suspend fun reload() {
        readMutex.withLock { readFile() }
    }

    private suspend fun readFile() {
        val folderUri = appPreferences.notesFolderUri.get()
        if (folderUri == null) {
            file.value = ClaudeSetsFile(ClaudeSetsFile.CURRENT_VERSION)
            return
        }
        val content = try {
            folderAccess.readFile(folderUri, ClaudeSetsFile.FILE_NAME)
        } catch (e: Throwable) {
            Logger.e("Can't read ${ClaudeSetsFile.FILE_NAME}: ${e.message}")
            return
        }
        if (content == null) {
            file.value = ClaudeSetsFile(ClaudeSetsFile.CURRENT_VERSION)
            return
        }
        ClaudeSetsFileFormat.parse(content)
            .onSuccess { file.value = it }
            .onFailure { Logger.e("Malformed ${ClaudeSetsFile.FILE_NAME}, ignoring it: ${it.message}") }
    }

    override fun observePracticeSets(): Flow<List<PracticeSetSummary>> {
        return combine(
            file.map { it.practiceSets }.distinctUntilChanged(),
            merge(
                vocabPracticeRepository.changesFlow,
                letterPracticeRepository.changesFlow,
                srsCardRepository.changesFlow
            ).onStart { emit(Unit) }
        ) { sets, _ -> sets }
            .map { sets -> if (sets.isEmpty()) emptyList() else summarise(sets) }
    }

    private suspend fun summarise(sets: List<ClaudePracticeSet>): List<PracticeSetSummary> {
        val vocabCards = vocabPracticeRepository.getAllCards()
        val letterDecks = letterPracticeRepository.getDecks()
            .map { it.id to letterPracticeRepository.getDeckCharacters(it.id).toSet() }
        val srsCards = srsCardRepository.getAll()

        return sets.map { set ->
            val matches = matchPracticeSetItems(set.items, vocabCards, letterDecks)
            val dueCount = matches.cards.count { card ->
                val key = card.srsKey()
                getSrsStatus(srsCards[key]?.expectedReview) == SrsItemStatus.Review
            }
            PracticeSetSummary(
                set = set,
                matchedItemCount = matches.matchedItemCount,
                skippedItemCount = matches.skippedItemCount,
                dueCount = dueCount,
                matches = matches
            )
        }
    }

    override fun observeSuggestions(): Flow<List<ClaudeSuggestion>> {
        return combine(file, dismissedIds) { file, dismissed ->
            if (dismissed == null) emptyList()
            else file.suggestions.filter { it.id !in dismissed }
        }
    }

    override suspend fun getSuggestion(id: String): ClaudeSuggestion? {
        return file.value.suggestions.find { it.id == id }
    }

    override fun dismissSuggestion(id: String) {
        coroutineScope.launch {
            val updated = (dismissedIds.value ?: appPreferences.dismissedClaudeSuggestionIds.get()) + id
            appPreferences.dismissedClaudeSuggestionIds.set(updated)
            dismissedIds.value = updated
        }
    }

}

fun MatchedSetCard.srsKey() = SrsCardKey(
    itemKey = cardId?.toString() ?: letter!!,
    practiceType = practiceType.value
)
