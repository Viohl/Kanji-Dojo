package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import ua.syt0r.kanji.presentation.getMultiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState

@Composable
fun StatsScreen(
    mainNavigationState: MainNavigationState,
    viewModel: StatsScreenContract.ViewModel = getMultiplatformViewModel()
) {

    StatsScreenUI(
        state = viewModel.state.collectAsState(),
        onShowLeeches = { mainNavigationState.navigate(MainDestination.LeechList) },
        onShowSuspendedSentences = { mainNavigationState.navigate(MainDestination.SuspendedSentences) }
    )

}