package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import net.thunderbird.components.ui.bolt.atom.DividerHorizontal
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

/** Test tag of the primary input field. The E2E tests look it up as a resource ID. */
internal const val MESSAGE_CONTENT_TEST_TAG = "message_content"

/**
 * The editor doesn't scroll vertically, so it can be embedded in the scrolling compose screen.
 */
@Composable
internal fun HtmlMessageEditorContent(
    state: State,
    onEvent: (Event) -> Unit,
    onFocusChange: (hasFocus: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    focusRequest: Int = 0,
) {
    var hadFocus by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .onFocusChanged {
                if (it.hasFocus != hadFocus) {
                    hadFocus = it.hasFocus
                    onFocusChange(it.hasFocus)
                }
            },
    ) {
        if (state.editorMode == MessageBodyEditorMode.RICH_HTML_AVAILABLE) {
            EditorToolbar(state = state, onEvent = onEvent)
            DividerHorizontal(color = BoltTheme.colors.outlineVariant)
        }

        EditorInputInterceptor(
            incognitoKeyboardEnabled = state.incognitoKeyboardEnabled,
            onDeleteAtStart = { onEvent(Event.BackspaceAtStart(state.activeBlockIndex)) },
        ) {
            EditorSurface(state = state, onEvent = onEvent, focusRequest = focusRequest)
            EditorDialogs(onEvent = onEvent, state = state)
        }
    }
}

@Composable
private fun EditorSurface(
    state: State,
    onEvent: (Event) -> Unit,
    focusRequest: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (state.surfaceMode == SurfaceMode.RAW_HTML) {
            EditorRawHtmlField(state = state, onEvent = onEvent, focusRequest = focusRequest)
        } else {
            state.document.blocks.indices.forEach { index ->
                key(index) {
                    EditorBlockField(
                        state = state,
                        blockIndex = index,
                        onEvent = onEvent,
                        focusRequest = focusRequest,
                    )
                }
            }
        }
    }
}
