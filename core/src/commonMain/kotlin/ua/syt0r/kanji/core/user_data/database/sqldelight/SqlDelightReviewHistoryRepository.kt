package ua.syt0r.kanji.core.user_data.database.sqldelight

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.user_data.database.CardFirstReview
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerItem
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerRow
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryStatItem
import ua.syt0r.kanji.core.user_data.database.ReviewPassStats
import ua.syt0r.kanji.core.user_data.database.ReviewSessionKind
import ua.syt0r.kanji.core.user_data.database.StreakData
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.WrongReviewAnswer
import ua.syt0r.kanji.core.userdata.db.Review_history
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds


class SqlDelightReviewHistoryRepository(
    private val userDataDatabaseManager: UserDataDatabaseContract.Manager
) : ReviewHistoryRepository {

    override suspend fun addReview(
        item: ReviewHistoryItem,
        answers: List<ReviewAnswerItem>
    ): Unit = userDataDatabaseManager.writeTransaction {
        item.run {
            upsertReview(
                key = key,
                practice_type = practiceType,
                timestamp = timestamp.toEpochMilliseconds(),
                duration = duration.inWholeMilliseconds,
                grade = grade.toLong(),
                mistakes = mistakes.toLong(),
                deck_id = deckId,
                session_kind = sessionKind.dbValue
            )
            answers.forEach { answer ->
                upsertReviewAnswer(
                    timestamp = timestamp.toEpochMilliseconds(),
                    key = key,
                    practice_type = practiceType,
                    tested_part = answer.testedPart,
                    chosen_answer = answer.chosenAnswer,
                    correct_answer = answer.correctAnswer,
                    answer_ms = answer.answerDuration.inWholeMilliseconds,
                    part_index = answer.partIndex.toLong(),
                    answer_mode = answer.mode.dbValue,
                    narrowed = if (answer.narrowed) 1L else 0L
                )
            }
        }
    }

    override suspend fun getWrongAnswers(
        key: String,
        practiceType: Long
    ): List<WrongReviewAnswer> = userDataDatabaseManager.readTransaction {
        getWrongReviewAnswers(key, practiceType).executeAsList().map {
            WrongReviewAnswer(it.tested_part, it.chosen_answer!!, it.correct_answer)
        }
    }

    override suspend fun getWrongAnswersForPart(
        testedPart: String
    ): List<WrongReviewAnswer> = userDataDatabaseManager.readTransaction {
        getWrongReviewAnswersForPart(testedPart).executeAsList().map {
            WrongReviewAnswer(testedPart, it.chosen_answer!!, it.correct_answer)
        }
    }

    override suspend fun getRecentReviews(
        key: String,
        practiceType: Long,
        limit: Int
    ): List<ReviewHistoryItem> = userDataDatabaseManager.readTransaction {
        getRecentReviewsOfItem(key, practiceType, limit.toLong()).executeAsList().map {
            ReviewHistoryItem(
                key = it.key,
                practiceType = it.practice_type,
                timestamp = Instant.fromEpochMilliseconds(it.timestamp),
                duration = it.duration.milliseconds,
                grade = it.grade.toInt(),
                mistakes = it.mistakes.toInt(),
                deckId = it.deck_id
            )
        }
    }

    override suspend fun getPassStats(
        key: String,
        practiceType: Long
    ): ReviewPassStats = userDataDatabaseManager.readTransaction {
        getPassCountOfItem(key, practiceType).executeAsOne().let {
            ReviewPassStats(total = it.total, passes = it.passes ?: 0L)
        }
    }

    override suspend fun getReviews(
        start: Instant,
        end: Instant
    ): List<ReviewHistoryItem> = userDataDatabaseManager.readTransaction {
        getReviewHistory(start.toEpochMilliseconds(), end.toEpochMilliseconds())
            .executeAsList()
            .map { it.converted() }
    }

    override suspend fun getAnswers(
        start: Instant,
        end: Instant
    ): List<ReviewAnswerRow> = userDataDatabaseManager.readTransaction {
        getReviewAnswers(start.toEpochMilliseconds(), end.toEpochMilliseconds())
            .executeAsList()
            .map {
                ReviewAnswerRow(
                    timestamp = it.timestamp,
                    key = it.key,
                    practiceType = it.practice_type,
                    testedPart = it.tested_part,
                    chosenAnswer = it.chosen_answer,
                    correctAnswer = it.correct_answer,
                    answerMs = it.answer_ms,
                    partIndex = it.part_index,
                    answerMode = it.answer_mode,
                    narrowed = it.narrowed != 0L
                )
            }
    }

    override suspend fun getCardsFirstReviewedSince(
        since: Instant
    ): List<CardFirstReview> = userDataDatabaseManager.readTransaction {
        getCardsFirstReviewedSince(since.toEpochMilliseconds()).executeAsList().map {
            CardFirstReview(
                key = SrsCardKey(it.key, it.practice_type),
                firstReview = Instant.fromEpochMilliseconds(it.first_review!!)
            )
        }
    }

    override suspend fun getFirstReviewTime(
        key: String,
        practiceType: Long
    ): Instant? = userDataDatabaseManager.readTransaction {
        getFirstReview(key, practiceType)
            .executeAsOneOrNull()
            ?.converted()
            ?.timestamp
    }

    override suspend fun getDeckLastReview(
        deckId: Long,
        practiceTypes: List<Long>
    ): Instant? = userDataDatabaseManager.readTransaction {
        getLastDeckReview(deckId, practiceTypes).executeAsOneOrNull()?.MAX
            ?.let { Instant.fromEpochMilliseconds(it) }
    }

    override suspend fun getTotalReviewsCount(): Long = userDataDatabaseManager
        .readTransaction { getTotalReviewsCount().executeAsOne() }

    override suspend fun getTotalReviewCount(
        key: String,
        practiceType: Long
    ): Long = userDataDatabaseManager.readTransaction {
        getTotalReviewsCountOfType(key, practiceType).executeAsOne()
    }

    override suspend fun getUniqueReviewItemsCount(
        practiceTypes: List<Long>
    ): Long = userDataDatabaseManager.readTransaction {
        getUniqueReviewItemsCountForPracticeTypes(practiceTypes).executeAsOne()
    }

    override suspend fun getTotalPracticeTime(
        singleReviewDurationLimit: Long
    ): Duration = userDataDatabaseManager.readTransaction {
        getTotalReviewsDuration(singleReviewDurationLimit).executeAsOneOrNull()
            ?.SUM
            ?.milliseconds
            ?: Duration.ZERO
    }

    override suspend fun getStreaks(
        timeOffset: LocalTime
    ) = userDataDatabaseManager.readTransaction {
        val offsetMillis = timeOffset.toMillisecondOfDay().toLong()
        getReviewStreaks(offsetMillis).executeAsList()
            .mapNotNull {
                runCatching {
                    StreakData(
                        start = LocalDate.parse(it.start_date!!),
                        end = LocalDate.parse(it.end_date!!),
                        length = it.sequence_length.toInt()
                    )
                }.getOrElse { error ->
                    Logger.d("error")
                    null
                }

            }
    }

    override suspend fun getReviewHistoryStatsForKeys(
        keys: List<String>
    ): Map<String, ReviewHistoryStatItem> = userDataDatabaseManager.readTransaction {
        val timeDelimiter = "|"
        val practiceTypeDelimiter = ";"
        keys.chunked(500)
            .flatMap { getReviewHistoryStatsForKeys(it).executeAsList() }
            .associate {
                it.key to ReviewHistoryStatItem(
                    key = it.key,
                    practiceTypeToDataMap = it.ReviewData
                        ?.split(practiceTypeDelimiter)
                        ?.associate {
                            val values = it.split(timeDelimiter)
                            val practiceType = values[0].toLong()
                            practiceType to ReviewHistoryStatItem.PracticeTypeData(
                                firstReview = Instant.fromEpochMilliseconds(values[1].toLong()),
                                lastReview = Instant.fromEpochMilliseconds(values[2].toLong())
                            )
                        }
                        ?: emptyMap()
                )
            }
    }

    private fun Review_history.converted(): ReviewHistoryItem = ReviewHistoryItem(
        key = key,
        practiceType = practice_type,
        timestamp = Instant.fromEpochMilliseconds(timestamp),
        duration = duration.milliseconds,
        grade = grade.toInt(),
        mistakes = mistakes.toInt(),
        deckId = deck_id,
        sessionKind = ReviewSessionKind.fromDb(session_kind)
    )

}
