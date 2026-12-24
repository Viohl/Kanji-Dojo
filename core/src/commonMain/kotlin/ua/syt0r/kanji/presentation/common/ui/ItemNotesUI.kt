package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.ui.focus.focusProperties
import androidx.compose.runtime.MutableState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.runBlocking
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.notes.ItemNotes
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString

private const val CollapsedNoteMaxLines = 2
private val MinTouchTargetHeight = 48.dp
private const val AutosaveDelayMillis = 2000L
private const val SeenAfterMillis = 1500L

@Composable
fun rememberItemNotes(
    target: NoteTarget,
    notesManager: NotesManager = koinInject()
): State<ItemNotes?> {
    // Keyed by target so another item's notes are never shown while the new ones load
    return produceState<ItemNotes?>(initialValue = null, target) {
        notesManager.observeNotes(target).collect { value = it }
    }
}

/**
 * Notes shown on practice screens. Only call this once the answer has been revealed, so the notes
 * never give the answer away. Includes a button to write or edit my note.
 */
@Composable
fun ItemNotesPracticeSection(
    target: NoteTarget,
    practiceType: Long,
    modifier: Modifier = Modifier,
    notesManager: NotesManager = koinInject()
) {
    val strings = resolveString { notes }
    val notes = rememberItemNotes(target, notesManager).value ?: return

    var showEditDialog by remember(target) { mutableStateOf(false) }
    if (showEditDialog) {
        MyNoteEditDialog(
            initialText = notes.mine?.text.orEmpty(),
            onDismissRequest = { showEditDialog = false },
            onSave = {
                notesManager.saveMyNote(target, it)
                showEditDialog = false
            }
        )
    }

    Column(
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {

        notes.mine?.let {
            NoteLabel(strings.myNoteLabel)
            CollapsibleNoteText(text = it.text, resetKey = target)
        }

        notes.claude?.let {
            ClaudeNoteBlock(it.text, target, notes.claudeIsUnread, notesManager, strings.claudeLabel) {
                CollapsibleNoteText(text = it.text, resetKey = target)
            }
        }

        Row(
            modifier = Modifier.align(Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ItemFlagButton(target = target, practiceType = practiceType)
            TextButton(onClick = { showEditDialog = true }) {
                Icon(Icons.Outlined.EditNote, null, Modifier.padding(end = 4.dp))
                Text(if (notes.mine == null) strings.addButton else strings.editButton)
            }
        }

    }
}

/**
 * Before the answer: a button that opens my own note as a hint, for an item that has one. Claude's
 * note isn't offered, as it often spells the answer out. After it: a line saying the hint was used.
 */
@Composable
fun NoteHintSection(
    target: NoteTarget,
    isOpen: MutableState<Boolean>,
    isRevealed: Boolean,
    modifier: Modifier = Modifier,
    notesManager: NotesManager = koinInject()
) {
    if (isRevealed && !isOpen.value) return
    val strings = resolveString { notes }

    if (isRevealed) {
        Text(
            text = strings.hintUsed,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    val note = rememberItemNotes(target, notesManager).value?.mine ?: return
    if (isOpen.value) {
        Column(
            modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NoteLabel(strings.myNoteLabel)
            CollapsibleNoteText(text = note.text, resetKey = target)
        }
    } else {
        TextButton(
            onClick = { isOpen.value = true },
            // The keyboard stays with the answer: the typing field, or the space bar's reveal
            modifier = modifier.focusProperties { canFocus = false }
        ) {
            Text(strings.hintButton)
        }
    }
}

/**
 * Read-only notes on a kanji, labelled with it, for screens showing a word. Draws nothing when the
 * kanji has no notes. Only call this once the answer has been revealed.
 */
@Composable
fun LetterNotesSummary(
    character: String,
    modifier: Modifier = Modifier,
    notesManager: NotesManager = koinInject()
) {
    val strings = resolveString { notes }
    val target = remember(character) { NoteTarget.letter(character) }
    val notes = rememberItemNotes(target, notesManager).value ?: return
    if (notes.mine == null && notes.claude == null) return

    Column(
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        notes.mine?.let {
            NoteLabel("$character · ${strings.myNoteLabel}")
            CollapsibleNoteText(text = it.text, resetKey = target)
        }
        notes.claude?.let {
            ClaudeNoteBlock(
                it.text, target, notes.claudeIsUnread, notesManager,
                "$character · ${strings.claudeLabel}"
            ) {
                CollapsibleNoteText(text = it.text, resetKey = target)
            }
        }
    }
}

/**
 * Notes section of the info screen: my note is edited inline and saved when editing finishes
 * (focus lost, leaving the screen, or a pause in typing); Claude's note is read-only.
 */
@Composable
fun ItemNotesInfoSection(
    target: NoteTarget,
    modifier: Modifier = Modifier,
    notesManager: NotesManager = koinInject()
) {
    val strings = resolveString { notes }
    val notes = rememberItemNotes(target, notesManager).value

    var text by rememberSaveable(target) { mutableStateOf<String?>(null) }
    var isFocused by remember(target) { mutableStateOf(false) }
    var isEditing by rememberSaveable(target) { mutableStateOf(false) }
    val focusRequester = remember(target) { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var lastSavedText by remember(target) { mutableStateOf<String?>(null) }
    // Text handed to the save queue but not yet seen back from the database
    var pendingText by remember(target) { mutableStateOf<String?>(null) }

    // Follow the stored note while not editing, so changes made elsewhere show up here
    LaunchedEffect(notes, isFocused) {
        if (notes == null || isFocused) return@LaunchedEffect
        val stored = notes.mine?.text.orEmpty()
        if (pendingText != null && stored != pendingText) return@LaunchedEffect
        pendingText = null
        lastSavedText = stored
        text = stored
    }

    val saveIfChanged = {
        val current = text
        if (current != null && lastSavedText != null && current.trim() != lastSavedText!!.trim()) {
            notesManager.saveMyNote(target, current)
            lastSavedText = current.trim()
            pendingText = current.trim()
        }
    }
    val updatedSaveIfChanged = rememberUpdatedState(saveIfChanged)

    LaunchedEffect(target) {
        snapshotFlow { text }.collectLatest {
            delay(AutosaveDelayMillis)
            updatedSaveIfChanged.value()
        }
    }

    DisposableEffect(target) {
        onDispose { updatedSaveIfChanged.value() }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.sectionTitle,
                style = MaterialTheme.typography.titleLarge
            )
            ItemFlagButton(target = target, practiceType = null)
        }

        // A text field can't hold links, so a written note is shown as text until it's being edited
        val currentText = text
        if (isEditing || isFocused || currentText.isNullOrEmpty()) {
            OutlinedTextField(
                value = text.orEmpty(),
                onValueChange = { text = it },
                enabled = text != null,
                // M3 hides the placeholder behind the label until focused, so an empty
                // unfocused field shows the hint as its label instead
                label = {
                    Text(if (text.isNullOrEmpty() && !isFocused) strings.myNoteHint else strings.myNoteLabel)
                },
                placeholder = { Text(strings.myNoteHint) },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        if (isFocused && !it.isFocused) {
                            saveIfChanged()
                            isEditing = false
                        }
                        isFocused = it.isFocused
                    }
            )
            if (isFocused) {
                TextButton(
                    onClick = { focusManager.clearFocus() },
                    modifier = Modifier.align(Alignment.End)
                ) { Text(strings.doneButton) }
            }
            LaunchedEffect(isEditing) {
                if (isEditing) focusRequester.requestFocus()
            }
        } else {
            NoteLabel(strings.myNoteLabel)
            SelectionContainer { NoteText(text = currentText) }
            TextButton(
                onClick = { isEditing = true },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Outlined.EditNote, null, Modifier.padding(end = 4.dp))
                Text(strings.editButton)
            }
        }

        notes?.claude?.let {
            ClaudeNoteBlock(it.text, target, notes.claudeIsUnread, notesManager, strings.claudeLabel) {
                SelectionContainer {
                    NoteText(text = it.text)
                }
            }
        }

        ItemFlagHistory(target = target)

    }
}

@Composable
fun MyNoteEditDialog(
    initialText: String,
    onDismissRequest: () -> Unit,
    onSave: (String) -> Unit
) {
    val strings = resolveString { notes }
    var text by rememberSaveable { mutableStateOf(initialText) }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(strings.dialogTitle) },
        content = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(strings.myNoteHint) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
            )
        },
        buttons = {
            TextButton(onClick = onDismissRequest) { Text(strings.dialogCancel) }
            TextButton(onClick = { onSave(text) }) { Text(strings.dialogSave) }
        }
    )
}

