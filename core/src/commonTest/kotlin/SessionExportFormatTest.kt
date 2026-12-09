import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.Instant
import kotlinx.datetime.UtcOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ua.syt0r.kanji.core.folder_sync.SessionExportCard
import ua.syt0r.kanji.core.folder_sync.SessionExportData
import ua.syt0r.kanji.core.folder_sync.SessionExportWord
import ua.syt0r.kanji.core.folder_sync.buildSessionFileContent
import ua.syt0r.kanji.core.folder_sync.sessionFileName
import ua.syt0r.kanji.core.user_data.database.ReviewSessionKind
import ua.syt0r.kanji.core.folder_sync.sessionFilesToDelete
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerRow
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

class SessionExportFormatTest {

    private val zone = FixedOffsetTimeZone(UtcOffset(hours = 13))
    private val start = Instant.parse("2026-11-05T09:52:00Z")
    private val end = Instant.parse("2026-11-05T10:02:03Z")

    private val wordReview = ReviewHistoryItem(
        key = "42",
        practiceType = 11,
        timestamp = Instant.fromEpochMilliseconds(1_800_000_000_500),
        duration = 1_500.milliseconds,
        grade = 2,
        mistakes = 1,
        deckId = 3
    )
    private val letterReview = wordReview.copy(
        key = "後",
        practiceType = 1,
        timestamp = Instant.fromEpochMilliseconds(1_800_000_000_000),
        mistakes = 0
    )

    private fun card(key: String, practiceType: Long) = SessionExportCard(
        key = key,
        practiceType = practiceType,
        status = 2,
        stability = 1.5,
        difficulty = 4.25,
        lapses = 1,
        repeats = 6,
        lastReview = 1_800_000_000_500,
        interval = 86_400_000
    )

    private val data = SessionExportData(
        startedAt = start,
        endedAt = end,
        appVersion = "2.2.1",
        dbVersion = 16,
        reviews = listOf(wordReview, letterReview),
        answers = listOf(
            ReviewAnswerRow(1_800_000_000_500, "42", 11, "飲", null, "の", 900, 1, "typed"),
            ReviewAnswerRow(1_800_000_000_500, "42", 11, "飲", "いん", "の", 600, 0, "pick", narrowed = true),
            // An undone review's row, if one were ever left behind
            ReviewAnswerRow(1_700_000_000_000, "42", 11, "飲", "いん", "の", 600, 0, "pick")
        ),
        cards = listOf(card("42", 11), card("後", 1)),
        words = mapOf("42" to SessionExportWord(1169870, "飲む", "のむ", "to drink"))
    )

    private fun lines(): List<JsonObject> {
        val content = buildSessionFileContent(data, zone)
        assertTrue(content.endsWith("\n"))
        return content.trimEnd('\n').split("\n").map { Json.parseToJsonElement(it).jsonObject }
    }

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content

    @Test
    fun firstLineDescribesTheSession() {
        assertEquals(
            mapOf(
                "kind" to "session",
                "started_at" to "2026-11-05T22:52:00+13:00",
                "ended_at" to "2026-11-05T23:02:03+13:00",
                "app_version" to "2.2.1",
                "db_version" to "16",
                "session_kind" to "single"
            ),
            lines().first().mapValues { it.value.jsonPrimitive.content }
        )
    }

    @Test
    fun aMixedReviewIsMarkedOnTheSessionAndEachReview() {
        val mixed = data.copy(
            reviews = data.reviews.map { it.copy(sessionKind = ReviewSessionKind.Mixed) }
        )
        val lines = buildSessionFileContent(mixed, zone).trimEnd('\n').split("\n")
            .map { Json.parseToJsonElement(it).jsonObject }
        assertEquals("mixed", lines.first().string("session_kind"))
        assertEquals(
            listOf("mixed", "mixed"),
            lines.filter { it.string("kind") == "review" }.map { it.string("session_kind") }
        )
    }

