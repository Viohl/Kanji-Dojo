import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeReadingDataUseCase
import java.lang.reflect.Proxy
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VocabReadingDataUseCaseTest {

    private val cards = listOf(
        SavedVocabCard(1, 1, VocabCardData(null, "もっと", "more", null)),
        SavedVocabCard(2, 1, VocabCardData(null, "ね", "isn't it", null)),
        SavedVocabCard(3, 1, VocabCardData("御飯", "ごはん", "rice", null)),
    )

    private inline fun <reified T : Any> fake(crossinline handler: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            handler(method.name)
        } as T

    private val vocabRepository = fake<VocabPracticeRepository> {
        when (it) {
            "getChangesFlow" -> MutableSharedFlow<Unit>()
            "getAllCards" -> cards
            else -> error("Unexpected call: $it")
        }
    }

    private val appDataRepository = fake<AppDataRepository> {
        when (it) {
            "getCharacterReadingsOfLength" -> listOf("た", "しょく", "めし")
            "getAlignedFurigana" -> buildFuriganaString { append("御飯", "ごはん") }
            else -> error("Unexpected call: $it")
        }
    }

    private val useCase = DefaultGetVocabPracticeReadingDataUseCase(
        vocabCardResolver = VocabCardResolver(vocabRepository, appDataRepository),
        appDataRepository = appDataRepository
    )

    private fun load(cardId: Long, showMeaning: Boolean = false) = runBlocking {
        useCase(VocabPracticeQueueItemDescriptor.ReadingPicker(cardId, 1, showMeaning))
    }

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    @Test
    fun kanaOnlyWordIsMeaningRecallWithTheMeaningHidden() {
        val data = assertIs<VocabPracticeItemData.Flashcard>(load(1))
        assertEquals("もっと", data.reading.compounds.joinToString("") { it.text })
        assertEquals(data.reading, data.hiddenReading)
        assertEquals("more", data.meaning)
        assertFalse(data.showMeaningInFront)

        val state = assertIs<MutableVocabReviewState.Flashcard>(
            data.toReviewState(kotlinx.coroutines.GlobalScope)
        )
        assertFalse(state.showAnswer.value, "The meaning must stay hidden until revealed")
    }

    @Test
    fun meaningStaysHiddenEvenWithTheShowMeaningOption() {
        val data = assertIs<VocabPracticeItemData.Flashcard>(load(1, showMeaning = true))
        assertFalse(data.showMeaningInFront)
    }

    @Test
    fun singleKanaWordIsMeaningRecallToo() {
        assertIs<VocabPracticeItemData.Flashcard>(load(2))
    }

    @Test
    fun wordWithKanjiIsStillAReadingQuestion() {
        val data = assertIs<VocabPracticeItemData.Reading>(load(3))
        assertEquals("御飯", data.testedPart)
        assertEquals("ごはん", data.correctAnswer)
        assertTrue(data.answers.contains("ごはん"))
    }

}
