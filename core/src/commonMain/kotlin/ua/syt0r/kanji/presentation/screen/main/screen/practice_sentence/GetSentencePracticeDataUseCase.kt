package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.withoutAnnotations
import ua.syt0r.kanji.core.japanese.analysis.AnalysedSegment
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTextAnalyzer
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.sentences.isGrammarWord
import ua.syt0r.kanji.core.sentences.wordFormKey
import ua.syt0r.kanji.core.tts.spokenSentence
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.findWordRange

/** Loads a sentence for practice: its text, furigana, translation, its words and its new word. */
class GetSentencePracticeDataUseCase(
    private val appDataRepository: AppDataRepository,
    private val textAnalyzer: JapaneseTextAnalyzer,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val tokenizer: JapaneseTokenizer
) {

    suspend operator fun invoke(tatoebaId: Long): SentencePracticeItemData {
        val stored = appDataRepository.getSentence(tatoebaId)
            ?: error("Sentence $tatoebaId is not in the dictionary")
        val sentence = stored.sentence
        val deckCards = vocabPracticeRepository.getAllCards()
        val deckIds = deckCards.mapNotNull { it.data.dictionaryId }.toSet()
        val deckForms = deckCards.map { wordFormKey(it.data.kanjiReading, it.data.kanaReading) }.toSet()

        val words = textAnalyzer.analyze(sentence.value).segments
            .filterIsInstance<AnalysedSegment.Word>()
            .filter { it.word.isContentWord && !isGrammarWord(it.word) }

        val refs = words.mapNotNull { segment ->
            val match = segment.match ?: return@mapNotNull null
            SentenceWordRef(
                surface = segment.word.surface,
                reading = match.reading.kanaReading,
                meaning = match.glossary.firstOrNull().orEmpty(),
                reference = match.toReference()
            )
        }.distinctBy { it.reference.id }

        val newSegment = words.firstOrNull { segment ->
            val match = segment.match
            val covered = (match != null && match.id in deckIds) || wordFormKey(
                match?.reading?.kanjiReading ?: segment.word.baseForm.takeIf { w -> w.any { it.isKanji() } },
                match?.reading?.kanaReading ?: segment.word.baseReading
            ) in deckForms
            !covered
        }

        val sentenceFurigana = sentence.furigana
        val newWord = newSegment?.let { segment ->
            val match = segment.match
            SentenceNewWord(
                surface = segment.word.surface,
                reading = match?.reading?.kanaReading ?: segment.word.reading.orEmpty(),
                meaning = match?.combinedGlossary().orEmpty(),
                entry = match,
                reference = match?.toReference(),
                // Positions only mean the same in both forms if the furigana is the sentence itself
                highlight = if (sentenceFurigana.withoutAnnotations() == sentence.value) {
                    findWordRange(
                        sentence.value,
                        listOfNotNull(segment.word.surface, segment.word.baseForm, match?.reading?.kanjiReading)
                            .distinct()
                    )
                } else null
            )
        }

        return SentencePracticeItemData(
            tatoebaId = tatoebaId,
            text = sentence.value,
            translation = sentence.translation,
            furigana = sentenceFurigana,
            speechText = spokenSentence(sentenceFurigana, tokenizer),
            newWord = newWord,
            words = refs
        )
    }

    private fun JapaneseWord.toReference() = InfoScreenData.Vocab(
        id = id,
        kanjiReading = reading.kanjiReading,
        kanaReading = reading.kanaReading
    )

}
