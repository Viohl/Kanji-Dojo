package ua.syt0r.kanji.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberTextFileLauncher(): TextFileLauncher = remember {
    object : TextFileLauncher {
        override val isSupported: Boolean = false
        override fun save(suggestedFileName: String, content: String) = Unit
        override fun open(onContent: (String) -> Unit) = Unit
    }
}
