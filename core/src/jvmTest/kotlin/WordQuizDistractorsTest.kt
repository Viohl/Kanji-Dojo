import kotlinx.coroutines.runBlocking
import ua.syt0r.kanji.core.japanese.LookalikeKanjiSource
import ua.syt0r.kanji.core.vocab_quiz.MeaningQuizDistractors
import ua.syt0r.kanji.core.vocab_quiz.QUIZ_OPTION_COUNT
import ua.syt0r.kanji.core.vocab_quiz.QuizDictionary
import ua.syt0r.kanji.core.vocab_quiz.QuizTarget
import ua.syt0r.kanji.core.vocab_quiz.QuizUserWords
import ua.syt0r.kanji.core.vocab_quiz.QuizWord
import ua.syt0r.kanji.core.vocab_quiz.ReverseQuizDistractors
import ua.syt0r.kanji.core.vocab_quiz.glossKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private fun word(id: Long, kanji: String?, kana: String, vararg glosses: String, pos: String = "Godan verb") =
    QuizWord(id, kanji, kana, glosses.toList(), listOf(pos))

private class FakeDictionary(
    val byKanji: Map<String, List<QuizWord>> = emptyMap(),
    val components: Map<String, List<String>> = emptyMap(),
    val sharing: Map<String, List<String>> = emptyMap(),
    val byKana: Map<String, List<QuizWord>> = emptyMap(),
    val byPos: Map<String, List<QuizWord>> = emptyMap(),
    val spellings: Map<Long, Set<String>> = emptyMap(),
    val glosses: Map<Long, List<String>> = emptyMap()
) : QuizDictionary {
    override suspend fun wordsContaining(kanji: String, limit: Int) = byKanji[kanji].orEmpty().take(limit)
    override suspend fun componentKanji(kanji: String) = components[kanji].orEmpty()
    override suspend fun kanjiSharingComponents(kanji: String, limit: Int) = sharing[kanji].orEmpty().take(limit)
    override suspend fun wordsReadAs(kana: String, limit: Int) = byKana[kana].orEmpty().take(limit)
    override suspend fun randomWordsWithPartOfSpeech(partOfSpeech: List<String>, limit: Int) =
        partOfSpeech.flatMap { byPos[it].orEmpty() }.shuffled().take(limit)
    override suspend fun writtenFormsOf(entryId: Long) = spellings[entryId].orEmpty()
    override suspend fun allGlossesOf(entryId: Long) = glosses[entryId].orEmpty()
}

private class FakeUserWords(
    val deck: List<QuizWord> = emptyList(),
    val wrongMeanings: List<String> = emptyList(),
    val wrongForms: List<String> = emptyList()
) : QuizUserWords {
    override suspend fun deckWords(withPartOfSpeech: Boolean, limit: Int) = deck.take(limit)
    override suspend fun wrongMeaningsFor(cardId: Long) = wrongMeanings
    override suspend fun wrongWrittenFormsFor(cardId: Long) = wrongForms
}

private class FakeLookalikes(val map: Map<String, List<String>> = emptyMap()) : LookalikeKanjiSource {
    override suspend fun getLookalikes(kanji: String) = map[kanji].orEmpty()
}

class WordQuizDistractorsTest {

    private val nomu = QuizTarget(
        cardId = 1, entryId = 100, kanjiReading = "飲む", kanaReading = "のむ",
        glosses = listOf("to drink", "to swallow", "to smoke"), partOfSpeech = listOf("Godan verb")
    )

