package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import org.koin.dsl.module
import ua.syt0r.kanji.presentation.multiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.WordStudyStatusLoader

val textAnalysisScreenModule = module {

    multiplatformViewModel {
        TextAnalysisViewModel(
            viewModelScope = it.component1(),
            analysisRepository = get(),
            textAnalyzer = get(),
            studyStatusLoader = get(),
            appDataRepository = get(),
            vocabPracticeRepository = get()
        )
    }

    factory {
        WordStudyStatusLoader(
            vocabPracticeRepository = get(),
            srsCardRepository = get()
        )
    }

}
