package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Adjusts the keyboard sessions of the text fields in [content].
 *
 * - Asks the keyboard not to learn from the input when [incognitoKeyboardEnabled].
 * - Calls [onDeleteAtStart] for backspace at the start of a field. Software keyboards don't report that otherwise.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun EditorInputInterceptor(
    incognitoKeyboardEnabled: Boolean,
    onDeleteAtStart: () -> Unit,
    content: @Composable () -> Unit,
) {
    val currentOnDeleteAtStart by rememberUpdatedState(onDeleteAtStart)
    val interceptor = remember(incognitoKeyboardEnabled) {
        PlatformTextInputInterceptor { request, nextHandler ->
            val modifiedRequest = PlatformTextInputMethodRequest { outAttributes ->
                val inputConnection = request.createInputConnection(outAttributes)
                if (incognitoKeyboardEnabled) {
                    outAttributes.imeOptions = outAttributes.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                }
                DeleteAtStartInputConnection(inputConnection) { currentOnDeleteAtStart() }
            }
            nextHandler.startInputMethod(modifiedRequest)
        }
    }

    InterceptPlatformTextInput(interceptor = interceptor, content = content)
}

private class DeleteAtStartInputConnection(
    target: InputConnection,
    private val onDeleteAtStart: () -> Unit,
) : InputConnectionWrapper(target, false) {

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
        reportDeleteAtStart(beforeLength)
        return super.deleteSurroundingText(beforeLength, afterLength)
    }

    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
        reportDeleteAtStart(beforeLength)
        return super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
    }

    private fun reportDeleteAtStart(beforeLength: Int) {
        val isAtStart = getTextBeforeCursor(1, 0).isNullOrEmpty() && getSelectedText(0).isNullOrEmpty()
        if (beforeLength > 0 && isAtStart) onDeleteAtStart()
    }
}
