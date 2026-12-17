package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.theme.BoltTheme

/**
 * Borderless multiline input field of the editor.
 *
 * @param focusRequest The field requests the focus whenever this changes to a value above zero.
 * @param isPrimary Whether this is the field the E2E tests type into.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun EditorTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    textStyle: TextStyle,
    capitalization: KeyboardCapitalization,
    placeholder: String?,
    focusRequest: Int,
    isPrimary: Boolean,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) focusRequester.requestFocus()
    }
    val testTagModifier = if (isPrimary) {
        Modifier
            .semantics { testTagsAsResourceId = true }
            .testTag(MESSAGE_CONTENT_TEST_TAG)
    } else {
        Modifier
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            autoCorrectEnabled = capitalization != KeyboardCapitalization.None,
        ),
        cursorBrush = SolidColor(BoltTheme.colors.primary),
        modifier = modifier
            .focusRequester(focusRequester)
            .then(testTagModifier),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BoltTheme.spacings.default, vertical = BoltTheme.spacings.quarter),
            ) {
                if (placeholder != null && value.text.isEmpty()) {
                    TextBodyLarge(text = placeholder, color = BoltTheme.colors.onSurfaceVariant)
                }
                innerTextField()
            }
        },
    )
}
