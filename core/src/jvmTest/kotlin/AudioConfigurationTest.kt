import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.user_data.preferences.DataStorePreferencesManager
import ua.syt0r.kanji.core.user_data.preferences.DefaultUserPreferencesMigrationManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.ScreenLetterPracticeType
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.DefaultGetLetterPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.DefaultUpdateLetterPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQueueDataUseCase
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.random.Random

/** The audio switches on the Configuration page are the ones in Settings and on kana cards. */
class AudioConfigurationTest {

    private val directory: File = Files.createTempDirectory("kd-audio-test").toFile()
    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var fixture: PracticeQueueFixture
    private lateinit var preferences: PreferencesContract.PracticePreferences

    private val spoken = CopyOnWriteArrayList<String>()
    private val speech = object : JapaneseSpeech {
        override val isAvailable = MutableStateFlow(true)
        override fun speak(text: String) { spoken += text }
        override fun refresh() = Unit
    }

    private val analytics = object : AnalyticsManager {
        override fun setAnalyticsEnabled(enabled: Boolean) = Unit
        override fun setScreen(screenName: String) = Unit
        override fun sendEvent(eventName: String, parametersBuilder: MutableMap<String, Any>.() -> Unit) = Unit
    }

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        fixture = PracticeQueueFixture(Instant.fromEpochMilliseconds(1_800_000_000_000))
        val dataStore = PreferenceDataStoreFactory.create(
            migrations = DefaultUserPreferencesMigrationManager.DefaultMigrations,
            scope = dataStoreScope,
            produceFile = { File(directory, "audio.preferences_pb") }
        )
        preferences = DataStorePreferencesManager(
            dataStore = dataStore,
            timeUtils = fixture.timeUtils,
            migrationManager = DefaultUserPreferencesMigrationManager(dataStore)
        ).practicePreferences
    }

    @AfterTest
    fun tearDown() {
        fixture.scope.cancel()
        dataStoreScope.cancel()
        directory.deleteRecursively()
    }

    private fun words(type: ScreenVocabPracticeType) =
        VocabPracticeScreenConfiguration(listOf(VocabPracticeScreenConfiguration.Card(1, 1)), type)

    private suspend fun vocabPage(type: ScreenVocabPracticeType): Pair<VocabPracticeViewModel, ScreenState.Configuration> {
        val viewModel = VocabPracticeViewModel(
            viewModelScope = fixture.scope,
            practicePreferences = preferences,
            getConfigurationUseCase = DefaultGetVocabPracticeConfigurationUseCase(preferences),
            getQueueDataUseCase = object : GetVocabPracticeQueueDataUseCase {
                override suspend fun invoke(
                    configuration: VocabPracticeScreenConfiguration,
                    configuratedState: ScreenState.Configuration
                ) = listOf(VocabPracticeQueueItemDescriptor.ReadingPicker(1, 1, showMeaning = true))
            },
            practiceQueue = vocabReadingQueue(fixture, { twoPartReadingData() }, Random.Default),
            analyticsManager = analytics,
            speech = speech
        )
        viewModel.initialize(words(type))
        return viewModel to viewModel.waitFor<ScreenState.Configuration>()
    }

    private suspend inline fun <reified T : ScreenState> VocabPracticeViewModel.waitFor(): T =
        withTimeout(5_000) { state.first { it is T } as T }

    /** Starts from the page and answers the word, whose reading is しつもん. */
    private suspend fun VocabPracticeViewModel.answerWord() {
        configure()
        val review = waitFor<ScreenState.Review>()
        submitReadingPickerAnswer("しつ")
        submitReadingPickerAnswer("もん")
        assertTrue((review.state.value.reviewState as VocabReviewState.Reading).isRevealed.value)
    }

    @Test
    fun everyWordTypeThatPlaysAudioShowsTheSettingAsItStands(): Unit = runBlocking {
        listOf(false, true).forEach { saved ->
            preferences.vocabAutoPlayAudio.set(saved)
            ScreenVocabPracticeType.entries.forEach { type ->
                val page = DefaultGetVocabPracticeConfigurationUseCase(preferences)(words(type))
                // Writing has no audio of its own, so a switch there would do nothing
                val expected = saved.takeUnless { type == ScreenVocabPracticeType.Writing }
                assertEquals(expected, page.playAudio?.value, "$type")
            }
        }
    }

    @Test
    fun turnedOnOnThePageTheWordIsSpokenOnceAnswered(): Unit = runBlocking {
        val (viewModel, page) = vocabPage(ScreenVocabPracticeType.ReadingPicker)
        val switch = assertNotNull(page.playAudio)
        assertFalse(switch.value)
        switch.value = true
        viewModel.answerWord()
        fixture.waitUntil { spoken.isNotEmpty() }
        assertEquals(listOf("しつもん"), spoken.toList())
        assertTrue(preferences.vocabAutoPlayAudio.get())
    }

    @Test
    fun turnedOffOnThePageNothingIsSpoken(): Unit = runBlocking {
        preferences.vocabAutoPlayAudio.set(true)
        val (viewModel, page) = vocabPage(ScreenVocabPracticeType.ReadingPicker)
        assertNotNull(page.playAudio).value = false
        viewModel.answerWord()
        kotlinx.coroutines.delay(300)
        assertEquals(emptyList(), spoken.toList())
        assertFalse(preferences.vocabAutoPlayAudio.get())
    }

    @Test
    fun startingWordWritingLeavesTheSettingAlone(): Unit = runBlocking {
        preferences.vocabAutoPlayAudio.set(true)
        val (viewModel, page) = vocabPage(ScreenVocabPracticeType.Writing)
        assertNull(page.playAudio)
        viewModel.configure()
        viewModel.waitFor<ScreenState.Review>()
        assertTrue(preferences.vocabAutoPlayAudio.get())
    }

    @Test
    fun kanaDecksShowTheKanaSwitchAndKanjiDecksDoNot(): Unit = runBlocking {
        val getPage = DefaultGetLetterPracticeConfigurationUseCase(preferences, fixture.srsCardRepository)
        val save = DefaultUpdateLetterPracticeConfigurationUseCase(preferences)
        ScreenLetterPracticeType.entries.forEach { type ->
            fun letters(vararg letters: String) = LetterPracticeScreenConfiguration(
                type, letters.map { LetterPracticeScreenConfiguration.Card(it, 1) }
            )

            preferences.kanaAutoPlay.set(true)
            val kana = getPage(letters("か", "キ"))
            val switch = assertNotNull(kana.kanaAutoPlay, "$type")
            assertTrue(switch.value)
            switch.value = false
            save(kana)
            assertFalse(preferences.kanaAutoPlay.get())

            val kanji = getPage(letters("山", "川"))
            assertNull(kanji.kanaAutoPlay, "$type")
            save(kanji)
            assertFalse(preferences.kanaAutoPlay.get())

            assertNotNull(getPage(letters("山", "か")).kanaAutoPlay, "$type, mixed deck")
        }
    }

}
