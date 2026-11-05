package ua.syt0r.kanji.core.user_data.database.migration

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.srs.fsrs.FsrsReviewRating
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract

/**
 * Recounts `fsrs_card.lapses`, which every review of a card in review used to increment whatever
 * the grade. Only `lapses` changes, so scheduling is unaffected.
 */
object UserDataDatabaseMigrationAfter13 : UserDataDatabaseContract.Migration {

    override val version: Long = 13

    override suspend fun execute(driver: SqlDriver) {
        val cards = driver.executeQuery(
            identifier = null,
            sql = "SELECT key, practice_type FROM fsrs_card;",
            mapper = {
                val list = mutableListOf<SrsCardKey>()
                while (it.next().value) list.add(SrsCardKey(it.getString(0)!!, it.getLong(1)!!))
                QueryResult.Value(list)
            },
            parameters = 0
        ).value

        val gradesByCard = driver.executeQuery(
            identifier = null,
            sql = "SELECT key, practice_type, grade FROM review_history ORDER BY timestamp;",
            mapper = {
                val map = mutableMapOf<SrsCardKey, MutableList<Int>>()
                while (it.next().value) {
                    val key = SrsCardKey(it.getString(0)!!, it.getLong(1)!!)
                    map.getOrPut(key) { mutableListOf() }.add(it.getLong(2)!!.toInt())
                }
                QueryResult.Value(map)
            },
            parameters = 0
        ).value

        cards.forEach { card ->
            driver.execute(
                identifier = null,
                sql = "UPDATE fsrs_card SET lapses = ? WHERE key = ? AND practice_type = ?;",
                parameters = 3
            ) {
                bindLong(0, countLapses(gradesByCard[card].orEmpty()).toLong())
                bindString(1, card.itemKey)
                bindLong(2, card.practiceType)
            }
        }
    }

    /** Replays grades, oldest first, through the card statuses of `DefaultFsrsScheduler`. */
    fun countLapses(grades: List<Int>): Int {
        var status = FsrsCardStatus.New
        var lapses = 0
        grades.forEach { grade ->
            when (status) {
                FsrsCardStatus.New -> status = when (grade) {
                    FsrsReviewRating.Easy.grade -> FsrsCardStatus.Review
                    else -> FsrsCardStatus.Learning
                }

                FsrsCardStatus.Learning,
                FsrsCardStatus.Relearning -> when (grade) {
                    FsrsReviewRating.Good.grade,
                    FsrsReviewRating.Easy.grade -> status = FsrsCardStatus.Review
                }

                FsrsCardStatus.Review -> if (grade == FsrsReviewRating.Again.grade) {
                    status = FsrsCardStatus.Relearning
                    lapses++
                }
            }
        }
        return lapses
    }

}
