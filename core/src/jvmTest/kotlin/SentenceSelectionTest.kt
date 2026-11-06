import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assumptions.assumeTrue
import ua.syt0r.kanji.core.app_data.SqlDelightAppDataRepository
import ua.syt0r.kanji.core.app_data.StoredSentence
import ua.syt0r.kanji.core.app_data.db.AppDataDatabase
import ua.syt0r.kanji.core.japanese.analysis.KuromojiTokenizer
import ua.syt0r.kanji.core.sentences.SentenceAnalyzer
import ua.syt0r.kanji.core.sentences.SentenceLearnerProfile
import ua.syt0r.kanji.core.sentences.SentenceProfileBuilder
import ua.syt0r.kanji.core.sentences.SentenceSelection
import ua.syt0r.kanji.core.sentences.SentenceWord
import ua.syt0r.kanji.core.sentences.TokenizerSentenceAnalyzer
import ua.syt0r.kanji.core.sentences.wordFormKey
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

class SentenceSelectionTest {

    private val dictionaryFile = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")
    private val now = Instant.parse("2026-11-05T12:00:00Z")

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
    }

    private fun sentence(id: Long, text: String, score: Double = 3.0) =
        StoredSentence(id, text, "translation", score, "")

    private fun word(kanji: String?, kana: String, id: Long? = null) =
        SentenceWord(kanji ?: kana, kanji ?: kana, id, kanji, kana)

    private fun profile(
        kanji: String = "",
        words: List<SentenceWord> = emptyList(),
        excluded: Set<Long> = emptySet(),
        focusKanji: String = "",
        focusWords: List<SentenceWord> = emptyList()
    ) = SentenceLearnerProfile(
        knownKanji = kanji.toSet(),
        deckWordIds = words.mapNotNull { it.wordId }.toSet(),
        deckWordForms = words.map { wordFormKey(it.kanjiForm, it.kanaForm) }.toSet(),
        excludedSentenceIds = excluded,
        focusKanji = focusKanji.toSet(),
        focusWordForms = focusWords.map { wordFormKey(it.kanjiForm, it.kanaForm) }.toSet()
    )

    private val 駅 = word("駅", "えき")
    private val 友達 = word("友達", "ともだち")
    private val 会う = word("会う", "あう")
    private val 昨日 = word("昨日", "きのう")
    private val text = "私は昨日、駅で友達に会いました。"

    @Test
    fun oneUnknownContentWordQualifiesAndIsTheNewWord() {
        val p = profile("私昨日駅友達会", listOf(駅, 友達, 昨日))
        val candidate = assertNotNull(SentenceSelection.evaluate(sentence(1, text), listOf(昨日, 駅, 友達, 会う), p))
        assertEquals(会う, candidate.newWord)
    }

    @Test
    fun twoUnknownContentWordsDoNotQualify() {
        val p = profile("私昨日駅友達会", listOf(駅, 昨日))
        assertNull(SentenceSelection.evaluate(sentence(1, text), listOf(昨日, 駅, 友達, 会う), p))
    }

    @Test
    fun anUnknownKanjiDoesNotQualifyEvenWhenItsWordIsInADeck() {
        // 駅 has a card, but no kanji-reading card of mine is in review and no word in review has it
        val p = profile("私昨日友達会", listOf(駅, 友達, 昨日, 会う))
        assertNull(SentenceSelection.evaluate(sentence(1, text), listOf(昨日, 駅, 友達, 会う), p))
    }

    @Test
    fun aSentenceWithNothingNewQualifiesWithoutANewWord() {
        val p = profile("私昨日駅友達会", listOf(駅, 友達, 昨日, 会う))
        val candidate = assertNotNull(SentenceSelection.evaluate(sentence(1, text), listOf(昨日, 駅, 友達, 会う), p))
        assertNull(candidate.newWord)
    }

    @Test
    fun theSameUnknownWordTwiceIsOneNewWord() {
        val p = profile("駅", listOf())
        assertNotNull(SentenceSelection.evaluate(sentence(1, "駅の駅は駅です。"), listOf(駅, 駅, 駅), p))
    }

    @Test
    fun lengthMustBeBetweenSixAndForty() {
        val p = profile("駅")
        assertNull(SentenceSelection.evaluate(sentence(1, "駅です。"), listOf(駅), p))
        assertNotNull(SentenceSelection.evaluate(sentence(2, "あの駅です。"), listOf(駅), p))
        assertNotNull(SentenceSelection.evaluate(sentence(3, "駅".repeat(40)), listOf(駅), p))
        assertNull(SentenceSelection.evaluate(sentence(4, "駅".repeat(41)), listOf(駅), p))
    }

    @Test
    fun introducedAndHiddenSentencesAreNeverPicked() {
        val p = profile("駅", excluded = setOf(5L))
        assertNull(SentenceSelection.evaluate(sentence(5, "あの駅です。"), listOf(駅), p))
        assertNotNull(SentenceSelection.evaluate(sentence(6, "あの駅です。"), listOf(駅), p))
    }

    @Test
    fun rankingPrefersFocusThenOneNewWordThenScore() {
        val p = profile("駅友達会", listOf(駅), focusKanji = "友")
        fun cand(id: Long, text: String, words: List<SentenceWord>, score: Double) =
            assertNotNull(SentenceSelection.evaluate(sentence(id, text, score), words, p))

        val ranked = SentenceSelection.rank(
            listOf(
                cand(1, "あの駅です、よ。", listOf(駅), score = 6.0),            // nothing new, worst score
                cand(2, "駅で会いました。", listOf(駅, 会う), score = 2.0),     // one new word
                cand(3, "駅で会います、ね。", listOf(駅, 会う), score = 5.0),   // one new word, worse score
                cand(4, "友達の駅です。", listOf(友達, 駅), score = 1.0)       // focus kanji 友, one new word
            )
        )
        assertEquals(listOf(4L, 2L, 3L, 1L), ranked.map { it.sentence.tatoebaId })
    }

    // The profile from cards

    private fun card(
        status: FsrsCardStatus,
        stability: Double = 30.0,
        dueIn: kotlin.time.Duration = 20.days
    ) = SrsCard(
        FsrsCard(
            status = status,
            params = FsrsCardParams.Existing(5.0, stability, now - 1.days),
            interval = dueIn + 1.days,
            lapses = 0,
            repeats = 3
        )
    )

    private fun key(item: String, type: SrsPracticeType) = SrsCardKey(item, type.value)

    @Test
    fun kanjiAreKnownFromReadingCardsInReviewOrFromWordsInReview() {
        val vocab = listOf(
            SavedVocabCard(1, 1, VocabCardData("飲む", "のむ", null, 11)),
            SavedVocabCard(2, 1, VocabCardData("食べる", "たべる", null, 12))
        )
        val profile = SentenceProfileBuilder.build(
            cards = mapOf(
                key("駅", SrsPracticeType.LetterReading) to card(FsrsCardStatus.Review),
                key("友", SrsPracticeType.LetterReading) to card(FsrsCardStatus.Learning),
                key("駅", SrsPracticeType.LetterWriting) to card(FsrsCardStatus.Review),
                key("車", SrsPracticeType.LetterWriting) to card(FsrsCardStatus.Review),
                key("1", SrsPracticeType.VocabMeaningQuiz) to card(FsrsCardStatus.Review),
                key("2", SrsPracticeType.VocabFlashcard) to card(FsrsCardStatus.Learning)
            ),
            vocabCards = vocab,
            suspendedIds = emptySet(),
            recentAgains = emptySet(),
            now = now
        )
        assertEquals(setOf('駅', '飲'), profile.knownKanji)
        assertEquals(setOf(11L, 12L), profile.deckWordIds)
    }

    @Test
    fun sentenceCardsAndSuspendedSentencesAreExcluded() {
        val profile = SentenceProfileBuilder.build(
            cards = mapOf(key("100", SrsPracticeType.SentenceReading) to card(FsrsCardStatus.Review)),
            vocabCards = emptyList(),
            suspendedIds = setOf(200L),
            recentAgains = emptySet(),
            now = now
        )
        assertEquals(setOf(100L, 200L), profile.excludedSentenceIds)
    }

    @Test
    fun dueSoonWeakAndRecentlyForgottenItemsAreFocus() {
        val vocab = listOf(
            SavedVocabCard(1, 1, VocabCardData("飲む", "のむ", null, 11)),
            SavedVocabCard(2, 1, VocabCardData("食べる", "たべる", null, 12)),
            SavedVocabCard(3, 1, VocabCardData("見る", "みる", null, 13))
        )
        val profile = SentenceProfileBuilder.build(
            cards = mapOf(
                key("駅", SrsPracticeType.LetterReading) to card(FsrsCardStatus.Review, dueIn = 1.days),
                key("友", SrsPracticeType.LetterReading) to card(FsrsCardStatus.Review),
                key("1", SrsPracticeType.VocabFlashcard) to card(FsrsCardStatus.Review, stability = 2.0),
                key("2", SrsPracticeType.VocabFlashcard) to card(FsrsCardStatus.Review),
                key("3", SrsPracticeType.VocabFlashcard) to card(FsrsCardStatus.Review)
            ),
            vocabCards = vocab,
            suspendedIds = emptySet(),
            recentAgains = setOf(key("3", SrsPracticeType.VocabFlashcard)),
            now = now
        )
        assertEquals(setOf('駅', '飲', '見'), profile.focusKanji)
        assertEquals(setOf(11L, 13L), profile.focusWordIds)
        assertTrue('友' !in profile.focusKanji)
    }

    // With the real tokeniser and dictionary

    private fun analyzer(): SentenceAnalyzer {
        assumeTrue(dictionaryFile.isFile) { "No bundled dictionary at $dictionaryFile" }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dictionaryFile.absolutePath}?open_mode=1")
        val repository = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(driver)))
        return TokenizerSentenceAnalyzer(KuromojiTokenizer(), repository)
    }

    @Test
    fun realTokeniserLeavesOutParticlesAuxiliariesAndKanaGrammarWords() = runBlocking {
        val words = analyzer().contentWords("これは私の本です。")
        assertEquals(listOf("私", "本"), words.map { it.baseForm })
        assertTrue(words.all { it.wordId != null })
    }

    @Test
    fun realSentenceWithOneWordWithoutACardQualifiesAndWithTwoDoesNot() = runBlocking {
        val analyzer = analyzer()
        val words = analyzer.contentWords(text)
        assertEquals(listOf("私", "昨日", "駅", "友達", "会う"), words.map { it.baseForm })

        fun profileWithout(vararg missing: String) = SentenceLearnerProfile(
            knownKanji = "私昨日駅友達会".toSet(),
            deckWordIds = words.filter { it.baseForm !in missing }.mapNotNull { it.wordId }.toSet(),
            deckWordForms = emptySet(),
            excludedSentenceIds = emptySet()
        )

        val one = assertNotNull(SentenceSelection.evaluate(sentence(1, text), words, profileWithout("会う")))
        assertEquals("会う", one.newWord?.baseForm)
        assertNull(SentenceSelection.evaluate(sentence(1, text), words, profileWithout("会う", "友達")))

        val unknownKanji = profileWithout().copy(knownKanji = "私昨日友達会".toSet())
        assertNull(SentenceSelection.evaluate(sentence(1, text), words, unknownKanji))
    }
}

