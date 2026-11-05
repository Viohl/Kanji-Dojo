package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import androidx.compose.runtime.Composable
import ua.syt0r.kanji.presentation.getMultiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.info.toInfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.ui.TextAnalysisScreenUI

@Composable
fun TextAnalysisScreen(
    navigationState: MainNavigationState,
    viewModel: TextAnalysisViewModel = getMultiplatformViewModel()
) {
    TextAnalysisScreenUI(
        viewModel = viewModel,
        navigateBack = { navigationState.navigateBack() },
        openWord = { navigationState.navigate(MainDestination.Info(it.toInfoScreenData())) }
    )
}
