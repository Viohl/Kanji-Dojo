package ua.syt0r.kanji.core.user_data.database

import app.cash.sqldelight.db.SqlDriver
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import kotlin.time.Duration


data class DatabaseConnection(
    val sqlDriver: SqlDriver,
    val database: UserDataDatabase
) {
    fun closeConnection() = sqlDriver.close()
}

sealed interface DatabaseMigrationState {
    data object Idle : DatabaseMigrationState

    data class Running(
        val message: String,
        val progress: Progress? = null
    ) : DatabaseMigrationState {
        data class Progress(val current: Int, val total: Int)
    }
}

class UserDatabaseInfo(
    val version: Long,
    val file: PlatformFile
)


data class LetterDeck(
    val id: Long,
    val name: String,
    val position: Int,
)

data class CharacterStudyProgress(
    val character: String,
    val practiceType: LetterPracticeType,
    val lastReviewTime: Instant,
    val repeats: Int,
    val lapses: Int,
)


data class VocabDeck(
    val id: Long,
    val title: String,
    val position: Int
)

data class VocabCardData(
    val kanjiReading: String?,
    val kanaReading: String,
    val meaning: String?,
    val dictionaryId: Long?
)

data class SavedVocabCard(
    val cardId: Long,
    val deckId: Long,
    val data: VocabCardData
)


data class ReviewHistoryItem(
    val key: String,
    val practiceType: Long,
    val timestamp: Instant,
    val duration: Duration,
    val grade: Int,
    val mistakes: Int,
    val deckId: Long,
    val sessionKind: ReviewSessionKind = ReviewSessionKind.Single,
)

/** The kind of session a review was graded in, as `review_history.session_kind`. */
enum class ReviewSessionKind(val dbValue: String) {
    /** A practice of one practice type. */
    Single("single"),

    /** A mixed review, of several practice types and decks. */
    Mixed("mixed");

    companion object {
        /** Anything unknown counts as [Single], the kind of every review before mixed review. */
        fun fromDb(value: String?): ReviewSessionKind = entries.find { it.dbValue == value } ?: Single
    }
}

/** What happened before grading; saved together with the [ReviewHistoryItem] it belongs to. */
enum class ReviewAnswerMode(val dbValue: String) {
    Pick("pick"),
    Typed("typed")
}

data class ReviewAnswerItem(
    val partIndex: Int,
    val testedPart: String?,
    /** Null when the answer was "Don't know". */
    val chosenAnswer: String?,
    val correctAnswer: String,
    val answerDuration: Duration,
    val mode: ReviewAnswerMode,
    /** Some of the part's options had faded before it was answered. */
    val narrowed: Boolean = false,
)

/** A whole `review_answer` row. */
data class ReviewAnswerRow(
    val timestamp: Long,
    val key: String,
    val practiceType: Long,
    val testedPart: String?,
    val chosenAnswer: String?,
    val correctAnswer: String?,
    val answerMs: Long?,
    val partIndex: Long,
    val answerMode: String,
    val narrowed: Boolean = false
)

/** An answer logged as different from the correct one; a typed one may still be right. */
data class WrongReviewAnswer(
    val testedPart: String?,
    val chosenAnswer: String,
    val correctAnswer: String?
)

data class CardFirstReview(val key: SrsCardKey, val firstReview: Instant)

data class ReviewPassStats(val total: Long, val passes: Long)

data class ReviewHistoryStatItem(
    val key: String,
    val practiceTypeToDataMap: Map<Long, PracticeTypeData>
) {
    data class PracticeTypeData(val firstReview: Instant, val lastReview: Instant)
}

class StreakData(
    val start: LocalDate,
    val end: LocalDate,
    val length: Int
)

data class TextAnalysisData(
    val text: String,
    val timestamp: Instant,
    val translation: String,
    val annotatedTextJson: String
)