    @Test
    fun linesComeInContractOrder() {
        assertEquals(
            listOf("session", "review", "review", "answer", "answer", "card", "card"),
            lines().map { it.string("kind") }
        )
    }

    @Test
    fun reviewLinesHaveContractFields() {
        val reviews = lines().filter { it.string("kind") == "review" }
        val letter = reviews[0]
        assertEquals(
            setOf("kind", "timestamp", "key", "practice_type", "grade", "duration", "mistakes", "deck_id", "session_kind"),
            letter.keys
        )
        assertEquals("後", letter.string("key"))

        val word = reviews[1]
        assertEquals(
            mapOf(
                "kind" to "review",
                "timestamp" to "1800000000500",
                "key" to "42",
                "practice_type" to "11",
                "grade" to "2",
                "duration" to "1500",
                "mistakes" to "1",
                "deck_id" to "3",
                "session_kind" to "single",
                "word_id" to "1169870",
                "kanji" to "飲む",
                "kana" to "のむ",
                "meaning" to "to drink"
            ),
            word.mapValues { it.value.jsonPrimitive.content }
        )
    }

    @Test
    fun answerLinesHaveEveryColumnIncludingNulls() {
        val answers = lines().filter { it.string("kind") == "answer" }
        assertEquals(listOf("0", "1"), answers.map { it.string("part_index") })
        val dontKnow = answers[1]
        assertEquals(
            setOf(
                "kind", "timestamp", "key", "practice_type", "tested_part", "chosen_answer",
                "correct_answer", "answer_ms", "part_index", "answer_mode", "narrowed"
            ),
            dontKnow.keys
        )
        assertEquals(JsonNull, dontKnow["chosen_answer"])
        assertEquals("typed", dontKnow.string("answer_mode"))
        assertEquals(listOf("true", "false"), answers.map { it.string("narrowed") })
    }

    @Test
    fun cardLinesHaveContractFieldsAndWordsCarryDeckEntry() {
        val cards = lines().filter { it.string("kind") == "card" }
        assertEquals(
            mapOf(
                "kind" to "card",
                "key" to "42",
                "practice_type" to "11",
                "status" to "2",
                "stability" to "1.5",
                "difficulty" to "4.25",
                "lapses" to "1",
                "repeats" to "6",
                "last_review" to "1800000000500",
                "interval" to "86400000",
                "word_id" to "1169870",
                "kanji" to "飲む",
                "kana" to "のむ",
                "meaning" to "to drink"
            ),
            cards[0].mapValues { it.value.jsonPrimitive.content }
        )
        assertFalse("word_id" in cards[1].keys)
    }

    @Test
    fun wordWithoutKanjiOrDeckEntryStillHasItsFields() {
        val content = buildSessionFileContent(
            data.copy(reviews = listOf(wordReview), answers = emptyList(), cards = emptyList(), words = emptyMap()),
            zone
        )
        val review = Json.parseToJsonElement(content.trimEnd('\n').split("\n")[1]).jsonObject
        listOf("word_id", "kanji", "kana", "meaning").forEach { assertEquals(JsonNull, review[it]) }
    }

    @Test
    fun fileNameUsesLocalEndTime() {
        assertEquals("20261105-230203-0af3.jsonl", sessionFileName(end, "0af3", zone))
    }

    @Test
    fun onlyOwnFilesOlderThanSixtyDaysAreDeleted() {
        val now = Instant.parse("2026-11-05T10:00:00Z")
        val old = sessionFileName(now - 61.days, "aaaa", zone)
        val recent = sessionFileName(now - 59.days, "bbbb", zone)
        assertEquals(
            listOf(old, "$recent.tmp"),
            sessionFilesToDelete(
                listOf(old, recent, "$recent.tmp", "notes.jsonl", "20200101-000000-zzzz.jsonl", "20200101-000000-abcd.json"),
                now,
                zone
            )
        )
    }

}
