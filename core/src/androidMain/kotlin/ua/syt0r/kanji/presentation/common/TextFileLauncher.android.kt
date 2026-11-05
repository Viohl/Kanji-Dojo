package ua.syt0r.kanji.presentation.common

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import ua.syt0r.kanji.core.logger.Logger

@Composable
actual fun rememberTextFileLauncher(): TextFileLauncher {
    val context = LocalContext.current
    val holder = remember { LauncherState() }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val content = holder.contentToSave
        holder.contentToSave = null
        if (uri != null && content != null) context.writeText(uri, content)
    }

    val openLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val callback = holder.onOpened
        holder.onOpened = null
        if (uri != null && callback != null) context.readText(uri)?.let(callback)
    }

    return remember(saveLauncher, openLauncher) {
        object : TextFileLauncher {
            override val isSupported: Boolean = true

            override fun save(suggestedFileName: String, content: String) {
                holder.contentToSave = content
                saveLauncher.launch(suggestedFileName)
            }

            override fun open(onContent: (String) -> Unit) {
                holder.onOpened = onContent
                openLauncher.launch(arrayOf("text/*", "application/csv", "application/octet-stream"))
            }
        }
    }
}

private class LauncherState {
    var contentToSave: String? = null
    var onOpened: ((String) -> Unit)? = null
}

private fun Context.writeText(uri: Uri, content: String) {
    try {
        contentResolver.openOutputStream(uri, "wt")?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    } catch (e: Exception) {
        Logger.e("Can't write $uri: ${e.message}")
    }
}

private fun Context.readText(uri: Uri): String? {
    return try {
        contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (e: Exception) {
        Logger.e("Can't read $uri: ${e.message}")
        null
    }
}
