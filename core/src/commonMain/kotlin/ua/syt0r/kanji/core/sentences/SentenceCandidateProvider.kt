package ua.syt0r.kanji.core.sentences

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.StoredSentence
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.srs.fsrs.FsrsReviewRating
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import kotlin.time.Duration.Companion.days

/** What counts as "due soon" and "weak" when picking sentences that revise something. */
object SentenceFocus {
    val DueWithin = 2.days
    const val WeakStabilityDays = 4.0
    val RecentAgainWindow = 14.days
}

/**
 * Builds the learner's [SentenceLearnerProfile] from their cards. A pure function of its inputs,
 * so that it can be tested without a database.
 */
object SentenceProfileBuilder {

    fun build(
        cards: Map<SrsCardKey, SrsCard>,
        vocabCards: List<SavedVocabCard>,
        suspendedIds: Set<Long>,
        recentAgains: Set<SrsCardKey>,
        now: Instant
    ): SentenceLearnerProfile {
        val vocabTypes = VocabPracticeType.srsPracticeTypeValues.toSet()
        val vocabById = vocabCards.associateBy { it.cardId.toString() }

        fun SrsCard.isInReview() = fsrsCard.status == FsrsCardStatus.Review
        fun SrsCard.isFocus(key: SrsCardKey): Boolean {
            if (key in recentAgains) return true
            val params = fsrsCard.params as? FsrsCardParams.Existing ?: return false
            val dueSoon = expectedReview?.let { it <= now + SentenceFocus.DueWithin } ?: false
            return dueSoon || params.stability < SentenceFocus.WeakStabilityDays
        }

        val knownKanji = mutableSetOf<Char>()
        val focusKanji = mutableSetOf<Char>()
        val focusWordIds = mutableSetOf<Long>()
        val focusWordForms = mutableSetOf<String>()
        val excluded = suspendedIds.toMutableSet()
        val wordsInReview = mutableSetOf<String>()

        cards.forEach { (key, card) ->
            when (key.practiceType) {
                SrsPracticeType.LetterReading.value -> {
                    key.itemKey.filter { it.isKanji() }.let { kanji ->
                        if (card.isInReview()) knownKanji += kanji.toList()
                        if (card.isFocus(key)) focusKanji += kanji.toList()
                    }
                }

                SrsPracticeType.SentenceReading.value -> key.itemKey.toLongOrNull()?.let { excluded += it }

                in vocabTypes -> {
                    if (card.isInReview()) wordsInReview += key.itemKey
                    val word = vocabById[key.itemKey] ?: return@forEach
                    if (card.isFocus(key)) {
                        word.data.dictionaryId?.let { focusWordIds += it }
                        focusWordForms += wordFormKey(word.data.kanjiReading, word.data.kanaReading)
                        word.data.kanjiReading?.filter { it.isKanji() }?.let { focusKanji += it.toList() }
                    }
                }
            }
        }
        wordsInReview.forEach { id ->
            vocabById[id]?.data?.kanjiReading?.forEach { if (it.isKanji()) knownKanji += it }
        }

        return SentenceLearnerProfile(
            knownKanji = knownKanji,
            deckWordIds = vocabCards.mapNotNull { it.data.dictionaryId }.toSet(),
            deckWordForms = vocabCards.map { wordFormKey(it.data.kanjiReading, it.data.kanaReading) }.toSet(),
            excludedSentenceIds = excluded,
            focusKanji = focusKanji,
            focusWordIds = focusWordIds,
            focusWordForms = focusWordForms
        )
    }

}

/**
 * The sentences at the learner's level, best first. Worked out off the main thread and kept until
 * the cards change, as a finished session or an edit to a deck does.
 */
class SentenceCandidateProvider(
    private val appDataRepository: AppDataRepository,
    private val analyzer: SentenceAnalyzer,
    private val srsCardRepository: SrsCardRepository,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val suspendedSentenceRepository: SuspendedSentenceRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val timeUtils: TimeUtils,
    private val appPreferences: PreferencesContract.AppPreferences,
    coroutineScope: CoroutineScope
) {

    private val mutex = Mutex()
    private var cache: List<SentenceCandidate>? = null
    private var version = 0
    private var cacheStudyDate: LocalDate? = null

    private var allSentences: List<StoredSentence>? = null

    private val _changesFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits whenever the cached candidates were dropped. */
    val changesFlow: SharedFlow<Unit> = _changesFlow

    init {
        merge(
            srsCardRepository.changesFlow,
            vocabPracticeRepository.changesFlow,
            suspendedSentenceRepository.changesFlow
        ).onEach {
            version++
            cache = null
            _changesFlow.emit(Unit)
        }.launchIn(coroutineScope)
    }

    suspend fun getCandidates(): List<SentenceCandidate> = withContext(Dispatchers.Default) {
        mutex.withLock {
            // Which sentences are due soon depends on the day, so a new study day starts afresh
            val today = timeUtils.now().toStudyDate(appPreferences.getDayStart())
            if (cacheStudyDate != today) cache = null
            cache?.let { return@withLock it }
            val startVersion = version
            compute().also {
                if (startVersion == version) {
                    cache = it
                    cacheStudyDate = today
                }
            }
        }
    }

    private suspend fun compute(): List<SentenceCandidate> {
        val now = timeUtils.now()
        val recentAgains = reviewHistoryRepository
            .getReviews(start = now - SentenceFocus.RecentAgainWindow, end = now)
            .filter { it.grade == FsrsReviewRating.Again.grade }
            .map { SrsCardKey(it.key, it.practiceType) }
            .toSet()

        val profile = SentenceProfileBuilder.build(
            cards = srsCardRepository.getAll(),
            vocabCards = vocabPracticeRepository.getAllCards(),
            suspendedIds = suspendedSentenceRepository.getAll().map { it.first }.toSet(),
            recentAgains = recentAgains,
            now = now
        )
        val sentences = allSentences ?: appDataRepository.getAllSentences().also { allSentences = it }

        return SentenceSelection.select(
            sentences, profile,
            prepare = { passing -> runCatching { analyzer.prepare(passing.map { it.text }) } }
        ) { sentence ->
            runCatching { analyzer.contentWords(sentence.text) }.getOrNull()
        }
    }

}
