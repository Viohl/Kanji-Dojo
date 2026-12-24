import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.OnReadingDisplay
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.isHiraganaReading
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.database.WrongReviewAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.OnReadingDisplayLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.ReadingKindsLoader
import java.io.File
import java.lang.reflect.Proxy
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The reading picker with "On readings in katakana" on, for real words from the bundled dictionary:
 * what is shown changes, and nothing that is stored or generated does.
 */
class OnReadingDisplayDictionaryTest {

    private val file = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private fun load(kanji: String, kana: String, katakana: Boolean, tellKinds: Boolean = false): VocabPracticeItemData.Reading {
        assumeTrue(file.isFile) { "No bundled dictionary at $file" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}?open_mode=1")
        val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))

        val vocab = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(VocabPracticeRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getChangesFlow" -> MutableSharedFlow<Unit>()
                "getAllCards" -> listOf(SavedVocabCard(1, 1, VocabCardData(kanji, kana, "meaning", null)))
                else -> error("Unexpected call: ${method.name}")
            }
        } as VocabPracticeRepository

        val history = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(ReviewHistoryRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getWrongAnswers" -> emptyList<WrongReviewAnswer>()
                else -> error("Unexpected call: ${method.name}")
            }
        } as ReviewHistoryRepository

        val useCase = DefaultGetVocabPracticeReadingDataUseCase(
            vocabCardResolver = VocabCardResolver(vocab, appData),
            appDataRepository = appData,
            reviewHistoryRepository = history,
            displayLoader = if (katakana) {
                OnReadingDisplayLoader { OnReadingDisplay(it, appData.getReadingOrigins(it)) }
            } else {
                OnReadingDisplayLoader.AsStored
            },
            readingKindsLoader = if (tellKinds) {
                ReadingKindsLoader { appData.getReadingOrigins(it) }
            } else {
                ReadingKindsLoader.Off
            }
        )
        return runBlocking {
            useCase(VocabPracticeQueueItemDescriptor.ReadingPicker(1, 1, false)) as VocabPracticeItemData.Reading
        }.also { driver.close() }
    }

    private fun VocabPracticeItemData.Reading.stored() =
        Triple(revealedReading, parts.map { it.copy(answers = it.answers.sorted()) }, speechText)

    @Test
    fun storedDataAndOptionsAreTheSameEitherWay() {
        listOf("授業" to "じゅぎょう", "重箱" to "じゅうばこ", "手紙" to "てがみ", "今日" to "きょう")
            .forEach { (kanji, kana) ->
                val off = load(kanji, kana, katakana = false)
                val on = load(kanji, kana, katakana = true)
                assertEquals(off.stored(), on.stored(), kanji)
                on.parts.forEach { part ->
                    assertTrue(part.answers.all { it.isHiraganaReading() }, "$part")
                }
            }
    }

    @Test
    fun jugyouIsShownInKatakanaAndAnsweredInHiragana() {
        val state = load("授業", "じゅぎょう", katakana = true)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading

        val first = state.currentPart.value
        assertEquals("じゅ", first.correctAnswer)
        // Every option of an on part is shown in katakana, the wrong ones included
        first.answers.forEach { assertEquals(it.hiraganaToKatakana(), state.shownAnswer(first, it)) }

        val answer = state.answerCurrentPart("じゅ")!!
        assertTrue(answer.isCorrect)
        assertEquals("じゅ", answer.answer)
        assertEquals("ジュ", state.displayReading.value.compounds[0].annotation)

        state.answerCurrentPart(state.currentPart.value.correctAnswer)
        assertEquals(listOf("ジュ", "ギョウ"), state.displayReading.value.compounds.map { it.annotation })
        assertEquals(listOf("じゅ", "ぎょう"), state.partAnswers.value.map { it.answer })
        assertEquals("じゅぎょう", state.speechText)
    }

    @Test
    fun juubakoShowsOnlyItsOnPartInKatakana() {
        val state = load("重箱", "じゅうばこ", katakana = true)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        val second = state.parts[1]
        second.answers.forEach { assertEquals(it, state.shownAnswer(second, it)) }
        state.parts.forEach { state.answerCurrentPart(it.correctAnswer) }
        assertEquals(listOf("ジュウ", "ばこ"), state.displayReading.value.compounds.map { it.annotation })
    }

    @Test
    fun kyouStaysInHiragana() {
        val state = load("今日", "きょう", katakana = true)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        state.answerCurrentPart("きょう")
        assertEquals("きょう", state.displayReading.value.compounds.single().annotation)
    }

    @Test
    fun typedKatakanaIsAccepted() {
        val data = load("授業", "じゅぎょう", katakana = true).copy(answerByTyping = true)
        val state = data.toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        val answer = state.answerCurrentPart("ジュ")!!
        assertTrue(answer.isCorrect)
    }

    private fun String.hiraganaToKatakana() = map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")


    @Test
    fun theKindAskedForIsToldOnlyWhileAsking() {
        val state = load("重箱", "じゅうばこ", katakana = false, tellKinds = true)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        assertEquals(ReadingOrigin.ON, state.currentReadingKind.value)
        state.answerCurrentPart("じゅう")
        assertEquals(ReadingOrigin.KUN, state.currentReadingKind.value)
        state.answerCurrentPart("ばこ")
        assertNull(state.currentReadingKind.value)
        state.undoLastPart()
        assertEquals(ReadingOrigin.KUN, state.currentReadingKind.value)
    }

    @Test
    fun noKindIsToldWhenItIsUnknownOrTurnedOff() {
        // Read as a whole, by neither kanji's own reading
        val today = load("今日", "きょう", katakana = false, tellKinds = true)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        assertNull(today.currentReadingKind.value)

        val off = load("手紙", "てがみ", katakana = false)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        assertNull(off.currentReadingKind.value)
    }

    @Test
    fun aTypedPartStopsTellingItsKindWhileItsAnswerIsOnShow() {
        val state = load("重箱", "じゅうばこ", katakana = false, tellKinds = true).copy(answerByTyping = true)
            .toReviewState(GlobalScope) as MutableVocabReviewState.Reading
        state.answerCurrentPart("じゅう")
        assertNull(state.currentReadingKind.value)
        state.continueToNextPart()
        assertEquals(ReadingOrigin.KUN, state.currentReadingKind.value)
    }

}
