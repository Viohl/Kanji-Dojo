package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed

import org.koin.core.qualifier.named
import org.koin.dsl.module
import ua.syt0r.kanji.presentation.multiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case.DefaultGetMixedReviewDescriptorsUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case.DefaultGetMixedReviewQueueUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case.GetMixedReviewDescriptorsUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case.GetMixedReviewQueueUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeItemDataLoader

val mixedReviewScreenModule = module {

    factory<GetMixedReviewQueueUseCase> {
        DefaultGetMixedReviewQueueUseCase(
            candidateLoader = get(),
            timeUtils = get(),
            vocabPracticeRepository = get(),
            lookalikeKanjiSource = get()
        )
    }

    // The letter and vocab practice use cases, so each card is set up as its own practice would
    factory<GetMixedReviewDescriptorsUseCase> {
        DefaultGetMixedReviewDescriptorsUseCase(
            getLetterConfigurationUseCase = get(),
            getLetterQueueDataUseCase = get { it },
            getVocabConfigurationUseCase = get(),
            getVocabQueueDataUseCase = get()
        )
    }

    factory<MixedReviewPracticeQueue>(named<MixedReviewScreenContract>()) {
        DefaultMixedReviewQueue(
            coroutineScope = it.component1(),
            timeUtils = get(),
            srsCardRepository = get(),
            srsScheduler = get(),
            reviewHistoryRepository = get(),
            analyticsManager = get(),
            sessionRecorder = get(),
            getLetterItemDataUseCase = get(),
            vocabItemDataLoader = VocabPracticeItemDataLoader(
                flashcard = get(),
                reading = get(),
                writing = get(),
                quiz = get()
            ),
            getVocabSummaryItemUseCase = get()
        )
    }

    multiplatformViewModel<MixedReviewScreenContract.ViewModel> {
        MixedReviewViewModel(
            viewModelScope = it.component1(),
            practicePreferences = get(),
            getQueueUseCase = get(),
            getDescriptorsUseCase = get { it },
            practiceQueue = get(named<MixedReviewScreenContract>()) { it },
            getLetterReviewStateUseCase = get { it },
            kanaTtsManager = get(),
            analyticsManager = get(),
            speech = get()
        )
    }

}
