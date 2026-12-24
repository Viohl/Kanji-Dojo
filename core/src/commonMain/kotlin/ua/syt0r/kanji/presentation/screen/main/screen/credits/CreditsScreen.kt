package ua.syt0r.kanji.presentation.screen.main.screen.credits

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import org.jetbrains.compose.resources.ExperimentalResourceApi
import ua.syt0r.kanji.Res

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import org.koin.compose.koinInject
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState

/** A typeface bundled with the app. [licensePath] is the OFL.txt shipped with it. */
private const val PitchAccentCreditUrl = "https://github.com/mifunetoshiro/kanjium"
private const val SoundPartsCreditUrl = "https://github.com/luksgrin/KanjiKodama"

private data class BundledFontCredit(val name: String, val licensePath: String)

private val BundledFontCredits = listOf(
    BundledFontCredit("Noto Serif JP (Mincho)", "files/OFL-NotoSerifJP.txt"),
    BundledFontCredit("Klee One (textbook)", "files/OFL-KleeOne.txt")
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalResourceApi::class)
@Composable
fun CreditsScreen(
    state: MainNavigationState
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { state.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                title = {}
            )
        }
    ) { paddingValues ->

        val getCreditsUseCase = koinInject<GetCreditLibrariesUseCase>()
        val libsState = remember { mutableStateOf<Libs?>(null) }

        LaunchedEffect(Unit) {
            libsState.value = getCreditsUseCase()
        }

        var selectedFont by remember { mutableStateOf<BundledFontCredit?>(null) }
        selectedFont?.let { font ->
            var licenseText by remember(font) { mutableStateOf<String?>(null) }
            LaunchedEffect(font) {
                licenseText = runCatching { Res.readBytes(font.licensePath).decodeToString() }
                    .getOrDefault("Can't find license text")
            }
            MultiplatformDialog(
                onDismissRequest = { selectedFont = null },
                title = { Text("License") },
                content = {
                    Text(
                        text = licenseText ?: "",
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                },
                buttons = {
                    TextButton(onClick = { selectedFont = null }) { Text("Close") }
                }
            )
        }

        var selectedLib by remember { mutableStateOf<Library?>(null) }
        selectedLib?.let {
            MultiplatformDialog(
                onDismissRequest = { selectedLib = null },
                title = {
                    Text("License")
                },
                content = {
                    Text(
                        text = it.licenses.firstOrNull()?.licenseContent
                            ?: "Can't find license text"
                    )
                },
                buttons = {
                    TextButton(
                        onClick = { selectedLib = null }
                    ) {
                        Text("Close")
                    }
                }
            )
        }

        Crossfade(
            targetState = libsState.value,
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {
            when (it) {
                null -> CircularProgressIndicator(Modifier.fillMaxSize().wrapContentSize())
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(BundledFontCredits) { font ->
                            AppListItem(
                                onClick = { selectedFont = font },
                                headlineContent = { Text(font.name) },
                                supportingContent = { Text("SIL Open Font License 1.1") }
                            )
                        }
                        item {
                            val uriHandler = LocalUriHandler.current
                            AppListItem(
                                onClick = { uriHandler.openUri(PitchAccentCreditUrl) },
                                headlineContent = { Text("Kanjium pitch accent data") },
                                supportingContent = {
                                    Text("CC BY-SA 4.0 · $PitchAccentCreditUrl")
                                }
                            )
                        }
                        item {
                            val uriHandler = LocalUriHandler.current
                            AppListItem(
                                onClick = { uriHandler.openUri(SoundPartsCreditUrl) },
                                headlineContent = { Text("KanjiKodama sound parts of kanji") },
                                supportingContent = {
                                    Text("From KANJIDIC2 and KanjiVG, CC BY-SA · $SoundPartsCreditUrl")
                                }
                            )
                        }
                        items(it.libraries) {
                            AppListItem(
                                onClick = { selectedLib = it },
                                headlineContent = { Text(it.name) },
                                supportingContent = {
                                    Text(
                                        text = it.licenses.joinToString { it.name }
                                    )
                                }
                            )
                        }
                    }
                }

            }
        }

    }

}
