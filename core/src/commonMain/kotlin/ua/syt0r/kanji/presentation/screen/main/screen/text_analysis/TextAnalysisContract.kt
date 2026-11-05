package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import kotlinx.coroutines.flow.StateFlow
import ua.syt0r.kanji.presentation.common.Paginateable

interface TextAnalysisContract {

    companion object {
        /** Analysis runs on the device, so the limit only keeps the screen responsive. */
        const val INPUT_LIMIT = 2000
    }

    sealed interface ScreenState {

        object Loading : ScreenState

        data class Loaded(
            val contentState: StateFlow<TextAnalysisContentState>,
            val inputState: StateFlow<TextAnalysisInputState>,
            val history: StateFlow<Paginateable<TextAnalysisResult.Success>>,
            val setContent: (TextAnalysisResult.Success) -> Unit,
        ) : ScreenState

    }

}
