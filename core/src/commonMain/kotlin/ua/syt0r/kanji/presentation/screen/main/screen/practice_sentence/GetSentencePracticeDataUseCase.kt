package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.withoutAnnotations
import ua.syt0r.kanji.core.japanese.analysis.AnalysedSegment
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTextAnalyzer
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.sentences.SentenceWord
import ua.syt0r.kanji.core.sentences.isGrammarWord
import ua.syt0r.kanji.core.tts.spokenSentence
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.SkippedPracticeItemException
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.findWordRange

/**
 * Loads a sentence for practice: its text, furigana, translation, its words and its new word. The
 * new word is the one selection counted ([countedNewWord], kept with the candidate); a sentence
 * that came without one, such as a due review, shows none. A sentence missing from the bundled data
 * is suspended and reported as [SkippedPracticeItemException].
 */
class GetSentencePracticeDataUseCase(
    private val appDataRepository: AppDataRepository,
    private val textAnalyzer: JapaneseTextAnalyzer,
    private val tokenizer: JapaneseTokenizer,
    private val suspendedSentenceRepository: SuspendedSentenceRepository,
    private val timeUtils: TimeUtils
) {

    suspend operator fun invoke(tatoebaId: Long, countedNewWord: SentenceWord? = null): SentencePracticeItemData {
        val stored = appDataRepository.getSentence(tatoebaId) ?: run {
            // Gone from the bundled data: hide it for good so it doesn't come due again
            suspendedSentenceRepository.suspend(tatoebaId, timeUtils.now())
            throw SkippedPracticeItemException("Sentence $tatoebaId is not in the dictionary")
        }
        val sentence = stored.sentence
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

        // The same tokeniser made both, so the counted word is found by its surface and base form
        val newSegment = countedNewWord?.let { counted ->
            words.firstOrNull { it.word.surface == counted.surface && it.word.baseForm == counted.baseForm }
                ?: words.firstOrNull { it.word.baseForm == counted.baseForm }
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
