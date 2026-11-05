package ua.syt0r.kanji.core

import org.jetbrains.compose.resources.getString
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.user_data.database.CachedUserDataState
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.vocab_card_missing_meaning

data class ResolvedVocabCard(
    val dictionaryId: Long?,
    val kanjiReading: String?,
    val kanaReading: String,
    val furigana: FuriganaString?,
    val meaning: String,
    val pos: List<String>,
    val card: SavedVocabCard,
    /** The separate glosses of [meaning], first first. */
    val glosses: List<String> = emptyList()
)

data class ResolvedVocabDictionaryData(
    val furigana: FuriganaString?,
    val meaning: String?,
    val pos: List<String>?,
    val glosses: List<String>? = null
)

/** A meaning the user wrote, or imported with a deck, as separate glosses. */
internal fun splitCustomMeaning(meaning: String): List<String> =
    meaning.split(Regex("[;；]\\s*|,\\s+")).map { it.trim() }.filter { it.isNotEmpty() }

fun ResolvedVocabCard.toInfoScreenData() =
    InfoScreenData.Vocab(dictionaryId, kanjiReading, kanaReading)

class VocabCardResolver(
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val appDataRepository: AppDataRepository
) {

    val cardsCache = CachedUserDataState(
        resetFlow = vocabPracticeRepository.changesFlow,
        provider = { vocabPracticeRepository.getAllCards().associateBy { it.cardId } },
        debugTitle = "vocab_cards"
    )

    suspend fun resolveUserCard(cardId: Long): ResolvedVocabCard {
        val cards = cardsCache.await()
        val vocabCard = cards.getValue(cardId)

        val kanjiReading = vocabCard.data.kanjiReading
        val kanaReading = vocabCard.data.kanaReading

        val dicData = vocabCard.data.dictionaryId
            ?.let { resolveDictionaryData(it, kanjiReading, kanaReading) }

        return ResolvedVocabCard(
            dictionaryId = vocabCard.data.dictionaryId,
            kanjiReading = kanjiReading,
            kanaReading = kanaReading,
            furigana = kanjiReading?.let {
                dicData?.furigana
                    ?: appDataRepository.getAlignedFurigana(it, kanaReading)
                        .takeIf { aligned -> aligned.compounds.any { c -> c.annotation != null } }
            },
            meaning = vocabCard.data.meaning
                ?: dicData?.meaning
                ?: getString(Res.string.vocab_card_missing_meaning),
            pos = dicData?.pos ?: emptyList(),
            card = vocabCard,
            glosses = vocabCard.data.meaning?.let { splitCustomMeaning(it) }
                ?: dicData?.glosses?.takeIf { it.isNotEmpty() }
                ?: dicData?.meaning?.let { listOf(it) }
                // No meaning at all: the placeholder text is not a gloss
                ?: emptyList()
        )
    }

    private suspend fun resolveDictionaryData(
        jmDictId: Long,
        kanjiReading: String?,
        kanaReading: String
    ): ResolvedVocabDictionaryData {
        val word = appDataRepository.getWord(jmDictId, kanjiReading, kanaReading)
        if (word != null) {
            return ResolvedVocabDictionaryData(
                furigana = word.reading.furigana,
                meaning = word.combinedGlossary(),
                pos = word.partOfSpeechList,
                glosses = word.glossary
            )
        }

        val detailedWord = appDataRepository.getDetailedWord(jmDictId)
        if (detailedWord != null) {
            return ResolvedVocabDictionaryData(
                furigana = null,
                meaning = detailedWord.senseList.asSequence().flatMap { it.glossary }.firstOrNull(),
                pos = detailedWord.senseList.asSequence().flatMap { it.partOfSpeechList }.toList(),
                glosses = detailedWord.senseList.firstOrNull()?.glossary
            )
        }

        return ResolvedVocabDictionaryData(
            furigana = null,
            meaning = null,
            pos = null
        )
    }

}