    private fun nomuDictionary(extraDrinkWords: Boolean = true) = FakeDictionary(
        byKanji = mapOf(
            "飲" to buildList {
                add(word(100, "飲む", "のむ", "to drink", "to swallow"))
                if (extraDrinkWords) {
                    add(word(101, "飲み物", "のみもの", "drink", pos = "Noun"))
                    add(word(102, "飲料", "いんりょう", "beverage", pos = "Noun"))
                    add(word(103, "飲酒", "いんしゅ", "drinking alcohol", pos = "Noun"))
                    add(word(104, "飲み込む", "のみこむ", "to swallow down"))
                    add(word(105, "飲食", "いんしょく", "food and drink", pos = "Noun"))
                    add(word(106, "飲ます", "のます", "to make someone drink"))
                }
            },
            "食" to listOf(word(200, "食べる", "たべる", "to eat", pos = "Ichidan verb")),
            "欠" to listOf(word(300, "欠ける", "かける", "to be chipped", pos = "Ichidan verb")),
            "歌" to listOf(word(400, "歌う", "うたう", "to sing"))
        ),
        components = mapOf("飲" to listOf("欠", "食")),
        sharing = mapOf("飲" to listOf("歌")),
        glosses = mapOf(100L to listOf("to drink", "to swallow", "to smoke", "to take (medicine)"))
    )

    private fun meaningOptions(
        dictionary: QuizDictionary = nomuDictionary(),
        user: QuizUserWords = FakeUserWords(),
        target: QuizTarget = nomu
    ) = runBlocking { MeaningQuizDistractors(dictionary, user).build(target) }

    @Test
    fun meaningOptionsHaveSixDistinctChoicesWithTheRightOne() {
        val result = assertNotNull(meaningOptions())
        assertEquals("to drink", result.correct)
        assertEquals(QUIZ_OPTION_COUNT, result.options.size)
        assertEquals(result.options.size, result.options.map { glossKey(it) }.toSet().size)
        assertTrue("to drink" in result.options)
    }

    @Test
    fun meaningOptionsReachWordsWithAKanjiOfTheComponentsOfTheKanji() {
        repeat(20) {
            val result = assertNotNull(meaningOptions())
            assertTrue(
                "to eat" in result.options || "to be chipped" in result.options,
                "No 食-word or 欠-word in ${result.options}"
            )
        }
    }

    @Test
    fun meaningOptionsNeverOfferAnotherMeaningOfTheSameWord() {
        repeat(20) {
            val result = assertNotNull(meaningOptions())
            // Not twice, not "drink", not "to swallow" (also a meaning of 飲む), not "to smoke"
            assertEquals(1, result.options.count { glossKey(it) == "drink" }.coerceAtLeast(1))
            assertEquals(1, result.options.count { it == "to drink" })
            assertTrue(result.options.none { it == "drink" || it == "to swallow" || it == "to smoke" })
            assertTrue(result.options.none { it == "to take (medicine)" })
        }
    }

    @Test
    fun meaningOptionsDifferingOnlyByLeadingToAreNotBothOffered() {
        val dictionary = FakeDictionary(
            byKanji = mapOf(
                "飲" to listOf(
                    word(101, "飲み物", "のみもの", "to eat"),
                    word(102, "飲料", "いんりょう", "eat"),
                    word(103, "飲酒", "いんしゅ", "To Eat"),
                    word(104, "飲食", "いんしょく", "to sing"),
                    word(105, "飲薬", "いんやく", "sing")
                )
            )
        )
        val result = assertNotNull(meaningOptions(dictionary))
        val keys = result.options.map { glossKey(it) }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(3, result.options.size) // to drink, one eat, one sing
    }

    @Test
    fun meaningsPickedWronglyBeforeComeFirst() {
        repeat(20) {
            val result = assertNotNull(
                meaningOptions(user = FakeUserWords(wrongMeanings = listOf("to sing", "to eat")))
            )
            assertTrue("to sing" in result.options && "to eat" in result.options)
        }
    }

    @Test
    fun homophonesAndDeckWordsFillWhatKanjiCannot() {
        val dictionary = FakeDictionary(
            byKana = mapOf("のむ" to listOf(word(100, "飲む", "のむ", "to drink"), word(900, "呑む", "のむ", "to gulp"))),
            byPos = mapOf("Godan verb" to listOf(word(901, "走る", "はしる", "to run")))
        )
        val user = FakeUserWords(
            deck = listOf(
                word(902, "書く", "かく", "to write"),
                word(903, "犬", "いぬ", "dog", pos = "Noun")
            )
        )
        val result = assertNotNull(meaningOptions(dictionary, user))
        assertTrue("to gulp" in result.options)
        assertTrue("to write" in result.options)
        assertTrue("to run" in result.options)
    }

