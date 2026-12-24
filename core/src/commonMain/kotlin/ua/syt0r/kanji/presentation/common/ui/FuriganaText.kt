package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.withLink
import ua.syt0r.kanji.core.japanese.isKanji
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.presentation.common.copyCentered
import kotlin.math.max


@Composable
fun FuriganaText(
    furiganaString: FuriganaString,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    textStyle: TextStyle = LocalTextStyle.current.copyCentered(),
    annotationTextStyle: TextStyle = MaterialTheme.typography.bodySmall.copyCentered(),
    annotatedCompoundColor: (compoundIndex: Int) -> Color? = { null },
    /** Characters of the text (not counting furigana) to draw in [highlightColor]. */
    highlightRange: IntRange? = null,
    highlightColor: Color = MaterialTheme.colorScheme.primary,
    /** When set, each kanji of the text is tappable and reports itself. */
    onKanjiClick: ((String) -> Unit)? = null
) {

    val coloredTextStyle = textStyle.copy(color)
    val coloredAnnotationStyle = annotationTextStyle.copy(color)
    val highlightedCompounds = furiganaString.highlightedCompounds(highlightRange)

    BasicText(
        text = getFuriganaAnnotatedString(furiganaString, highlightRange, highlightColor, onKanjiClick),
        inlineContent = getInlineContent(
            furiganaString = furiganaString,
            contentTextStyle = coloredTextStyle,
            annotationTextStyle = coloredAnnotationStyle,
            annotatedCompoundColor = {
                annotatedCompoundColor(it) ?: highlightColor.takeIf { _ -> it in highlightedCompounds }
            },
            onKanjiClick = onKanjiClick
        ),
        style = coloredTextStyle,
        modifier = modifier
    )

}

@Composable
fun ClickableFuriganaText(
    furiganaString: FuriganaString,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    annotationTextStyle: TextStyle = MaterialTheme.typography.bodySmall,
    /** Characters of the text (not counting furigana) to draw in [highlightColor]. */
    highlightRange: IntRange? = null,
    highlightColor: Color = MaterialTheme.colorScheme.primary
) {

    val coloredTextStyle = textStyle.copy(color)
    val coloredAnnotationStyle = annotationTextStyle.copy(color)
    val highlightedCompounds = furiganaString.highlightedCompounds(highlightRange)

    BasicText(
        text = getFuriganaAnnotatedString(furiganaString, highlightRange, highlightColor),
        inlineContent = getInlineContent(
            furiganaString = furiganaString,
            contentTextStyle = coloredTextStyle,
            annotationTextStyle = coloredAnnotationStyle,
            inlineContent = { index, text, annotation ->
                val isHighlighted = index in highlightedCompounds
                ClickableInlineFurigana(
                    text = text,
                    annotation = annotation,
                    contentTextStyle = coloredTextStyle.run { if (isHighlighted) copy(highlightColor) else this },
                    annotationTextStyle = coloredAnnotationStyle
                        .run { if (isHighlighted) copy(highlightColor) else this },
                    onCLick = onClick
                )
            }
        ),
        style = coloredTextStyle,
        modifier = modifier,
    )

}

private const val ZeroWidthSpace = "\u200B"

/** Indices of the compounds with annotation that [range] touches; their colour is set whole. */
private fun FuriganaString.highlightedCompounds(range: IntRange?): Set<Int> {
    if (range == null) return emptySet()
    var start = 0
    return buildSet {
        compounds.forEachIndexed { index, compound ->
            val end = start + compound.text.length
            if (compound.annotation != null && range.first < end && range.last >= start) add(index)
            start = end
        }
    }
}

