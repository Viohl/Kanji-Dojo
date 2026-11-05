package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.flags.ItemFlag
import ua.syt0r.kanji.core.flags.ItemFlagManager
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import kotlinx.datetime.Instant

@Composable
private fun rememberItemFlags(
    target: NoteTarget,
    flagManager: ItemFlagManager
): List<ItemFlag>? {
    val flags by produceState<List<ItemFlag>?>(initialValue = null, target) {
        flagManager.observeFlags(target).collect { value = it }
    }
    return flags
}

/**
 * Flags the item for Claude with one tap; a long press adds a question first. On a flagged item,
 * either opens the question to edit, or to remove the flag.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemFlagButton(
    target: NoteTarget,
    practiceType: Long?,
    modifier: Modifier = Modifier,
    flagManager: ItemFlagManager = koinInject()
) {
    val strings = resolveString { flags }
    val flags = rememberItemFlags(target, flagManager) ?: return
    val openFlag = flags.firstOrNull { it.resolvedAt == null }

    var showDialog by remember(target) { mutableStateOf(false) }
    if (showDialog) {
        ItemFlagDialog(
            initialText = openFlag?.text.orEmpty(),
            canRemove = openFlag != null,
            onDismissRequest = { showDialog = false },
            onSave = { text ->
                if (openFlag != null) flagManager.updateText(openFlag.id, text)
                else flagManager.flag(target, practiceType, text)
                showDialog = false
            },
            onRemove = {
                openFlag?.let { flagManager.remove(it.id) }
                showDialog = false
            }
        )
    }

    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(
                role = Role.Button,
                onLongClick = { showDialog = true },
                onClick = {
                    if (openFlag == null) flagManager.flag(target, practiceType, null)
                    else showDialog = true
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (openFlag != null) Icons.Filled.Flag else Icons.Outlined.Flag,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 4.dp).size(20.dp)
        )
        Text(
            text = if (openFlag != null) strings.flagged else strings.flag,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ItemFlagDialog(
    initialText: String,
    canRemove: Boolean,
    onDismissRequest: () -> Unit,
    onSave: (String) -> Unit,
    onRemove: () -> Unit
) {
    val strings = resolveString { flags }
    var text by rememberSaveable { mutableStateOf(initialText) }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(strings.dialogTitle) },
        content = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(strings.dialogHint) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
            )
        },
        buttons = {
            if (canRemove) TextButton(onClick = onRemove) { Text(strings.dialogRemove) }
            TextButton(onClick = onDismissRequest) { Text(strings.dialogCancel) }
            TextButton(onClick = { onSave(text) }) { Text(strings.dialogSave) }
        }
    )
}

/** Earlier and current flags on the item with Claude's replies, for its info screen. */
@Composable
fun ItemFlagHistory(
    target: NoteTarget,
    modifier: Modifier = Modifier,
    flagManager: ItemFlagManager = koinInject()
) {
    val strings = resolveString { flags }
    val flags = rememberItemFlags(target, flagManager).orEmpty()
    if (flags.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.historyTitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        flags.forEach { flag ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val created = formatFlagDate(flag.createdAt)
                Text(
                    text = when (val resolved = flag.resolvedAt) {
                        null -> strings.historyOpen(created)
                        else -> strings.historyResolved(created, formatFlagDate(resolved))
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                flag.text?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium)
                }
                flag.reply?.let {
                    Text(
                        text = "${strings.replyLabel}: $it",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

private fun formatFlagDate(instant: Instant): String {
    return instant.toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
}