    @Test
    fun aWordWithNoMeaningHasNoQuiz() {
        assertEquals(null, meaningOptions(target = nomu.copy(glosses = emptyList())))
    }

    private val hashi = QuizTarget(
        cardId = 2, entryId = 10, kanjiReading = "橋", kanaReading = "はし",
        glosses = listOf("bridge"), partOfSpeech = listOf("Noun")
    )

    private fun reverseOptions(
        dictionary: QuizDictionary,
        user: QuizUserWords = FakeUserWords(),
        lookalikes: LookalikeKanjiSource = FakeLookalikes(),
        target: QuizTarget = hashi
    ) = runBlocking { ReverseQuizDistractors(dictionary, user, lookalikes).build(target) }

    private val hashiDictionary = FakeDictionary(
        byKana = mapOf(
            "はし" to listOf(
                word(10, "橋", "はし", "bridge", pos = "Noun"),
                word(11, "箸", "はし", "chopsticks", pos = "Noun"),
                word(12, "端", "はし", "edge", pos = "Noun"),
                word(13, "嘴", "はし", "beak", pos = "Noun"),
                word(14, "梯", "はし", "ladder", pos = "Noun"),
                word(15, null, "はし", "kana only", pos = "Noun")
            )
        ),
        byKanji = mapOf("橋" to listOf(word(10, "橋", "はし", "bridge"), word(20, "橋渡し", "はしわたし", "mediation"))),
        spellings = mapOf(10L to setOf("橋", "梯橋"))
    )

    @Test
    fun reverseOptionsStartWithHomophones() {
        repeat(20) {
            val result = assertNotNull(reverseOptions(hashiDictionary))
            assertEquals("橋", result.correct)
            assertEquals(QUIZ_OPTION_COUNT, result.options.size)
            assertTrue("箸" in result.options && "端" in result.options, "Missing in ${result.options}")
            assertEquals(result.options.size, result.options.toSet().size)
        }
    }

    @Test
    fun reverseOptionsNeverOfferAnotherSpellingOfTheWord() {
        val dictionary = FakeDictionary(
            byKana = mapOf(
                "はし" to listOf(word(10, "梯橋", "はし", "bridge"), word(11, "箸", "はし", "chopsticks"))
            ),
            spellings = mapOf(10L to setOf("橋", "梯橋"))
        )
        repeat(10) {
            val result = assertNotNull(reverseOptions(dictionary))
            assertTrue("梯橋" !in result.options)
        }
    }

    @Test
    fun reverseOptionsThenSwapAKanjiForALookalike() {
        val dictionary = FakeDictionary(
            byKana = mapOf("きょういく" to listOf(word(30, "教育", "きょういく", "education")))
        )
        val target = QuizTarget(30, 30, "教育", "きょういく", listOf("education"), listOf("Noun"))
        val result = assertNotNull(
            reverseOptions(dictionary, lookalikes = FakeLookalikes(mapOf("教" to listOf("孝", "敎"), "育" to listOf("肓"))), target = target)
        )
        assertTrue("孝育" in result.options && "教肓" in result.options, "${result.options}")
    }

    @Test
    fun reverseOptionsThenUseWordsSharingAKanjiAndDeckWords() {
        val dictionary = FakeDictionary(
            byKanji = mapOf("橋" to listOf(word(20, "橋渡し", "はしわたし", "mediation"), word(21, "鉄橋", "てっきょう", "iron bridge")))
        )
        val user = FakeUserWords(deck = listOf(word(40, "犬", "いぬ", "dog"), word(41, "猫", "ねこ", "cat")))
        val result = assertNotNull(reverseOptions(dictionary, user))
        assertEquals(setOf("橋", "橋渡し", "鉄橋", "犬", "猫"), result.options.toSet())
    }

    @Test
    fun aWordWithoutKanjiHasNoReverseQuiz() {
        assertEquals(null, reverseOptions(hashiDictionary, target = hashi.copy(kanjiReading = null)))
    }
}
