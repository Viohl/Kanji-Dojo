import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ua.syt0r.kanji.core.app_data.StoredSentence
import ua.syt0r.kanji.core.folder_sync.SessionExportData
import ua.syt0r.kanji.core.folder_sync.buildSessionFileContent
import ua.syt0r.kanji.core.sentences.SentenceCandidate
import ua.syt0r.kanji.core.sentences.SentenceSrsManager
import ua.syt0r.kanji.core.srs.DailyLimitConfiguration
import ua.syt0r.kanji.core.srs.DailyLimitManager
import ua.syt0r.kanji.core.srs.PracticeLimit
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.CardFirstReview
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

class SentenceSessionTest {

    private val now = Instant.parse("2026-11-05T12:00:00Z")
    private val type = SrsPracticeType.SentenceReading.value

    private class Property<T>(private val value: T) : SuspendedProperty<T> {
        override val key = "fake"
        override val onModified: SharedFlow<T> = MutableSharedFlow()
        override suspend fun get() = value
        override suspend fun set(value: T) = Unit
        override suspend fun isModified() = false
        override suspend fun backup() = null
        override suspend fun restore(value: kotlinx.serialization.json.JsonPrimitive) = Unit
    }

    private fun card(dueIn: kotlin.time.Duration) = SrsCard(
        FsrsCard(
            status = FsrsCardStatus.Review,
            params = FsrsCardParams.Existing(5.0, 10.0, now - 5.days),
            interval = 5.days + dueIn,
            lapses = 0,
            repeats = 2
        )
    )

    private fun candidate(id: Long) = SentenceCandidate(StoredSentence(id, "sentence $id", "t", 3.0, ""), null, false)

    private fun manager(
        cards: Map<SrsCardKey, SrsCard>,
        suspended: List<Long> = emptyList(),
        firstReviewsToday: List<String> = emptyList(),
        reviewedToday: List<Pair<String, Long>> = emptyList(),
        newPerDay: Int = 5,
        dueLimit: Int? = null,
        candidates: List<Long> = emptyList()
    ): SentenceSrsManager {
        val loader = javaClass.classLoader
        val srs = Proxy.newProxyInstance(loader, arrayOf(SrsCardRepository::class.java)) { _, m, _ ->
            when (m.name) {
                "getAll" -> cards
                "getChangesFlow" -> MutableSharedFlow<Unit>()
                else -> error("Unexpected call: ${m.name}")
            }
        } as SrsCardRepository
        val history = Proxy.newProxyInstance(loader, arrayOf(ReviewHistoryRepository::class.java)) { _, m, _ ->
            when (m.name) {
                "getCardsFirstReviewedSince" -> firstReviewsToday.map { CardFirstReview(SrsCardKey(it, type), now) }
                "getReviews" -> reviewedToday.map { (key, practiceType) ->
                    ReviewHistoryItem(key, practiceType, now, 5.seconds, 3, 0, 0)
                }
                else -> error("Unexpected call: ${m.name}")
            }
        } as ReviewHistoryRepository
        val hidden = Proxy.newProxyInstance(loader, arrayOf(SuspendedSentenceRepository::class.java)) { _, m, _ ->
            when (m.name) {
                "getAll" -> suspended.map { it to 0L }
                "getChangesFlow" -> MutableSharedFlow<Unit>()
                else -> error("Unexpected call: ${m.name}")
            }
        } as SuspendedSentenceRepository
        val limits = object : DailyLimitManager {
            override val changesFlow: SharedFlow<Unit> = MutableSharedFlow()
            override suspend fun isEnabled() = dueLimit != null
            override suspend fun getConfiguration() =
                DailyLimitConfiguration(vocabCombinedLimit = PracticeLimit(new = 4, due = dueLimit ?: 60))
            override suspend fun update(isEnabled: Boolean, configuration: DailyLimitConfiguration) = Unit
        }
        val preferences = Proxy.newProxyInstance(loader, arrayOf(PreferencesContract.AppPreferences::class.java)) { _, m, _ ->
            when (m.name) {
                "getDailyResetTime" -> Property(LocalTime(4, 0))
                "getSentenceNewPerDay" -> Property(newPerDay)
                else -> error("Unexpected call: ${m.name}")
            }
        } as PreferencesContract.AppPreferences
        val time = object : TimeUtils {
            override fun now() = now
            override fun getCurrentTime() = error("unused")
        }
        return SentenceSrsManager(
            candidates = { candidates.map { candidate(it) } },
            candidateChanges = emptyFlow(),
            srsCardRepository = srs,
            reviewHistoryRepository = history,
            suspendedSentenceRepository = hidden,
            dailyLimitManager = limits,
            appPreferences = preferences,
            timeUtils = time
        )
    }

