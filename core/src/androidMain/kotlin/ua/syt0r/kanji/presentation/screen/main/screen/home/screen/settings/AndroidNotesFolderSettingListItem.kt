package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.notes.NotesFolderState
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState

class AndroidNotesFolderSettingListItem(
    private val notesManager: NotesManager
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val state by notesManager.folderState.collectAsState()
        SettingsNotesFolder(
            state = state,
            onFolderPicked = { notesManager.setFolder(it) },
            onClear = { notesManager.setFolder(null) }
        )
    }

}

@Composable
private fun SettingsNotesFolder(
    state: NotesFolderState,
    onFolderPicked: (String) -> Unit,
    onClear: () -> Unit
) {

    val strings = resolveString { notes }
    val context = LocalContext.current

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                .onSuccess { onFolderPicked(uri.toString()) }
                .onFailure { Logger.e("Can't keep access to notes folder: ${it.message}") }
        }
    )

    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        MultiplatformDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(strings.folderTitle) },
            content = {
                Text(state.folderName ?: state.folderUri.orEmpty())
                Text(strings.lastImport(state.lastImportTime?.formatted()))
                Text(strings.folderDialogMessage)
            },
            contentVerticalArrangement = Arrangement.spacedBy(8.dp),
            buttons = {
                TextButton(
                    onClick = {
                        onClear()
                        showDialog = false
                    }
                ) { Text(strings.folderClear) }
                TextButton(
                    onClick = {
                        showDialog = false
                        folderPicker.launch(null)
                    }
                ) { Text(strings.folderChange) }
                TextButton(onClick = { showDialog = false }) { Text(strings.folderClose) }
            }
        )
    }

    val subtitle = when (state.folderUri) {
        null -> strings.folderNotSet
        else -> listOf(
            state.folderName ?: state.folderUri,
            strings.lastImport(state.lastImportTime?.formatted())
        ).joinToString("\n")
    }

    SettingsTextButton(
        title = strings.folderTitle,
        subtitle = subtitle,
        onClick = {
            if (state.folderUri == null) folderPicker.launch(null)
            else showDialog = true
        }
    )

}

private fun Instant.formatted(): String {
    val dateTime = toLocalDateTime(TimeZone.currentSystemDefault())
    return "%04d-%02d-%02d %02d:%02d".format(
        dateTime.year, dateTime.monthNumber, dateTime.dayOfMonth, dateTime.hour, dateTime.minute
    )
}
