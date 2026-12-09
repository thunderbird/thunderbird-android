package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import net.thunderbird.core.ui.contract.mvi.observe
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Effect

/**
 * @param focusRequest Increase this value to move the focus into the editor.
 */
@Composable
internal fun HtmlMessageEditorScreen(
    viewModel: HtmlMessageEditorContract.ViewModel,
    onContentChange: (hasRichFormatting: Boolean) -> Unit,
    onFocusChange: (hasFocus: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    focusRequest: Int = 0,
) {
    val currentOnContentChange by rememberUpdatedState(onContentChange)
    var effectFocusRequests by remember { mutableIntStateOf(0) }

    val (state, dispatch) = viewModel.observe { effect ->
        when (effect) {
            is Effect.NotifyContentChanged -> currentOnContentChange(effect.hasRichFormatting)
            Effect.RequestFocus -> effectFocusRequests++
        }
    }

    HtmlMessageEditorContent(
        state = state.value,
        onEvent = dispatch,
        onFocusChange = onFocusChange,
        modifier = modifier,
        focusRequest = focusRequest + effectFocusRequests,
    )
}
