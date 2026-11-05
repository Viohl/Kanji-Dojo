package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case

import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisWordStatus

/**
 * What I already study, read once per analysis. A word is known if I have a vocab card for it in
 * review status (any practice type), or if every kanji in it has a kanji reading card in review
 * status.
 */
class WordStudySnapshot(
    private val cards: List<SavedVocabCard>,
    private val srsCards: Map<SrsCardKey, SrsCard>
) {

    private fun SrsCard?.isInReview(): Boolean = this?.fsrsCard?.status == FsrsCardStatus.Review

    private fun cardsFor(word: JapaneseWord): List<SavedVocabCard> = cards.filter {
        val data = it.data
        (data.dictionaryId != null && data.dictionaryId == word.id) ||
                (data.kanjiReading == word.reading.kanjiReading && data.kanaReading == word.reading.kanaReading)
    }

    private fun hasVocabCardInReview(word: JapaneseWord): Boolean = cardsFor(word).any { card ->
        VocabPracticeType.entries.any { srsCards[it.toSrsKey(card.cardId)].isInReview() }
    }

    /** False for text without kanji: there is nothing to know about it this way. */
    fun knowsAllKanji(text: String): Boolean {
        val kanji = text.filter { it.isKanji() }
        return kanji.isNotEmpty() && kanji.all {
            srsCards[LetterPracticeType.Reading.toSrsKey(it.toString())].isInReview()
        }
    }

    /** For an occurrence in the text, written as [surface]. */
    fun isKnown(word: JapaneseWord?, surface: String): Boolean =
        (word != null && hasVocabCardInReview(word)) || knowsAllKanji(surface)

    fun status(word: JapaneseWord): TextAnalysisWordStatus = when {
        hasVocabCardInReview(word) ||
                knowsAllKanji(word.reading.kanjiReading ?: "") -> TextAnalysisWordStatus.Known

        cardsFor(word).isNotEmpty() -> TextAnalysisWordStatus.InDeck
        else -> TextAnalysisWordStatus.New
    }

}

class WordStudyStatusLoader(
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val srsCardRepository: SrsCardRepository
) {

    suspend fun load(): WordStudySnapshot = WordStudySnapshot(
        cards = vocabPracticeRepository.getAllCards(),
        srsCards = srsCardRepository.getAll()
    )

}