/**
 * Claude's note with its label and, until it has been on screen for a moment in this form, a small
 * dot. Off-screen items of a list can be composed ahead of time, so it checks it's really visible.
 */
@Composable
private fun ClaudeNoteBlock(
    text: String,
    target: NoteTarget,
    isUnread: Boolean,
    notesManager: NotesManager,
    label: String,
    content: @Composable () -> Unit
) {
    var isOnScreen by remember { mutableStateOf(false) }

    LaunchedEffect(target, text, isUnread, isOnScreen) {
        if (isUnread && isOnScreen) {
            delay(SeenAfterMillis)
            notesManager.markClaudeNoteSeen(target, text)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.onGloballyPositioned {
            isOnScreen = it.boundsInWindow().height > 0f
        }
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NoteLabel(label)
            if (isUnread) {
                val dotColor = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
        content()
    }
}

@Composable
private fun NoteLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Long notes are collapsed to a couple of lines; tap to expand or collapse. */
@Composable
private fun CollapsibleNoteText(
    text: String,
    resetKey: Any
) {
    val strings = resolveString { notes }
    val preferences = koinInject<PreferencesContract.PracticePreferences>()
    // Read before the first frame so a note never flashes collapsed; a hand toggle then sticks
    // until the card, screen or text changes
    val expandByDefault = remember { runBlocking { preferences.expandNotesByDefault.get() } }
    var expanded by remember(resetKey, text) { mutableStateOf(expandByDefault) }
    var isOverflowing by remember(resetKey, text) { mutableStateOf(false) }
    // Short notes have nothing to expand, even when notes open expanded
    val canToggle = isOverflowing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = canToggle) { expanded = !expanded }
            .animateContentSize()
    ) {
        NoteText(
            text = text,
            maxLines = if (expanded) Int.MAX_VALUE else CollapsedNoteMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { isOverflowing = it.hasVisualOverflow || it.lineCount > CollapsedNoteMaxLines }
        )
        if (canToggle) {
            // The whole width and at least 48 dp tall, so the link is easy to hit
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchTargetHeight)
            ) {
                Text(
                    text = if (expanded) strings.showLess else strings.showMore,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
