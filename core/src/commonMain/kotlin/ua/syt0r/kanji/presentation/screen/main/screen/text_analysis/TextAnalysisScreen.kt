package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import ua.syt0r.kanji.presentation.getMultiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.info.toInfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.ui.TextAnalysisScreenUI

@Composable
fun TextAnalysisScreen(
    navigationState: MainNavigationState,
    initialText: String? = null,
    viewModel: TextAnalysisViewModel = getMultiplatformViewModel()
) {
    if (initialText != null) {
        LaunchedEffect(initialText) { viewModel.analyseInitialText(initialText) }
    }
    TextAnalysisScreenUI(
        viewModel = viewModel,
        navigateBack = { navigationState.navigateBack() },
        openWord = { navigationState.navigate(MainDestination.Info(it.toInfoScreenData())) }
    )
}
