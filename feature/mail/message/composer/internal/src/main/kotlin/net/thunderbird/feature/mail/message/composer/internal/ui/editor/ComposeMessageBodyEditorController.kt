package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.core.ui.theme.api.Theme
import net.thunderbird.core.ui.theme.api.ThemeManager
import net.thunderbird.feature.mail.message.composer.editor.ComposedBodyContent
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorController
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorListener
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

private const val KEY_PREFIX = "net.thunderbird.feature.mail.message.composer.editor."
private const val KEY_EDITOR_MODE = KEY_PREFIX + "editorMode"
private const val KEY_RAW_HTML = KEY_PREFIX + "rawHtml"
private const val KEY_HTML = KEY_PREFIX + "html"
private const val KEY_PLAIN_TEXT = KEY_PREFIX + "plainText"
private const val KEY_CURSOR_POSITION = KEY_PREFIX + "cursorPosition"
private const val MAX_BUNDLE_TEXT_CHARS = 128_000

/** Hosts the Compose message body editor in a [View] hierarchy. */
@Suppress("TooManyFunctions")
internal class ComposeMessageBodyEditorController(
    context: Context,
    listener: MessageBodyEditorListener,
    private val viewModel: HtmlMessageEditorViewModel,
    themeProvider: FeatureThemeProvider,
    themeManager: ThemeManager,
) : MessageBodyEditorController {

    private val focusRequest = mutableIntStateOf(0)

    override val view: View = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
        setContent {
            themeProvider.WithTheme(darkTheme = themeManager.messageComposeTheme == Theme.DARK) {
                Surface(modifier = Modifier.fillMaxWidth()) {
                    HtmlMessageEditorScreen(
                        viewModel = viewModel,
                        onContentChange = listener::onContentChanged,
                        onFocusChange = listener::onEditorFocusChanged,
                        focusRequest = focusRequest.intValue,
                    )
                }
            }
        }
    }

    override fun getContent(): ComposedBodyContent = viewModel.currentComposedBodyContent()

    override fun isEmpty(): Boolean {
        val state = viewModel.state.value
        return if (state.surfaceMode == SurfaceMode.RAW_HTML) {
            state.rawHtmlText.isBlank()
        } else {
            state.document.isEmpty()
        }
    }

    override fun setPlainText(text: String) {
        viewModel.event(Event.SetPlainText(text))
    }

    override fun setHtmlContent(html: String) {
        viewModel.event(Event.SetHtmlContent(html))
    }

    override fun setCursorPosition(position: Int) {
        viewModel.event(Event.SetCursorPosition(position))
    }

    override fun setEditorMode(mode: MessageBodyEditorMode) {
        viewModel.event(Event.SetEditorMode(mode))
    }

    override fun setIncognitoKeyboardEnabled(enabled: Boolean) {
        viewModel.event(Event.SetIncognitoKeyboard(enabled))
    }

    override fun setUseFixedWidthFont(enabled: Boolean) {
        viewModel.event(Event.SetFixedWidthFont(enabled))
    }

    override fun requestEditorFocus() {
        view.requestFocus()
        focusRequest.intValue++
    }

    override fun saveInstanceState(outState: Bundle) {
        val state = viewModel.state.value
        outState.putString(KEY_EDITOR_MODE, state.editorMode.name)
        when {
            state.surfaceMode == SurfaceMode.RAW_HTML -> {
                if (state.rawHtmlText.length <= MAX_BUNDLE_TEXT_CHARS) {
                    outState.putString(KEY_RAW_HTML, state.rawHtmlText)
                }
            }

            state.document.hasRichFormatting() -> {
                val html = viewModel.currentComposedBodyContent().htmlFragment
                if (html != null && html.length <= MAX_BUNDLE_TEXT_CHARS) {
                    outState.putString(KEY_HTML, html)
                }
            }

            else -> {
                val plainText = state.document.toPlainText()
                if (plainText.length <= MAX_BUNDLE_TEXT_CHARS) {
                    outState.putString(KEY_PLAIN_TEXT, plainText)
                }
            }
        }
        outState.putInt(KEY_CURSOR_POSITION, viewModel.currentComposedBodyContent().cursorPosition)
    }

    override fun restoreInstanceState(savedInstanceState: Bundle) {
        val modeName = savedInstanceState.getString(KEY_EDITOR_MODE) ?: return
        MessageBodyEditorMode.entries.firstOrNull { it.name == modeName }?.let(::setEditorMode)

        val cursorPosition = savedInstanceState.getInt(KEY_CURSOR_POSITION)
        val rawHtml = savedInstanceState.getString(KEY_RAW_HTML)
        if (rawHtml != null) {
            viewModel.event(Event.RestoreRawHtml(rawHtml, cursorPosition))
        } else {
            val html = savedInstanceState.getString(KEY_HTML)
            if (html != null) {
                setHtmlContent(html)
            } else {
                setPlainText(savedInstanceState.getString(KEY_PLAIN_TEXT).orEmpty())
            }
            setCursorPosition(cursorPosition)
        }
    }
}
