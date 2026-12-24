package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import org.koin.core.qualifier.named
import org.koin.dsl.module
import ua.syt0r.kanji.core.vocab_quiz.AppDataQuizDictionary
import ua.syt0r.kanji.core.vocab_quiz.DeckQuizUserWords
import ua.syt0r.kanji.core.vocab_quiz.MeaningQuizDistractors
import ua.syt0r.kanji.core.vocab_quiz.ReverseQuizDistractors
import ua.syt0r.kanji.presentation.multiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultOnReadingDisplayLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.OnReadingDisplayLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultReadingKindsLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.ReadingKindsLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeQuizDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQuizDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeFlashcardDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeQueueDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeSummaryItemUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeWritingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQueueDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeSummaryItemUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.VocabWordKanjiLoader

val vocabPracticeScreenModule = module {

    factory<OnReadingDisplayLoader> {
        DefaultOnReadingDisplayLoader(appDataRepository = get(), practicePreferences = get())
    }

    factory<ReadingKindsLoader> {
        DefaultReadingKindsLoader(appDataRepository = get(), practicePreferences = get())
    }

    factory { VocabWordKanjiLoader(kanjiPartsSource = get()) }

    factory<GetVocabPracticeFlashcardDataUseCase> {
        DefaultGetVocabPracticeFlashcardDataUseCase(
            vocabCardResolver = get(),
            appDataRepository = get(),
            tokenizer = get(),
            kanjiLoader = get(),
            displayLoader = get()
        )
    }

    factory<GetVocabPracticeConfigurationUseCase> {
        DefaultGetVocabPracticeConfigurationUseCase(practicePreferences = get())
    }

    factory<GetVocabPracticeQueueDataUseCase> {
        DefaultGetVocabPracticeQueueDataUseCase(
            srsCardRepository = get(),
            deckSettingsManager = get()
        )
    }

    factory<GetVocabPracticeSummaryItemUseCase> { DefaultGetVocabPracticeSummaryItemUseCase() }

    factory<GetVocabPracticeReadingDataUseCase> {
        DefaultGetVocabPracticeReadingDataUseCase(
            vocabCardResolver = get(),
            appDataRepository = get(),
            reviewHistoryRepository = get(),
            lookalikeKanjiSource = get(),
            tokenizer = get(),
            kanjiLoader = get(),
            displayLoader = get(),
            readingKindsLoader = get()
        )
    }

    factory<GetVocabPracticeWritingDataUseCase> {
        DefaultGetVocabPracticeWritingDataUseCase(
            vocabCardResolver = get(),
            appDataRepository = get(),
            displayLoader = get()
        )
    }


    factory<GetVocabPracticeQuizDataUseCase> {
        val dictionary = AppDataQuizDictionary(get())
        val userWords = DeckQuizUserWords(vocabCardResolver = get(), reviewHistoryRepository = get())
        DefaultGetVocabPracticeQuizDataUseCase(
            vocabCardResolver = get(),
            meaningDistractors = MeaningQuizDistractors(dictionary, userWords),
            reverseDistractors = ReverseQuizDistractors(dictionary, userWords, get()),
            appDataRepository = get(),
            tokenizer = get(),
            kanjiLoader = get(),
            displayLoader = get()
        )
    }

    factory<VocabPracticeQueue>(named<VocabPracticeScreenContract>()) {
        DefaultVocabPracticeQueue(
            coroutineScope = it.component1(),
            timeUtils = get(),
            srsCardRepository = get(),
            srsScheduler = get(),
            getFlashcardReviewStateUseCase = get(),
            getReadingReviewStateUseCase = get(),
            getWritingReviewStateUseCase = get(),
            getQuizReviewStateUseCase = get(),
            getSummaryItemUseCase = get(),
            reviewHistoryRepository = get(),
            analyticsManager = get(),
            sessionRecorder = get()
        )
    }

    multiplatformViewModel<VocabPracticeScreenContract.ViewModel> {
        VocabPracticeViewModel(
            viewModelScope = it.component1(),
            practicePreferences = get(),
            getConfigurationUseCase = get(),
            getQueueDataUseCase = get(),
            practiceQueue = get(named<VocabPracticeScreenContract>()) { it },
            analyticsManager = get(),
            speech = get()
        )
    }
}