package ua.syt0r.kanji.presentation.common

import androidx.compose.runtime.Composable

/** Saving text to a file I choose, and reading text from one. Only Android has file dialogs. */
interface TextFileLauncher {

    val isSupported: Boolean

    /** Asks where to save, then writes [content] there. */
    fun save(suggestedFileName: String, content: String)

    /** Asks for a text or CSV file, then passes on its content; nothing if cancelled or unreadable. */
    fun open(onContent: (String) -> Unit)

}

@Composable
expect fun rememberTextFileLauncher(): TextFileLauncher
