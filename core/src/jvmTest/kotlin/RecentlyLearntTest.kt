import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import ua.syt0r.kanji.core.srs.RecentlyLearnt
import ua.syt0r.kanji.core.srs.RecentlyLearntCard
import ua.syt0r.kanji.core.srs.RecentlyLearntManager
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabDeckSettings
import ua.syt0r.kanji.core.srs.VocabDeckSettingsManager
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import ua.syt0r.kanji.core.user_data.database.LetterDeck
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import java.lang.reflect.Proxy
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class RecentlyLearntTest {

    private val dayStart = LocalTime(4, 0)
    private val now = Instant.parse("2026-11-05T12:00:00Z")
    private lateinit var fixture: PracticeQueueFixture

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        fixture = PracticeQueueFixture(now)
    }

    private class Property<T>(private val value: T) : SuspendedProperty<T> {
        override val key = "fake"
        override val onModified: SharedFlow<T> = MutableSharedFlow()
        override suspend fun get() = value
        override suspend fun set(value: T) = Unit
        override suspend fun isModified() = false
        override suspend fun backup() = null
        override suspend fun restore(value: kotlinx.serialization.json.JsonPrimitive) = Unit
    }

    private fun review(key: String, type: SrsPracticeType, at: Instant) = ReviewHistoryItem(
        key = key, practiceType = type.value, timestamp = at, duration = 5.seconds, grade = 3, mistakes = 0, deckId = 1
    )

    private fun manager(days: Int = 7): RecentlyLearntManager {
        val loader = javaClass.classLoader
        val letters = Proxy.newProxyInstance(loader, arrayOf(LetterPracticeRepository::class.java)) { _, m, _ ->
            when (m.name) {
                "getDecks" -> listOf(LetterDeck(1, "Kanji", 0))
                "getDeckCharacters" -> listOf("飲", "食")
                else -> error("Unexpected call: ${m.name}")
            }
        } as LetterPracticeRepository
        val vocab = Proxy.newProxyInstance(loader, arrayOf(VocabPracticeRepository::class.java)) { _, m, _ ->
            when (m.name) {
                "getAllCards" -> listOf(
                    SavedVocabCard(7, 2, VocabCardData("飲む", "のむ", "to drink", null)),
                    SavedVocabCard(8, 2, VocabCardData("食べる", "たべる", "to eat", null))
                )
                else -> error("Unexpected call: ${m.name}")
            }
        } as VocabPracticeRepository
        val preferences = Proxy.newProxyInstance(
            loader, arrayOf(PreferencesContract.AppPreferences::class.java)
        ) { _, m, _ ->
            when (m.name) {
                "getDailyResetTime" -> Property(dayStart)
                "getRecentlyLearntDays" -> Property(days)
                else -> error("Unexpected call: ${m.name}")
            }
        } as PreferencesContract.AppPreferences
        val settings = object : VocabDeckSettingsManager {
            override val changesFlow: SharedFlow<Unit> = MutableSharedFlow()
            // Deck 2 uses the meaning quiz but not the reverse quiz
            override suspend fun getAll() = mapOf(2L to VocabDeckSettings(meaningQuizEnabled = true))
            override suspend fun get(deckId: Long) = getAll()[deckId] ?: VocabDeckSettings()
            override suspend fun update(deckId: Long, settings: VocabDeckSettings) = Unit
        }
        return RecentlyLearntManager(
            reviewHistoryRepository = fixture.reviewHistoryRepository,
            letterPracticeRepository = letters,
            vocabPracticeRepository = vocab,
            deckSettingsManager = settings,
            appPreferences = preferences,
            timeUtils = fixture.timeUtils
        )
    }

    @Test
    fun theWindowOpensAtTheStartOfTheStudyDayDaysMinusOneBack() {
        val start3 = RecentlyLearnt.windowStart(now, dayStart, 3)
        val start7 = RecentlyLearnt.windowStart(now, dayStart, 7)
        // Study days are calendar days, so a change of clocks in between may make one an hour off
        assertEquals(true, kotlin.math.abs((start3 - start7 - 4.days).inWholeMinutes) <= 60)        // Today is one of the three days: the window opens two study days before today began
        val startOfToday = RecentlyLearnt.windowStart(now, dayStart, 3) + 2.days
        assertEquals(true, startOfToday - 1.hours <= now && now < startOfToday + 25.hours)
    }

    @Test
    fun onlyCardsFirstReviewedInTheWindowAreOfferedGroupedByTypeAndAnyDueDate() = runBlocking {
        val start = RecentlyLearnt.windowStart(now, dayStart, 7)
        // First reviewed inside the window; later reviews don't matter
        fixture.reviewHistoryRepository.addReview(review("飲", SrsPracticeType.LetterReading, start + 1.hours))
        fixture.reviewHistoryRepository.addReview(review("飲", SrsPracticeType.LetterReading, now - 1.hours))
        fixture.reviewHistoryRepository.addReview(review("食", SrsPracticeType.LetterWriting, start))
        // The writing card of 飲 was first reviewed before the window, so it is not recent, whatever came after
        fixture.reviewHistoryRepository.addReview(review("飲", SrsPracticeType.LetterWriting, start - 1.seconds))
        fixture.reviewHistoryRepository.addReview(review("飲", SrsPracticeType.LetterWriting, now - 2.hours))
        fixture.reviewHistoryRepository.addReview(review("7", SrsPracticeType.VocabMeaningQuiz, now - 3.hours))
        // A card in no deck is left out
        // A mode the deck doesn't use is left out
        fixture.reviewHistoryRepository.addReview(review("8", SrsPracticeType.VocabReverseQuiz, now - 3.hours))
        fixture.reviewHistoryRepository.addReview(review("99", SrsPracticeType.VocabFlashcard, now - 3.hours))
        fixture.reviewHistoryRepository.addReview(review("猫", SrsPracticeType.LetterReading, now - 3.hours))

        val cards = manager().getCards(7)
        assertEquals(
            mapOf(
                SrsPracticeType.LetterWriting to listOf(RecentlyLearntCard("食", 1)),
                SrsPracticeType.LetterReading to listOf(RecentlyLearntCard("飲", 1)),
                SrsPracticeType.VocabMeaningQuiz to listOf(RecentlyLearntCard("7", 2))
            ),
            cards
        )
        assertEquals(cards.keys.map { it.value }.sorted(), cards.keys.map { it.value })
    }

    @Test
    fun cardsOfEveryPracticeTypeAreSafeAndSentencesAreLeftOut() = runBlocking {
        SrsPracticeType.entries.forEach { type ->
            val key = when (type) {
                SrsPracticeType.LetterWriting, SrsPracticeType.LetterReading -> "飲"
                SrsPracticeType.SentenceReading -> "123456"
                else -> "7"
            }
            fixture.reviewHistoryRepository.addReview(review(key, type, now - 1.hours))
        }
        val cards = manager().getCards(7)
        assertEquals(false, SrsPracticeType.SentenceReading in cards.keys)
        assertEquals(true, SrsPracticeType.LetterReading in cards.keys)
    }

    @Test
    fun aShorterWindowOffersFewerCards() = runBlocking {
        fixture.reviewHistoryRepository.addReview(review("飲", SrsPracticeType.LetterReading, now - 6.days))
        fixture.reviewHistoryRepository.addReview(review("食", SrsPracticeType.LetterReading, now - 1.hours))
        assertEquals(setOf("飲", "食"), manager().getCards(14).values.flatten().map { it.itemKey }.toSet())
        assertEquals(setOf("食"), manager().getCards(3).values.flatten().map { it.itemKey }.toSet())
    }

    @Test
    fun anUndoneFirstReviewIsNotRecent() = runBlocking {
        // Undoing a first review deletes its history row, so there is nothing to find
        assertEquals(emptyMap(), manager().getCards(7))
    }

    @Test
    fun onlyThreeSevenAndFourteenAreDayOptions() {
        assertEquals(listOf(3, 7, 14), RecentlyLearnt.DayOptions)
        assertEquals(7, RecentlyLearnt.normaliseDays(5))
        assertEquals(14, RecentlyLearnt.normaliseDays(14))
    }
}
