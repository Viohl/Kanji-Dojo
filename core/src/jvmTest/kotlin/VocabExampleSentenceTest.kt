import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.Sentence
import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeFlashcardDataUseCase
import java.lang.reflect.Proxy
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class VocabExampleSentenceTest {

    private val cards = listOf(
        SavedVocabCard(1, 1, VocabCardData(null, "はし", "edge", null)),
        SavedVocabCard(2, 1, VocabCardData("橋", "はし", "bridge", 123)),
        SavedVocabCard(3, 1, VocabCardData(null, "ある", "to be", 456)),
    )

    private fun sentence(text: String) = Sentence(text, "translation", text.toFurigana())

    private val calls = mutableListOf<String>()
    private var curated: List<Sentence> = emptyList()
    private var searched: List<Sentence> = emptyList()
    private var lastEntryId: Long? = null

    private val vocabRepository = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(VocabPracticeRepository::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "getChangesFlow" -> MutableSharedFlow<Unit>()
            "getAllCards" -> cards
            else -> error("Unexpected call: ${method.name}")
        }
    } as VocabPracticeRepository

    private val appDataRepository = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(AppDataRepository::class.java)
    ) { _, method, args ->
        calls += method.name
        when (method.name) {
            "getExampleSentences" -> {
                lastEntryId = args[1] as Long?
                curated
            }
            "getSentencesWithText" -> searched
            "getWord", "getDetailedWord" -> null
            "getRadicalsInCharacter" -> emptyList<CharacterRadical>()
            "getAlignedFurigana" -> buildFuriganaString { append(args[0] as String, args[1] as String) }
            else -> error("Unexpected call: ${method.name}")
        }
    } as AppDataRepository

    private val useCase = DefaultGetVocabPracticeFlashcardDataUseCase(
        vocabCardResolver = VocabCardResolver(vocabRepository, appDataRepository),
        appDataRepository = appDataRepository
    )

    private fun load(cardId: Long) = runBlocking {
        useCase(VocabPracticeQueueItemDescriptor.Flashcard(cardId, 1, true))
    }

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    @Test
    fun dictionaryLinkedSentenceWinsOverTextSearch() {
        curated = listOf(sentence("橋を渡る。"))
        searched = listOf(sentence("関係ない文。"))

        val data = load(2)

        assertEquals("橋を渡る。", data.exampleSentence?.text)
        assertEquals(123L, lastEntryId)
        assertEquals(false, calls.contains("getSentencesWithText"))
    }

    @Test
    fun shortKanaWordWithoutLinkedSentencesGetsNone() {
        searched = listOf(sentence("橋の端を歩く。"))

        assertNull(load(1).exampleSentence)
        assertEquals(false, calls.contains("getSentencesWithText"))
    }

    @Test
    fun kanjiWordFallsBackToTextSearch() {
        searched = listOf(sentence("橋が古い。"))

        assertNotNull(load(2).exampleSentence)
        assertEquals(true, calls.contains("getSentencesWithText"))
    }

}
