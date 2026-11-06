package ua.syt0r.kanji.core.folder_sync

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import ua.syt0r.kanji.BuildConfig
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.NotesFolderAccess
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import ua.syt0r.kanji.core.user_data.database.FsrsCardRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** What the practice queue tells the session export. Safe to call from any thread. */
interface PracticeSessionRecorder {

    /** A card of the session starting at [sessionStart] was graded and is being saved. */
    fun onReviewStarted(sessionStart: Instant)

    /** The summary was reached or practice was left. May be called more than once. */
    fun onSessionEnded(sessionStart: Instant, endedAt: Instant)

    /** The last grade was undone on the summary, so the session is going on after all. */
    fun onSessionReopened(sessionStart: Instant)

    object NoOp : PracticeSessionRecorder {
        override fun onReviewStarted(sessionStart: Instant) = Unit
        override fun onSessionEnded(sessionStart: Instant, endedAt: Instant) = Unit
        override fun onSessionReopened(sessionStart: Instant) = Unit
    }

}

/** A session that has reviews but no file yet, kept in case the app is killed or a write fails. */
@Serializable
data class PendingSessionExport(
    val startedAt: Long,
    val endedAt: Long? = null,
    val fileName: String? = null
)

@Serializable
data class PendingSessionExports(
    val sessions: List<PendingSessionExport> = emptyList()
)

interface PracticeSessionExporter : PracticeSessionRecorder {
    /** Retries what the last run of the app left unwritten; only acts on the first call. */
    fun onAppStart()
}

/**
 * Writes `sessions/<name>.jsonl` when a practice session ends.
 *
 * Reviews are read back from the database rather than collected along the way, so that undone
 * ones are left out. Everything runs in order on a background coroutine. A failed write is logged
 * and tried once more at the next start, never shown as an error.
 *
 * Undo is still offered on the summary, after the file has been written. In that case the file is
 * deleted, and a new one written when the session ends again, rather than leaving a file with an
 * undone review in it.
 */
