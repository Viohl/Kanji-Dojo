import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import ua.syt0r.kanji.core.srs.DailyLimitConfiguration
import ua.syt0r.kanji.core.srs.DailyLimitManager
import ua.syt0r.kanji.core.srs.DefaultVocabSrsManager
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabDeckSettings
import ua.syt0r.kanji.core.srs.VocabDeckSettingsManager
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.findWordsWaitingOnKanji
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.suspended_property.SuspendedProperty
import ua.syt0r.kanji.core.user_data.database.LetterDeck
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabDeck
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

class VocabUnlockByKanjiTest {

    @kotlin.test.BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private val now = Instant.parse("2026-11-05T12:00:00Z")

    private class Property<T>(private val value: T) : SuspendedProperty<T> {
        override val key = "fake"
        override val onModified: SharedFlow<T> = MutableSharedFlow()
        override suspend fun get() = value
        override suspend fun set(value: T) = Unit
        override suspend fun isModified() = false
        override suspend fun backup() = null
        override suspend fun restore(value: kotlinx.serialization.json.JsonPrimitive) = Unit
    }

    private fun card(status: FsrsCardStatus) = SrsCard(
        FsrsCard(
            status = status,
            params = FsrsCardParams.Existing(5.0, 10.0, now - 2.days),
            interval = 30.days,
            lapses = 0,
            repeats = 3
        )
    )

    private fun word(id: Long, kanji: String?, kana: String) =
        SavedVocabCard(id, 1, VocabCardData(kanji, kana, "meaning", null))

    private val words = listOf(
        word(1, "飲む", "のむ"),
        word(2, "食べる", "たべる"),
        word(3, "犬", "いぬ"),
        word(4, null, "ねこ"),
        word(5, "飲食", "いんしょく")
    )

    private fun manager(
        settings: VocabDeckSettings,
        cards: Map<SrsCardKey, SrsCard>
    ): DefaultVocabSrsManager {
        val loader = javaClass.classLoader
        val vocab = Proxy.newProxyInstance(loader, arrayOf(VocabPracticeRepository::class.java)) { _, method, _ ->
            when (method.name) {
                "getChangesFlow" -> MutableSharedFlow<Unit>()
                "getDecks" -> listOf(VocabDeck(1, "Deck", 0))
                "getCardIdList" -> words.map { it.cardId }
                "getAllCards" -> words
                else -> error("Unexpected call: ${method.name}")
            }
        } as VocabPracticeRepository
        val letters = Proxy.newProxyInstance(loader, arrayOf(LetterPracticeRepository::class.java)) { _, method, _ ->
            when (method.name) {
                "getChangesFlow" -> MutableSharedFlow<Unit>()
                "getDecks" -> listOf(LetterDeck(1, "Kanji", 0))
                "getDeckCharacters" -> listOf("飲", "食")
                else -> error("Unexpected call: ${method.name}")
            }
        } as LetterPracticeRepository
        val history = Proxy.newProxyInstance(loader, arrayOf(ReviewHistoryRepository::class.java)) { _, method, _ ->
            when (method.name) {
                "getReviewHistoryStatsForKeys" -> emptyMap<String, Any>()
                else -> error("Unexpected call: ${method.name}")
            }
        } as ReviewHistoryRepository
        val preferences = Proxy.newProxyInstance(
            loader, arrayOf(PreferencesContract.AppPreferences::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getDailyResetTime" -> Property(LocalTime(4, 0))
                "getVocabDashboardSortByTime" -> Property(false)
                else -> error("Unexpected call: ${method.name}")
            }
        } as PreferencesContract.AppPreferences
        val srsCards = object : SrsCardRepository {
            override val changesFlow: SharedFlow<Unit> = MutableSharedFlow()
            override suspend fun get(key: SrsCardKey) = cards[key]
            override suspend fun getAll() = cards
            override suspend fun update(key: SrsCardKey, card: SrsCard) = Unit
            override suspend fun undoReview(key: SrsCardKey, previousCard: SrsCard, reviewTimestamp: Instant) = Unit
        }
        val limits = object : DailyLimitManager {
            override val changesFlow: SharedFlow<Unit> = MutableSharedFlow()
            override suspend fun isEnabled() = false
            override suspend fun getConfiguration() = DailyLimitConfiguration()
            override suspend fun update(isEnabled: Boolean, configuration: DailyLimitConfiguration) = Unit
        }
        val deckSettings = object : VocabDeckSettingsManager {
            override val changesFlow: SharedFlow<Unit> = MutableSharedFlow()
            override suspend fun getAll() = mapOf(1L to settings)
            override suspend fun get(deckId: Long) = settings
            override suspend fun update(deckId: Long, settings: VocabDeckSettings) = Unit
        }
        return DefaultVocabSrsManager(
            practiceRepository = vocab,
            srsCardRepository = srsCards,
            dailyLimitManager = limits,
            timeUtils = FakeTimeUtils(now),
            appPreferences = preferences,
            reviewHistoryRepository = history,
            deckSettingsManager = deckSettings,
            letterPracticeRepository = letters,
            coroutineScope = CoroutineScope(Dispatchers.Unconfined)
        )
    }

