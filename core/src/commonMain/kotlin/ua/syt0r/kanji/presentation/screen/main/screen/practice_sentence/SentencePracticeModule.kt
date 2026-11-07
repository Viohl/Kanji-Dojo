package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import org.koin.dsl.module
import ua.syt0r.kanji.presentation.multiplatformViewModel

val sentencePracticeScreenModule = module {

    factory {
        GetSentencePracticeDataUseCase(
            appDataRepository = get(),
            textAnalyzer = get(),
            tokenizer = get(),
            suspendedSentenceRepository = get(),
            timeUtils = get()
        )
    }

    factory<SentencePracticeQueue> {
        DefaultSentencePracticeQueue(
            coroutineScope = it.component1(),
            timeUtils = get(),
            srsCardRepository = get(),
            srsScheduler = get(),
            getDataUseCase = get(),
            reviewHistoryRepository = get(),
            analyticsManager = get(),
            sessionRecorder = get()
        )
    }

    multiplatformViewModel<SentencePracticeScreenContract.ViewModel> {
        SentencePracticeViewModel(
            viewModelScope = it.component1(),
            sentenceSrsManager = get(),
            practiceQueue = get { it },
            suspendedSentenceRepository = get(),
            practicePreferences = get(),
            speech = get(),
            timeUtils = get()
        )
    }
}