class DefaultPracticeSessionExporter(
    private val folderUri: SuspendedProperty<String?>,
    private val pending: SuspendedProperty<PendingSessionExports?>,
    private val folderAccess: NotesFolderAccess,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val fsrsCardRepository: FsrsCardRepository,
    private val vocabPracticeRepository: VocabPracticeRepository,
    /** The text of a graded sentence, by its tatoeba_id. */
    private val sentenceText: suspend (Long) -> String? = { null },
    private val clock: Clock = Clock.System,
    private val randomHex: () -> String = { Random.nextInt(0x10000).toString(16).padStart(4, '0') },
    coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : PracticeSessionExporter {

    private val actions = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private var startHandled = false

    /** Files written during this run of the app, by session start, in case of an undo. */
    private val writtenFiles = mutableMapOf<Long, String>()
    private val filesToWithdraw = mutableSetOf<String>()

    init {
        coroutineScope.launch {
            for (action in actions) {
                runCatching { action() }
                    .onFailure { Logger.e("Session export step failed: ${it.message}") }
            }
        }
    }

    override fun onReviewStarted(sessionStart: Instant) {
        val startedAt = sessionStart.toEpochMilliseconds()
        actions.trySend {
            val sessions = getPending()
            if (sessions.none { it.startedAt == startedAt }) {
                setPending(sessions + PendingSessionExport(startedAt))
            }
        }
    }

    override fun onSessionEnded(sessionStart: Instant, endedAt: Instant) {
        val startedAt = sessionStart.toEpochMilliseconds()
        actions.trySend {
            val sessions = getPending()
            val session = sessions.find { it.startedAt == startedAt }
            // No reviews, already written, or already tried and waiting for the next start
            if (session == null || session.endedAt != null) return@trySend

            val ended = session.copy(
                endedAt = endedAt.toEpochMilliseconds(),
                fileName = sessionFileName(endedAt, randomHex())
            )
            // Saved first: if the app dies during the write, the next start finishes the job
            setPending(sessions.map { if (it.startedAt == startedAt) ended else it })

            try {
                write(ended, endedAt)
                setPending(getPending().filterNot { it.startedAt == startedAt })
            } catch (e: Throwable) {
                Logger.e("Failed to write session file, will retry at next start: ${e.message}")
            }
            deleteOldFiles()
        }
    }

    override fun onSessionReopened(sessionStart: Instant) {
        val startedAt = sessionStart.toEpochMilliseconds()
        actions.trySend {
            writtenFiles.remove(startedAt)?.let { filesToWithdraw += it }
            withdrawFiles()
            val sessions = getPending().filterNot { it.startedAt == startedAt }
            setPending(sessions + PendingSessionExport(startedAt))
        }
    }

    override fun onAppStart() {
        if (startHandled) return
        startHandled = true
        val now = clock.now()
        actions.trySend {
            getPending().forEach { session ->
                try {
                    retry(session, now)
                } catch (e: Throwable) {
                    Logger.e("Retry of session file failed, giving up on it: ${e.message}")
                }
                setPending(getPending().filterNot { it.startedAt == session.startedAt })
            }
            deleteOldFiles()
        }
    }

    /** Waits until everything asked for so far has been done. */
    suspend fun awaitIdle() {
        val done = CompletableDeferred<Unit>()
        actions.send { done.complete(Unit) }
        done.await()
    }

    private suspend fun retry(session: PendingSessionExport, now: Instant) {
        val uri = folderUri.get() ?: return
        // A session the app died in has no end, but nothing can have happened after it until now
        val upperBound = session.endedAt?.let { Instant.fromEpochMilliseconds(it) } ?: now
        val fileName = session.fileName
        if (fileName != null && fileName in folderAccess.listFiles(uri, SessionsSubfolder)) return

        val lastReview = readReviews(session, upperBound).maxOfOrNull { it.timestamp } ?: return
        val endedAt = session.endedAt?.let { Instant.fromEpochMilliseconds(it) } ?: lastReview
        write(
            session.copy(fileName = fileName ?: sessionFileName(endedAt, randomHex())),
            endedAt
        )
    }

    /** Does nothing without a folder, or if every review of the session was undone. */
    private suspend fun write(session: PendingSessionExport, endedAt: Instant) {
        val uri = folderUri.get() ?: return
        val reviews = readReviews(session, endedAt)
        if (reviews.isEmpty()) return

        val sessionStart = Instant.fromEpochMilliseconds(session.startedAt)
        val answers = reviewHistoryRepository.getAnswers(sessionStart, endedAt + 1.milliseconds)
        val words = vocabPracticeRepository.getAllCards().associate {
            it.cardId.toString() to SessionExportWord(
                wordId = it.data.dictionaryId,
                kanji = it.data.kanjiReading,
                kana = it.data.kanaReading,
                meaning = it.data.meaning
            )
        }

        val sentences = reviews
            .filter { it.practiceType == SrsPracticeType.SentenceReading.value }
            .map { it.key }.distinct()
            .mapNotNull { key -> key.toLongOrNull()?.let { sentenceText(it) }?.let { key to it } }
            .toMap()

        val cards = reviews.map { SrsCardKey(it.key, it.practiceType) }
            .distinct()
            .mapNotNull { key ->
                val card = fsrsCardRepository.get(key) ?: return@mapNotNull null
                val params = card.params as? FsrsCardParams.Existing ?: return@mapNotNull null
                SessionExportCard(
                    key = key.itemKey,
                    practiceType = key.practiceType,
                    status = card.status.ordinal.toLong(),
                    stability = params.stability,
                    difficulty = params.difficulty,
                    lapses = card.lapses.toLong(),
                    repeats = card.repeats.toLong(),
                    lastReview = params.reviewTime.toEpochMilliseconds(),
                    interval = card.interval.inWholeMilliseconds
                )
            }

        val content = buildSessionFileContent(
            SessionExportData(
                startedAt = sessionStart,
                endedAt = endedAt,
                appVersion = BuildConfig.versionName,
                dbVersion = UserDataDatabase.Schema.version,
                reviews = reviews,
                answers = answers,
                cards = cards,
                words = words,
                sentences = sentences
            )
        )
        val fileName = session.fileName!!
        folderAccess.writeFile(uri, fileName, content, SessionsSubfolder)
        writtenFiles[session.startedAt] = fileName
        Logger.d("Exported ${reviews.size} reviews to $fileName")
    }

    private suspend fun readReviews(session: PendingSessionExport, upperBound: Instant) =
        reviewHistoryRepository.getReviews(
            start = Instant.fromEpochMilliseconds(session.startedAt),
            end = upperBound + 1.milliseconds
        )

    /** A file that can't be deleted right now is tried again whenever the session files are next touched. */
    private suspend fun withdrawFiles() {
        val uri = folderUri.get() ?: return
        filesToWithdraw.toList().forEach { fileName ->
            runCatching { folderAccess.deleteFile(uri, fileName, SessionsSubfolder) }
                .onSuccess { filesToWithdraw -= fileName }
                .onFailure { Logger.e("Failed to withdraw $fileName: ${it.message}") }
        }
    }

    private suspend fun deleteOldFiles() {
        withdrawFiles()
        val uri = folderUri.get() ?: return
        runCatching {
            sessionFilesToDelete(folderAccess.listFiles(uri, SessionsSubfolder), clock.now())
                .forEach { folderAccess.deleteFile(uri, it, SessionsSubfolder) }
        }.onFailure { Logger.e("Failed to delete old session files: ${it.message}") }
    }

    private suspend fun getPending() = pending.get()?.sessions.orEmpty()

    private suspend fun setPending(sessions: List<PendingSessionExport>) {
        pending.set(PendingSessionExports(sessions))
    }

}
