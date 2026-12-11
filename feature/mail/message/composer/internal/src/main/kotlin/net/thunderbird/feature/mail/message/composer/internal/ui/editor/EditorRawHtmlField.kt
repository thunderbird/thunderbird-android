package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.message.composer.internal.R
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State

/** Input field for the HTML source of the message body. */
@Composable
internal fun EditorRawHtmlField(
    state: State,
    onEvent: (Event) -> Unit,
    focusRequest: Int,
    modifier: Modifier = Modifier,
) {
    var fieldValue by remember { mutableStateOf(TextFieldValue(state.rawHtmlText)) }
    val value = fieldValue.copy(
        text = state.rawHtmlText,
        selection = TextRange(state.selectionStart, state.selectionEnd),
        composition = fieldValue.composition.takeIf { fieldValue.text == state.rawHtmlText },
    )

    EditorTextField(
        value = value,
        onValueChange = { newValue ->
            fieldValue = newValue
            onEvent(
                Event.RawHtmlChanged(
                    html = newValue.text,
                    selectionStart = newValue.selection.start,
                    selectionEnd = newValue.selection.end,
                ),
            )
        },
        textStyle = BoltTheme.typography.bodyMedium.copy(
            color = BoltTheme.colors.onSurface,
            fontFamily = FontFamily.Monospace,
        ),
        capitalization = KeyboardCapitalization.None,
        placeholder = stringResource(R.string.message_composer_editor_raw_html_placeholder),
        focusRequest = focusRequest,
        isPrimary = true,
        modifier = modifier,
    )
}