    private fun kanjiCard(kanji: String, status: FsrsCardStatus) =
        SrsCardKey(kanji, SrsPracticeType.LetterReading.value) to card(status)

    private val known = mapOf(
        kanjiCard("食", FsrsCardStatus.Review),
        kanjiCard("飲", FsrsCardStatus.Learning) // reviewed, but not yet known
    )

    private fun progress(settings: VocabDeckSettings, cards: Map<SrsCardKey, SrsCard> = known) = runBlocking {
        manager(settings, cards).getDeck(1).progressMap
    }

    @Test
    fun withTheOptionOffEveryNewWordIsOffered() {
        val flashcard = progress(VocabDeckSettings()).getValue(VocabPracticeType.Flashcard)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), flashcard.dailyNew)
        assertEquals(emptyMap(), flashcard.waitingOnKanji)
    }

    @Test
    fun aNewWordWaitsUntilItsKanjiAreKnownAndKanjiOutsideMyDecksDoNotBlock() {
        val flashcard = progress(VocabDeckSettings(unlockByKanji = true)).getValue(VocabPracticeType.Flashcard)
        // 飲 is only learning; 食 is known; 犬 is in no letter deck; ねこ has no kanji
        assertEquals(listOf(2L, 3L, 4L), flashcard.dailyNew)
        assertEquals(mapOf(1L to listOf("飲"), 5L to listOf("飲")), flashcard.waitingOnKanji)
    }

    @Test
    fun theSecondOptionMakesKanjiNotInMyDecksBlockToo() {
        val settings = VocabDeckSettings(unlockByKanji = true, unlockIncludeUnlistedKanji = true)
        val flashcard = progress(settings).getValue(VocabPracticeType.Flashcard)
        assertEquals(listOf(2L, 4L), flashcard.dailyNew)
        assertEquals(setOf(1L, 3L, 5L), flashcard.waitingOnKanji.keys)
        assertEquals(listOf("犬"), flashcard.waitingOnKanji[3L])
    }

    @Test
    fun aKanjiTurnsKnownOnceItsReadingCardIsInReview() {
        val cards = known + kanjiCard("飲", FsrsCardStatus.Review)
        val flashcard = progress(VocabDeckSettings(unlockByKanji = true), cards).getValue(VocabPracticeType.Flashcard)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), flashcard.dailyNew)
    }

    @Test
    fun aWordAlreadyStartedInAnyModeIsNotHeldBackInTheOthers() {
        val started = known + (SrsCardKey("1", SrsPracticeType.VocabFlashcard.value) to card(FsrsCardStatus.Learning))
        val reading = progress(VocabDeckSettings(unlockByKanji = true), started)
            .getValue(VocabPracticeType.ReadingPicker)
        assertEquals(true, 1L in reading.dailyNew)
        assertEquals(false, 5L in reading.dailyNew)
    }

    @Test
    fun theRuleIsPureOverWrittenFormsAndKanjiSets() {
        val waiting = findWordsWaitingOnKanji(
            words = mapOf(1L to "言葉", 2L to null, 3L to "日々"),
            startedWords = emptySet(),
            knownKanji = setOf("日"),
            kanjiInLetterDecks = setOf("言", "葉", "日"),
            includeKanjiNotInDecks = false
        )
        assertEquals(mapOf(1L to listOf("言", "葉")), waiting)
    }
}
