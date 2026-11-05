package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import org.koin.dsl.module
import ua.syt0r.kanji.presentation.multiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.CreateAnalysisResultUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.DefaultCreateAnalysisResultUseCase

val textAnalysisScreenModule = module {

    multiplatformViewModel {
        TextAnalysisViewModel(
            viewModelScope = it.component1(),
            analysisRepository = get(),
            textAnalyzer = get(),
            createAnalysisResultUseCase = get()
        )
    }

    factory<CreateAnalysisResultUseCase> {
        DefaultCreateAnalysisResultUseCase(
            appDataRepository = get()
        )
    }

}