/** How many sentences qualify for the learner in a real database; skipped without KD_TEST_DB. */
class SentenceSelectionRealDataTest {

    private val dictionaryFile = File("src/commonMain/composeResources/files/kanji-dojo-data-base-v15.sql")

    @Test
    fun countsQualifyingSentencesInTheRealDatabase() = runBlocking {
        val path = System.getenv("KD_TEST_DB")
        if (path.isNullOrBlank()) println("[KD_TEST_DB sentences] not set, skipping")
        assumeTrue(!path.isNullOrBlank()) { "KD_TEST_DB is not set" }
        assumeTrue(dictionaryFile.isFile) { "No bundled dictionary" }

        val source = File(path!!)
        val hash = source.sha256()
        val copy = copyDatabaseToTemp(source)
        try {
            val appDriver = JdbcSqliteDriver("jdbc:sqlite:${dictionaryFile.absolutePath}?open_mode=1")
            val appData = SqlDelightAppDataRepository(CompletableDeferred(AppDataDatabase(appDriver)))
            val analyzer = TokenizerSentenceAnalyzer(KuromojiTokenizer(), appData)

            JdbcSqliteDriver("jdbc:sqlite:${copy.absolutePath}").use { driver ->
                val statuses = FsrsCardStatus.entries
                val cards = driver.queryList(
                    "SELECT key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval FROM fsrs_card;"
                ) {
                    SrsCardKey(it.getString(0)!!, it.getLong(1)!!) to SrsCard(
                        FsrsCard(
                            status = statuses[it.getLong(2)!!.toInt()],
                            params = FsrsCardParams.Existing(
                                difficulty = it.getDouble(4)!!,
                                stability = it.getDouble(3)!!,
                                reviewTime = Instant.fromEpochMilliseconds(it.getLong(7)!!)
                            ),
                            interval = it.getLong(8)!!.milliseconds,
                            lapses = it.getLong(5)!!.toInt(),
                            repeats = it.getLong(6)!!.toInt()
                        )
                    )
                }.toMap()
                val vocab = driver.queryList(
                    "SELECT id, deck_id, kanji_reading, kana_reading, meaning, word_id FROM vocab_deck_entry;"
                ) {
                    SavedVocabCard(
                        it.getLong(0)!!, it.getLong(1)!!,
                        VocabCardData(it.getString(2), it.getString(3)!!, it.getString(4), it.getLong(5))
                    )
                }
                val now = Instant.fromEpochMilliseconds(System.currentTimeMillis())
                val againKeys = driver.queryList(
                    "SELECT key, practice_type FROM review_history WHERE grade = 1 AND timestamp >= ${(now - 14.days).toEpochMilliseconds()};"
                ) { SrsCardKey(it.getString(0)!!, it.getLong(1)!!) }.toSet()

                val profile = ua.syt0r.kanji.core.sentences.SentenceProfileBuilder.build(
                    cards = cards, vocabCards = vocab, suspendedIds = emptySet(), recentAgains = againKeys, now = now
                )
                val sentences = appData.getAllSentences()
                val start = System.currentTimeMillis()
                val picked = SentenceSelection.select(
                    sentences, profile, prepare = { analyzer.prepare(it.map { s -> s.text }) }
                ) {
                    runCatching { analyzer.contentWords(it.text) }.getOrNull()
                }
                val prefiltered = sentences.count { SentenceSelection.passesPrefilter(it, profile) }
                println(
                    "[KD_TEST_DB sentences] ${sentences.size} sentences; ${profile.knownKanji.size} known kanji, " +
                            "${vocab.size} deck words; $prefiltered pass the kanji and length checks; " +
                            "${picked.size} qualify (${picked.count { it.newWord != null }} with one new word, " +
                            "${picked.count { it.hasFocus }} revising something due soon or weak); " +
                            "took ${System.currentTimeMillis() - start} ms"
                )
                picked.take(5).forEach {
                    println("[KD_TEST_DB sentences]   ${it.sentence.text}  new=${it.newWord?.baseForm} focus=${it.hasFocus}")
                }
            }
        } finally {
            copy.parentFile.deleteRecursively()
        }
        assertEquals(hash, source.sha256(), "KD_TEST_DB file was modified")
    }
}
