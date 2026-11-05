package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.Dimens

/**
 * How text is analysed. There is only the tokeniser on the device, so this says so rather than
 * offering a choice.
 */
@Composable
fun TextAnalysisConfigurationDialog(
    isAvailable: Boolean,
    onDismissRequest: () -> Unit
) {
    val strings = resolveString { textAnalysis }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(strings.configurationTitle) },
        content = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMid),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceDim)
                    .padding(horizontal = Dimens.SpacingBig, vertical = Dimens.SpacingMid)
            ) {
                if (isAvailable) Icon(Icons.Outlined.Check, null)
                Column {
                    Text(
                        text = strings.onDeviceTitle,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = if (isAvailable) strings.onDeviceDescription
                        else strings.onDeviceUnavailable,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        buttons = {
            TextButton(onDismissRequest) { Text(strings.close) }
        }
    )
}
