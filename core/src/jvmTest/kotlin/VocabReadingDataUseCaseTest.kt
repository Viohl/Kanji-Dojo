import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardSide
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.Sentence
import ua.syt0r.kanji.core.app_data.data.CharacterRadical
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.app_data.data.VocabReading
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.WrongReviewAnswer
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.TypingChoice
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartMark
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeReadingDataUseCase
import java.lang.reflect.Proxy
import kotlin.test.BeforeTest
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VocabReadingDataUseCaseTest {

    private var wrongAnswers = emptyList<WrongReviewAnswer>()

    private val cards = listOf(
        SavedVocabCard(1, 1, VocabCardData(null, "もっと", "more", null)),
        SavedVocabCard(2, 1, VocabCardData(null, "ね", "isn't it", null)),
        SavedVocabCard(3, 1, VocabCardData("御飯", "ごはん", "rice", null)),
        SavedVocabCard(4, 1, VocabCardData("質問", "しつもん", "question", 10)),
        SavedVocabCard(5, 1, VocabCardData("もっと", "もっと", "more", null)),
        SavedVocabCard(6, 1, VocabCardData("無", "む", "nothing", null)),
    )

    private inline fun <reified T : Any> fake(crossinline handler: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            handler(method.name, args ?: emptyArray())
        } as T

    private val vocabRepository = fake<VocabPracticeRepository> { name, _ ->
        when (name) {
            "getChangesFlow" -> MutableSharedFlow<Unit>()
            "getAllCards" -> cards
            else -> error("Unexpected call: $name")
        }
    }

    private val appDataRepository = fake<AppDataRepository> { name, args ->
        when (name) {
            "getCharacterReadingsOfLength" -> listOf("た", "しょく", "めし", "テスト")
            "getReadings" -> emptyMap<String, ReadingType>()
            "getKanjiSharingRadicals" -> emptyList<String>()
            "getWordReadings" -> emptyList<String>()
            "getExampleSentences", "getSentencesWithText" -> emptyList<Sentence>()
            "getRadicalsInCharacter" -> when (args[0]) {
                "質" -> listOf(CharacterRadical("質", "斤", 0, 4), CharacterRadical("質", "貝", 8, 7))
                else -> emptyList<CharacterRadical>()
            }
            "getStrokeCount" -> 0 // Unknown
            "getMeanings" -> emptyList<String>()
            "getAlignedFurigana" -> when (args[0]) {
                "無" -> buildFuriganaString { append("無") } // No annotated part at all
                else -> buildFuriganaString { append(args[0] as String, args[1] as String) }
            }
            "getWord" -> JapaneseWord(
                id = 10,
                reading = VocabReading(
                    kanjiReading = "質問",
                    kanaReading = "しつもん",
                    furigana = buildFuriganaString {
                        append("質", "しつ")
                        append("問", "もん")
                    }
                ),
                glossary = listOf("question"),
                partOfSpeechList = emptyList()
            )
            else -> error("Unexpected call: $name")
        }
    }

    private val useCase = DefaultGetVocabPracticeReadingDataUseCase(
        vocabCardResolver = VocabCardResolver(vocabRepository, appDataRepository),
        appDataRepository = appDataRepository,
        reviewHistoryRepository = fake<ReviewHistoryRepository> { name, _ ->
            when (name) {
                "getWrongAnswers" -> wrongAnswers
                else -> error("Unexpected call: $name")
            }
        }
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
        assertEquals(VocabCardSide.FlashcardFront.default, data.front)

        val state = assertIs<MutableVocabReviewState.Flashcard>(
            data.toReviewState(kotlinx.coroutines.GlobalScope)
        )
        assertFalse(state.showAnswer.value, "The meaning must stay hidden until revealed")
    }

    @Test
    fun meaningStaysHiddenEvenWithTheShowMeaningOption() {
        val data = assertIs<VocabPracticeItemData.Flashcard>(load(1, showMeaning = true))
        assertEquals(VocabCardSide.FlashcardFront.default, data.front)
    }

    @Test
    fun singleKanaWordIsMeaningRecallToo() {
        assertIs<VocabPracticeItemData.Flashcard>(load(2))
    }

    @Test
    fun wordWithKanjiIsStillAReadingQuestion() {
        val data = assertIs<VocabPracticeItemData.Reading>(load(3))
        val part = data.parts.single()
        assertEquals("御飯", part.text)
        assertEquals("ごはん", part.correctAnswer)
        assertTrue(part.answers.contains("ごはん"))
    }

    @Test
    fun answeredCardListsItsKanjiWithPartsAndSpeaksTheKanaReading() {
        val data = assertIs<VocabPracticeItemData.Reading>(load(4))
        assertEquals("しつもん", data.speechText)
        assertEquals(listOf("質", "問"), data.kanji.map { it.character })
        assertEquals(listOf("斤", "貝"), data.kanji.first().parts.map { it.part })
        assertEquals(emptyList(), data.kanji.last().parts.map { it.part })

        assertEquals(emptyList(), assertIs<VocabPracticeItemData.Flashcard>(load(1)).kanji)
    }

    private fun readingState(cardId: Long) = assertIs<MutableVocabReviewState.Reading>(
        load(cardId).toReviewState(kotlinx.coroutines.GlobalScope)
    )

    private fun MutableVocabReviewState.Reading.shown() =
        displayReading.value.compounds.joinToString("・") { "${it.text}=${it.annotation}" }

    @Test
    fun everyPartIsAskedInTurnLeftToRight() {
        val state = readingState(4)
        assertEquals(listOf("質", "問"), state.parts.map { it.text })

        assertEquals("質", state.currentPart.value.text)
        assertEquals("質=◯・問=", state.shown())
        assertEquals(mapOf(0 to VocabReadingPartMark.Current), state.partMarks.value)
        assertFalse(state.isRevealed.value)

        state.answerCurrentPart("しち")
        assertEquals("問", state.currentPart.value.text)
        assertEquals("質=しつ・問=◯", state.shown())
        assertEquals(
            mapOf(0 to VocabReadingPartMark.Wrong, 1 to VocabReadingPartMark.Current),
            state.partMarks.value
        )
        assertFalse(state.isRevealed.value, "The meaning and grades wait for the last part")
        assertNull(state.selectedAnswer.value)

        state.answerCurrentPart("もん")
        assertTrue(state.isRevealed.value)
        assertEquals("質=しつ・問=もん", state.shown())
        assertEquals(
            mapOf(0 to VocabReadingPartMark.Wrong, 1 to VocabReadingPartMark.Right),
            state.partMarks.value
        )
        assertEquals(listOf("質"), state.partAnswers.value.filterNot { it.isCorrect }.map { it.part.text })
        assertEquals("もん", state.selectedAnswer.value?.selected)
    }

    @Test
    fun answersAfterTheLastPartAreIgnored() {
        val state = readingState(4)
        state.answerCurrentPart("しつ")
        state.answerCurrentPart("もん")
        assertNull(state.answerCurrentPart("もう"))
        assertEquals(2, state.partAnswers.value.size)
    }

    @Test
    fun aWordAskedAsAWholeIsNotMarked() {
        val state = readingState(3)
        assertEquals("御飯=◯", state.shown())
        assertTrue(state.partMarks.value.isEmpty())
        state.answerCurrentPart("ごはん")
        assertTrue(state.isRevealed.value)
        assertTrue(state.partMarks.value.isEmpty())
    }

    @Test
    fun writtenFormInKanaIsMeaningRecall() {
        assertIs<VocabPracticeItemData.Flashcard>(load(5))
    }

    @Test
    fun wordWithNoAnnotatedPartIsOnePartCoveringItsReading() {
        val part = assertIs<VocabPracticeItemData.Reading>(load(6)).parts.single()
        assertEquals("無", part.text)
        assertEquals("む", part.correctAnswer)
    }

    @Test
    fun pastWrongChoicesAreMatchedOnThePartNotItsIndex() {
        wrongAnswers = listOf(
            // Logged before parts were: part 0 in the table, but about 問
            WrongReviewAnswer("問", "ぶん", "もん"),
            WrongReviewAnswer("質", "しち", "しつ"),
            // The same text for a different reading says nothing about this one
            WrongReviewAnswer("問", "とん", "とい"),
        )
        val parts = assertIs<VocabPracticeItemData.Reading>(load(4)).parts
        assertTrue(parts[0].answers.contains("しち"))
        assertFalse(parts[0].answers.contains("ぶん"))
        assertTrue(parts[1].answers.contains("ぶん"))
        assertFalse(parts[1].answers.contains("しち"))
        assertFalse(parts[1].answers.contains("とん"))
    }

    @Test
    fun aPastWrongChoiceRanksFirstAndSoNeverFades() {
        wrongAnswers = listOf(WrongReviewAnswer("質", "しち", "しつ"))
        val data = assertIs<VocabPracticeItemData.Reading>(
            runBlocking {
                useCase(
                    VocabPracticeQueueItemDescriptor.ReadingPicker(
                        4, 1, showMeaning = false, narrowOptionsAfter = 6.seconds
                    )
                )
            }
        )
        val part = data.parts[0]
        assertEquals("しち", part.rankedDistractors.first())
        assertEquals(part.answers.toSet(), part.rankedDistractors.toSet() + part.correctAnswer)
        assertFalse("しち" in part.narrowedAway)
        assertFalse(part.correctAnswer in part.narrowedAway)
        assertEquals(part.rankedDistractors.size / 2, part.narrowedAway.size)
        assertEquals(6.seconds, data.narrowOptionsAfter)

        // Typing never narrows
        val typed = assertIs<VocabPracticeItemData.Reading>(
            runBlocking {
                useCase(
                    VocabPracticeQueueItemDescriptor.ReadingPicker(
                        4, 1, showMeaning = false, answerByTyping = true, narrowOptionsAfter = 6.seconds
                    )
                )
            }
        )
        assertEquals(null, typed.narrowOptionsAfter)
    }

    @Test
    fun katakanaFromTheRandomSourceIsNeverOffered() {
        val data = assertIs<VocabPracticeItemData.Reading>(load(3))
        assertFalse(data.parts.single().answers.contains("テスト"))
    }

    private fun typedState(cardId: Long) = assertIs<MutableVocabReviewState.Reading>(
        runBlocking {
            useCase(VocabPracticeQueueItemDescriptor.ReadingPicker(cardId, 1, false, answerByTyping = true))
        }.toReviewState(kotlinx.coroutines.GlobalScope)
    )

    @Test
    fun typedAnswerWaitsBeforeTheNextPart() {
        val state = typedState(4)
        assertTrue(state.answerByTyping)

        val first = state.answerCurrentPart(" シツ ")
        assertEquals(true, first?.isCorrect, "Compared after normalising")
        assertEquals(" シツ ", first?.answer, "Logged as typed")

        assertTrue(state.isAwaitingNextPart.value)
        assertEquals("質", state.currentPart.value.text)
        assertEquals("質=しつ・問=", state.shown(), "The next part isn't asked yet")
        assertNull(state.answerCurrentPart("もん"), "No answering until moved on")

        state.continueToNextPart()
        assertEquals("問", state.currentPart.value.text)
        assertEquals("質=しつ・問=◯", state.shown())

        assertEquals(false, state.answerCurrentPart("もう")?.isCorrect)
        assertTrue(state.isRevealed.value)
        assertFalse(state.isAwaitingNextPart.value, "The last part goes straight to the reveal")
        assertEquals("問", state.currentPart.value.text)
    }

    @Test
    fun typedPartsSkipTheOptions() {
        assertEquals(listOf("しつ"), typedState(4).parts.first().answers)
    }

    private fun config(typing: TypingChoice?, session: Set<Long>, saved: Set<Long>) =
        VocabPracticeConfiguration.ReadingPicker(
            showMeaning = mutableStateOf(false),
            typing = mutableStateOf(
                typing ?: VocabPracticeConfiguration.ReadingPicker.initialChoice(session, saved)
            ),
            sessionDeckIds = session,
            savedTypedDeckIds = saved
        )

    @Test
    fun typingIsSavedPerDeck() {
        assertEquals(setOf(1L), config(TypingChoice.On, setOf(1), emptySet()).updatedTypedDeckIds())
        assertEquals(setOf(1L, 2L), config(TypingChoice.On, setOf(1), setOf(2)).updatedTypedDeckIds())
        assertEquals(setOf(2L), config(TypingChoice.Off, setOf(1), setOf(1, 2)).updatedTypedDeckIds())
        assertEquals(emptySet(), config(TypingChoice.Off, setOf(3), emptySet()).updatedTypedDeckIds())
    }

    @Test
    fun theSwitchStartsWhereTheDecksAre() {
        val initial = VocabPracticeConfiguration.ReadingPicker::initialChoice
        assertEquals(TypingChoice.Off, initial(setOf(1, 2), emptySet()))
        assertEquals(TypingChoice.On, initial(setOf(1, 2), setOf(1, 2, 3)))
        assertEquals(TypingChoice.Mixed, initial(setOf(1, 2), setOf(1)))
        assertEquals(TypingChoice.Off, initial(setOf(1), setOf(2)))
        assertEquals(TypingChoice.On, initial(setOf(1), setOf(1)))
    }

    @Test
    fun aMixedPracticeLeftAloneKeepsEachDecksSetting() {
        val session = setOf(1L, 2L)
        val saved = setOf(1L, 9L)
        val config = config(null, session, saved)
        assertEquals(TypingChoice.Mixed, config.typing.value)
        assertTrue(config.isMixedSession)
        assertEquals(saved, config.updatedTypedDeckIds())
    }

    @Test
    fun oneChangeInAMixedPracticeAppliesToEveryDeck() {
        val session = setOf(1L, 2L, 3L)
        val saved = setOf(1L, 9L)

        // Off in one step, not two sessions
        assertEquals(setOf(9L), config(TypingChoice.Off, session, saved).updatedTypedDeckIds())
        assertEquals(setOf(1L, 2L, 3L, 9L), config(TypingChoice.On, session, saved).updatedTypedDeckIds())
    }

    @Test
    fun tappingAMixedSwitchGoesRoundAllThreeStates() {
        val config = config(null, setOf(1L, 2L), setOf(1L))
        val seen = buildList {
            repeat(4) {
                config.typing.value = config.toggled()
                add(config.typing.value)
            }
        }
        assertEquals(
            listOf(TypingChoice.On, TypingChoice.Off, TypingChoice.Mixed, TypingChoice.On),
            seen
        )
    }

    @Test
    fun aSingleDeckSwitchOnlyHasTwoStates() {
        val config = config(null, setOf(1L), emptySet())
        assertFalse(config.isMixedSession)
        config.typing.value = config.toggled()
        assertEquals(TypingChoice.On, config.typing.value)
        config.typing.value = config.toggled()
        assertEquals(TypingChoice.Off, config.typing.value)
    }

}
