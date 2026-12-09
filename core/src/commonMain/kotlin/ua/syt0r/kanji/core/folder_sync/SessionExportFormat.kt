package ua.syt0r.kanji.core.folder_sync

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ua.syt0r.kanji.core.notes.NotesFileFormat
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerRow
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.ReviewSessionKind
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

const val SessionsSubfolder = "sessions"
val SessionFileMaxAge: Duration = 60.days

data class SessionExportCard(
    val key: String,
    val practiceType: Long,
    val status: Long,
    val stability: Double,
    val difficulty: Double,
    val lapses: Long,
    val repeats: Long,
    val lastReview: Long,
    val interval: Long
)

/** What a word card's deck entry says, so that Io doesn't need a join. */
data class SessionExportWord(
    val wordId: Long?,
    val kanji: String?,
    val kana: String?,
    val meaning: String?
)

data class SessionExportData(
    val startedAt: Instant,
    val endedAt: Instant,
    val appVersion: String,
    val dbVersion: Long,
    val reviews: List<ReviewHistoryItem>,
    val answers: List<ReviewAnswerRow>,
    val cards: List<SessionExportCard>,
    /** By the card's key, which for a word card is its deck entry's ID. */
    val words: Map<String, SessionExportWord>,
    /** The text of each graded sentence reviewed, by its tatoeba_id as text. */
    val sentences: Map<String, String> = emptyMap()
)

private val vocabPracticeTypes = VocabPracticeType.entries.map { it.srsPracticeType.value }.toSet()

private fun isWordCard(practiceType: Long) = practiceType in vocabPracticeTypes

private fun isSentenceCard(practiceType: Long) = practiceType == SrsPracticeType.SentenceReading.value

/** The session file's lines, in the order the folder contract gives them. */
fun buildSessionFileContent(
    data: SessionExportData,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val reviews = data.reviews.sortedBy { it.timestamp }
    val reviewIds = reviews.map { Triple(it.timestamp.toEpochMilliseconds(), it.key, it.practiceType) }.toSet()

    val lines = buildList<JsonObject> {
        add(
            buildJsonObject {
                put("kind", "session")
                put("started_at", NotesFileFormat.formatTimestamp(data.startedAt, timeZone))
                put("ended_at", NotesFileFormat.formatTimestamp(data.endedAt, timeZone))
                put("app_version", data.appVersion)
                put("db_version", data.dbVersion)
                put("session_kind", sessionKindOf(reviews).dbValue)
            }
        )
        reviews.forEach { review ->
            add(
                buildJsonObject {
                    put("kind", "review")
                    put("timestamp", review.timestamp.toEpochMilliseconds())
                    put("key", review.key)
                    put("practice_type", review.practiceType)
                    put("grade", review.grade)
                    put("duration", review.duration.inWholeMilliseconds)
                    put("mistakes", review.mistakes)
                    put("deck_id", review.deckId)
                    put("session_kind", review.sessionKind.dbValue)
                    if (isWordCard(review.practiceType)) putWord(data.words[review.key])
                    if (isSentenceCard(review.practiceType)) put("sentence", data.sentences[review.key])
                }
            )
        }
        data.answers
            .filter { Triple(it.timestamp, it.key, it.practiceType) in reviewIds }
            .sortedWith(compareBy({ it.timestamp }, { it.partIndex }))
            .forEach { answer ->
                add(
                    buildJsonObject {
                        put("kind", "answer")
                        put("timestamp", answer.timestamp)
                        put("key", answer.key)
                        put("practice_type", answer.practiceType)
                        put("tested_part", answer.testedPart)
                        put("chosen_answer", answer.chosenAnswer)
                        put("correct_answer", answer.correctAnswer)
                        put("answer_ms", answer.answerMs)
                        put("part_index", answer.partIndex)
                        put("answer_mode", answer.answerMode)
                        put("narrowed", answer.narrowed)
                    }
                )
            }
        data.cards.forEach { card ->
            add(
                buildJsonObject {
                    put("kind", "card")
                    put("key", card.key)
                    put("practice_type", card.practiceType)
                    put("status", card.status)
                    put("stability", card.stability)
                    put("difficulty", card.difficulty)
                    put("lapses", card.lapses)
                    put("repeats", card.repeats)
                    put("last_review", card.lastReview)
                    put("interval", card.interval)
                    if (isWordCard(card.practiceType)) putWord(data.words[card.key])
                }
            )
        }
    }

    return lines.joinToString(separator = "\n", postfix = "\n") { it.toString() }
}

/**
 * A session's kind, from its reviews: a mixed review writes all of them as mixed, any other
 * practice none of them.
 */
fun sessionKindOf(reviews: List<ReviewHistoryItem>): ReviewSessionKind =
    if (reviews.any { it.sessionKind == ReviewSessionKind.Mixed }) ReviewSessionKind.Mixed
    else ReviewSessionKind.Single

private fun JsonObjectBuilder.putWord(word: SessionExportWord?) {
    put("word_id", word?.wordId)
    put("kanji", word?.kanji)
    put("kana", word?.kana)
    put("meaning", word?.meaning)
}

/** `<YYYYMMDD-HHMMSS>-<4 random hex>.jsonl`, from when the session ended. */
fun sessionFileName(
    endedAt: Instant,
    randomHex: String,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): String {
    fun Int.pad(length: Int = 2) = toString().padStart(length, '0')
    val time = endedAt.toLocalDateTime(timeZone)
    val date = time.run { "${year.pad(4)}${monthNumber.pad()}${dayOfMonth.pad()}" }
    val clock = time.run { "${hour.pad()}${minute.pad()}${second.pad()}" }
    return "$date-$clock-$randomHex.jsonl"
}

private val sessionFileNameRegex = Regex("""(\d{4})(\d{2})(\d{2})-(\d{2})(\d{2})(\d{2})-[0-9a-f]{4}\.jsonl""")

/**
 * Own session files older than [SessionFileMaxAge], going by the time in their names, plus any
 * temporary file left behind by an interrupted write. Anything else in the folder is left alone.
 */
fun sessionFilesToDelete(
    fileNames: List<String>,
    now: Instant,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): List<String> = fileNames.filter { name ->
    val fileName = name.removeSuffix(".tmp")
    val match = sessionFileNameRegex.matchEntire(fileName) ?: return@filter false
    if (name != fileName) return@filter true
    val (year, month, day, hour, minute, second) = match.destructured
    val time = runCatching {
        LocalDateTime(
            year.toInt(), month.toInt(), day.toInt(),
            hour.toInt(), minute.toInt(), second.toInt()
        ).toInstant(timeZone)
    }.getOrNull() ?: return@filter false
    now - time > SessionFileMaxAge
}
