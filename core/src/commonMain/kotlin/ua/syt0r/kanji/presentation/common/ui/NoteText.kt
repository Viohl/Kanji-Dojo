package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import ua.syt0r.kanji.core.notes.NoteSegment
import ua.syt0r.kanji.core.notes.parseNoteSegments

/** What tapping a link in a note does; provided by the main screen, which can navigate. */
interface NoteLinkHandler {
    fun openLetter(character: String)
    fun openWord(writtenForm: String)

    object None : NoteLinkHandler {
        override fun openLetter(character: String) = Unit
        override fun openWord(writtenForm: String) = Unit
    }
}

val LocalNoteLinkHandler = compositionLocalOf<NoteLinkHandler> { NoteLinkHandler.None }

/** A note with its kanji and `[[word]]` links tappable. */
@Composable
fun NoteText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: (TextLayoutResult) -> Unit = {}
) {
    val handler = LocalNoteLinkHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, handler, linkColor) {
        buildNoteAnnotatedString(text, handler, linkColor)
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = onTextLayout
    )
}

private fun buildNoteAnnotatedString(
    text: String,
    handler: NoteLinkHandler,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    val wordStyle = TextLinkStyles(
        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
    )
    parseNoteSegments(text).forEachIndexed { index, segment ->
        when (segment) {
            is NoteSegment.Plain -> append(segment.text)

            // Every kanji is a link, so they keep the look of the text around them
            is NoteSegment.Kanji -> withLink(
                LinkAnnotation.Clickable(
                    tag = "letter$index",
                    linkInteractionListener = { handler.openLetter(segment.character) }
                )
            ) { append(segment.character) }

            is NoteSegment.WordLink -> withLink(
                LinkAnnotation.Clickable(
                    tag = "word$index",
                    styles = wordStyle,
                    linkInteractionListener = { handler.openWord(segment.text) }
                )
            ) { append(segment.text) }
        }
    }
}
