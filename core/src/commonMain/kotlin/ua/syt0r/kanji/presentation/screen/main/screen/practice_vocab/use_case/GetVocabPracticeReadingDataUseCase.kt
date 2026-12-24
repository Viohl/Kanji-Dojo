package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardSide
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.kanji_parts.KanjiPartsSource
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.app_data.data.ReadingType
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.japanese.LookalikeKanjiSource
import ua.syt0r.kanji.core.japanese.NoLookalikeKanjiSource
import ua.syt0r.kanji.core.japanese.READING_DISTRACTORS_COUNT
import ua.syt0r.kanji.core.japanese.ReadingDistractorSources
import ua.syt0r.kanji.core.japanese.generateReadingDistractors
import ua.syt0r.kanji.core.japanese.hasCharactersToRead
import ua.syt0r.kanji.core.japanese.kanjiReadingForms
import ua.syt0r.kanji.core.japanese.katakanaToHiraganaText
import ua.syt0r.kanji.core.japanese.normalizeTypedReading
import ua.syt0r.kanji.core.japanese.partReadingCandidates
import ua.syt0r.kanji.core.japanese.splitToCharacters
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.analysis.UnavailableJapaneseTokenizer
import ua.syt0r.kanji.core.toInfoScreenData
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.WrongReviewAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPart

interface GetVocabPracticeReadingDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData
}

class DefaultGetVocabPracticeReadingDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val lookalikeKanjiSource: LookalikeKanjiSource = NoLookalikeKanjiSource,
    private val tokenizer: JapaneseTokenizer = UnavailableJapaneseTokenizer(),
    private val exampleSentenceFinder: VocabExampleSentenceFinder =
        VocabExampleSentenceFinder(appDataRepository, tokenizer),
    private val kanjiLoader: VocabWordKanjiLoader =
        VocabWordKanjiLoader(KanjiPartsSource.fromDictionary(appDataRepository)),
    private val displayLoader: OnReadingDisplayLoader = OnReadingDisplayLoader.AsStored,
    private val readingKindsLoader: ReadingKindsLoader = ReadingKindsLoader.Off
) : GetVocabPracticeReadingDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)

        // There's no kanji to ask the reading of, so these are meaning recall: the word in kana,
        // with the meaning hidden until revealed. Same card and scheduling, shown as a flashcard.
        if (card.kanjiReading == null || !card.kanjiReading.hasCharactersToRead()) {
            val reading = card.kanaReading.toFurigana()
            return VocabPracticeItemData.Flashcard(
                reading = reading,
                hiddenReading = reading,
                meaning = card.meaning,
                exampleSentence = exampleSentenceFinder.find(card),
                speechText = card.kanaReading,
                kanji = kanjiLoader.load(card.kanjiReading),
                front = VocabCardSide.FlashcardFront.default,
                back = VocabCardSide.FlashcardBack.default,
                vocabReference = card.toInfoScreenData(),
                display = displayLoader.load(reading)
            )
        }

        // The resolver has already filled in missing furigana where it could. Whatever is left, even
        // a word with no annotated part, is one part covering the whole reading.
        val revealedReading = card.furigana
            ?.takeIf { furigana -> furigana.compounds.any { it.annotation != null } }
            ?: buildFuriganaString { append(card.kanjiReading, card.kanaReading) }

        val srsKey = descriptor.practiceType.dataType.toSrsKey(descriptor.cardId)
        val wrongAnswers = reviewHistoryRepository.getWrongAnswers(srsKey.itemKey, srsKey.practiceType)
        val otherWordReadings = appDataRepository.getWordReadings(card.kanjiReading)

        val compounds = revealedReading.compounds
        val parts = compounds.mapIndexedNotNull { index, compound ->
            val annotation = compound.annotation ?: return@mapIndexedNotNull null
            val correctAnswer = annotation.katakanaToHiraganaText()
            // Typing has no options to choose from
            val distractors = if (descriptor.answerByTyping) emptyList() else getDistractors(
                compounds = compounds,
                partIndex = index,
                correctAnswer = correctAnswer,
                wrongAnswers = wrongAnswers,
                otherWordReadings = otherWordReadings
            )
            VocabReadingPart(
                compoundIndex = index,
                text = compound.text,
                correctAnswer = correctAnswer,
                answers = (listOf(correctAnswer) + distractors).shuffled(),
                // Most believable first, as generated: what fades on narrowing is taken from the end
                rankedDistractors = distractors
            )
        }

        return VocabPracticeItemData.Reading(
            revealedReading = revealedReading,
            parts = parts,
            meaning = card.meaning,
            showMeaning = descriptor.showMeaning,
            answerByTyping = descriptor.answerByTyping,
            exampleSentence = exampleSentenceFinder.find(card),
            speechText = card.kanaReading,
            kanji = kanjiLoader.load(card.kanjiReading),
            vocabReference = card.toInfoScreenData(),
            // After the parts and their options, which never depend on it
            display = displayLoader.load(revealedReading),
            readingKinds = readingKindsLoader.load(revealedReading),
            narrowOptionsAfter = descriptor.narrowOptionsAfter.takeUnless { descriptor.answerByTyping }
        )
    }

    private suspend fun getDistractors(
        compounds: List<FuriganaStringCompound>,
        partIndex: Int,
        correctAnswer: String,
        wrongAnswers: List<WrongReviewAnswer>,
        otherWordReadings: List<String>
    ): List<String> {
        val compound = compounds[partIndex]

        fun List<FuriganaStringCompound>.spoken(): String =
            joinToString("") { it.annotation ?: it.text }.katakanaToHiraganaText()

        // 々 reads like the kanji before it
        val characters = compound.text.splitToCharacters().map { character ->
            if (character == REPEAT_MARK) compounds.getOrNull(partIndex - 1)?.text ?: character
            else character
        }

        // Earlier answers are matched on the part itself rather than its index: the rows from before
        // parts were logged are all part 0, whichever part they tested
        var sources = ReadingDistractorSources(
            pastWrongChoices = wrongAnswers
                .filter {
                    it.testedPart == compound.text &&
                            it.correctAnswer?.katakanaToHiraganaText() == correctAnswer
                }
                .map { normalizeTypedReading(it.chosenAnswer) },
            kanjiReadings = partReadingCandidates(
                partReadings = characters.map { appDataRepository.getReadings(it) },
                correctReading = correctAnswer,
                followingKana = compounds.getOrNull(partIndex + 1)
                    ?.takeIf { it.annotation == null }?.text.orEmpty()
            )
        )

        fun generate() = generateReadingDistractors(
            correctReading = correctAnswer,
            sources = sources,
            prefix = compounds.take(partIndex).spoken(),
            suffix = compounds.drop(partIndex + 1).spoken(),
            otherWordReadings = otherWordReadings
        )

        var distractors = generate()
        if (distractors.size < READING_DISTRACTORS_COUNT) {
            sources = sources.copy(
                lookalikeReadings = characters
                    .flatMap { lookalikeKanjiSource.getLookalikes(it) }
                    .flatMap { getStemReadings(it) },
                sharedComponentReadings = characters
                    .flatMap { appDataRepository.getKanjiSharingRadicals(it, SHARED_COMPONENT_KANJI) }
                    .flatMap { getStemReadings(it) }
            )
            distractors = generate()
        }
        if (distractors.size < READING_DISTRACTORS_COUNT) {
            sources = sources.copy(
                randomReadings = appDataRepository.getCharacterReadingsOfLength(
                    length = correctAnswer.length,
                    limit = RANDOM_READINGS
                )
            )
            distractors = generate()
        }
        return distractors
    }

    private suspend fun getStemReadings(kanji: String): List<String> =
        appDataRepository.getReadings(kanji).entries
            .sortedBy { it.value != ReadingType.ON }
            .map { kanjiReadingForms(it.key).first() }

    private companion object {
        const val REPEAT_MARK = "々"
        const val SHARED_COMPONENT_KANJI = 20
        const val RANDOM_READINGS = 50 // Many are katakana, which are filtered out
    }

}