    private fun key(id: Long, practiceType: Long = type) = SrsCardKey(id.toString(), practiceType)

    @Test
    fun dueSentencesAreCardsWhoseDayHasComeAndNewOnesFillTheDailyAllowance() = runBlocking {
        val plan = manager(
            cards = mapOf(
                key(1) to card(dueIn = (-1).days),   // overdue
                key(2) to card(dueIn = 3.days),      // not yet
                key(3) to card(dueIn = 1.seconds),   // due later today
                key(9, practiceType = 10) to card(dueIn = (-1).days) // a word card
            ),
            candidates = listOf(10, 11, 12, 13, 14, 15, 16),
            newPerDay = 5
        ).getPlan()
        assertEquals(setOf(1L, 3L), plan.dueIds.toSet())
        assertEquals(listOf(10L, 11L, 12L, 13L, 14L), plan.newSentences.map { it.sentence.tatoebaId })
    }

    @Test
    fun newSentencesDoneTodayAreCountedAgainstTheAllowanceAndZeroMeansNone() = runBlocking {
        val cards = emptyMap<SrsCardKey, SrsCard>()
        val withTwoDone = manager(cards, firstReviewsToday = listOf("20", "21"), candidates = listOf(1, 2, 3, 4, 5, 6)).getPlan()
        assertEquals(3, withTwoDone.newCount)
        assertEquals(0, manager(cards, newPerDay = 0, candidates = listOf(1, 2)).getPlan().newCount)
        assertEquals(30, manager(cards, newPerDay = 30, candidates = (1L..40L).toList()).getPlan().newCount)
    }

    @Test
    fun hiddenSentencesAreNeverDueAndTheDueLimitCountsDueReviewsDoneToday() = runBlocking {
        val cards = mapOf(
            key(1) to card((-1).days), key(2) to card((-1).days), key(3) to card((-1).days), key(4) to card((-1).days)
        )
        assertEquals(setOf(2L, 3L, 4L), manager(cards, suspended = listOf(1)).getPlan().dueIds.toSet())
        // A limit of 3, with one due review already done today (two sentences reviewed, one of them new)
        val limited = manager(
            cards, dueLimit = 3, firstReviewsToday = listOf("99"),
            reviewedToday = listOf("98" to type, "99" to type, "7" to 10L)
        ).getPlan()
        assertEquals(2, limited.dueCount)
    }

    @Test
    fun sessionExportCarriesTheSentenceTextOnItsReviewLines() {
        val content = buildSessionFileContent(
            SessionExportData(
                startedAt = now, endedAt = now, appVersion = "1", dbVersion = 17,
                reviews = listOf(
                    ReviewHistoryItem("1234", type, now, 5.seconds, 3, 0, 0),
                    ReviewHistoryItem("5", 1, now, 5.seconds, 3, 0, 1)
                ),
                answers = emptyList(), cards = emptyList(), words = emptyMap(),
                sentences = mapOf("1234" to "駅で会いました。")
            )
        )
        val reviews = content.lines().filter { it.isNotBlank() }
            .map { Json.parseToJsonElement(it).jsonObject }
            .filter { it["kind"]?.jsonPrimitive?.content == "review" }
        assertEquals("1234", reviews[0]["key"]?.jsonPrimitive?.content)
        assertEquals("駅で会いました。", reviews[0]["sentence"]?.jsonPrimitive?.content)
        assertEquals(null, reviews[1]["sentence"])
    }
}