private fun getFuriganaAnnotatedString(
    furiganaString: FuriganaString,
    highlightRange: IntRange? = null,
    highlightColor: Color = Color.Unspecified,
    onKanjiClick: ((String) -> Unit)? = null
): AnnotatedString {
    return buildAnnotatedString {
        var start = 0
        furiganaString.compounds.forEachIndexed { index, furigana ->
            val compoundStart = start
            start += furigana.text.length
            if (furigana.annotation == null) {
                val from = (highlightRange?.first ?: 0).coerceAtLeast(compoundStart) - compoundStart
                val to = ((highlightRange?.last ?: -1) + 1).coerceAtMost(start) - compoundStart
                if (highlightRange != null && from < to) {
                    appendClickable(furigana.text.substring(0, from), onKanjiClick)
                    withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                        appendClickable(furigana.text.substring(from, to), onKanjiClick)
                    }
                    appendClickable(furigana.text.substring(to), onKanjiClick)
                } else {
                    appendClickable(furigana.text, onKanjiClick)
                }
            } else {
                /*
                 * Adding invisible character to fix alignment issues when there's nothing except
                 * for inline content in the text
                 */
                append(ZeroWidthSpace)
                appendInlineContent(index.toString(), furigana.text)
            }
        }
    }
}

/** Appends [text], with each kanji in it a link to [onKanjiClick] when that is set. */
private fun AnnotatedString.Builder.appendClickable(text: String, onKanjiClick: ((String) -> Unit)?) {
    text.forEach { character ->
        if (onKanjiClick != null && character.isKanji()) {
            val kanji = character.toString()
            withLink(LinkAnnotation.Clickable(kanji) { onKanjiClick(kanji) }) { append(kanji) }
        } else {
            append(character)
        }
    }
}

private fun clickableAnnotatedString(text: String, onKanjiClick: ((String) -> Unit)?) =
    buildAnnotatedString { appendClickable(text, onKanjiClick) }

@Composable
private fun getInlineContent(
    furiganaString: FuriganaString,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle,
    annotatedCompoundColor: (compoundIndex: Int) -> Color? = { null },
    onKanjiClick: ((String) -> Unit)? = null,
    inlineContent: (@Composable (compoundIndex: Int, text: String, annotation: String) -> Unit)? = null
): Map<String, InlineTextContent> {

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    return furiganaString.compounds.asSequence()
        .mapIndexed { index, furiganaAnnotatedCharacter ->
            val annotation = furiganaAnnotatedCharacter.annotation
                ?: return@mapIndexed index to null

            val textMeasures = AnnotatedString(furiganaAnnotatedCharacter.text)
                .let { textMeasurer.measure(it, contentTextStyle) }
                .size

            val furiganaMeasures = AnnotatedString(annotation)
                .let { textMeasurer.measure(it, annotationTextStyle, maxLines = 1) }
                .size

            // Making item a bit larger, exact size get clipped sometimes, especially on desktop
            val itemWidthPx = max(textMeasures.width, furiganaMeasures.width) * 1.1f
            val itemHeightPx = textMeasures.height + furiganaMeasures.height * 1.1f

            index to InlineTextContent(
                placeholder = Placeholder(
                    width = with(density) { itemWidthPx.toSp() },
                    height = with(density) { itemHeightPx.toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom
                ),
                children = {
                    if (inlineContent != null) {
                        inlineContent(index, furiganaAnnotatedCharacter.text, annotation)
                    } else {
                        val compoundColor = annotatedCompoundColor(index)
                        DefaultInlineFurigana(
                            text = furiganaAnnotatedCharacter.text,
                            annotation = annotation,
                            contentTextStyle = compoundColor
                                ?.let { contentTextStyle.copy(it) } ?: contentTextStyle,
                            annotationTextStyle = compoundColor
                                ?.let { annotationTextStyle.copy(it) } ?: annotationTextStyle,
                            onKanjiClick = onKanjiClick
                        )
                    }
                }
            )
        }
        .filter { it.second != null }
        .map { it.first.toString() to it.second!! }
        .toMap()
}

@Composable
private fun DefaultInlineFurigana(
    text: String,
    annotation: String,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle,
    onKanjiClick: ((String) -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(
            text = annotation,
            style = annotationTextStyle,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Text(
            text = clickableAnnotatedString(text, onKanjiClick),
            style = contentTextStyle,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ClickableInlineFurigana(
    text: String,
    annotation: String,
    contentTextStyle: TextStyle,
    annotationTextStyle: TextStyle,
    onCLick: (text: String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().clickable { onCLick(text) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = annotation,
            style = annotationTextStyle,
            maxLines = 1,
            modifier = Modifier.weight(1f).wrapContentSize(Alignment.BottomCenter)
        )
        Text(
            text = text,
            style = contentTextStyle
        )
    }
}