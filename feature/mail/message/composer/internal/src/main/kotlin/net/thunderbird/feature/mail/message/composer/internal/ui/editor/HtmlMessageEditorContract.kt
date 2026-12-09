package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.core.ui.contract.mvi.UnidirectionalViewModel
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument

internal interface HtmlMessageEditorContract {

    enum class SurfaceMode {
        WYSIWYG,
        RAW_HTML,
    }

    data class StashedRichContent(
        val document: RichTextDocument,
        val rawHtmlText: String,
        val surfaceMode: SurfaceMode,
        val containsComplexRawHtml: Boolean,
        val lockedPlainText: String,
    )

    interface ViewModel : UnidirectionalViewModel<State, Event, Effect>

    /**
     * State of the message body editor.
     *
     * [selectionStart] and [selectionEnd] are offsets into the block at [activeBlockIndex] in
     * [SurfaceMode.WYSIWYG], and offsets into [rawHtmlText] in [SurfaceMode.RAW_HTML].
     *
     * When [editorMode] is [MessageBodyEditorMode.PLAIN_TEXT_LOCKED] the [document] consists of a single paragraph
     * block holding the whole text, including line breaks.
     *
     * [pendingInlineStyles] are styles toggled while the selection was collapsed. Each one inverts the style the next
     * typed text would otherwise inherit from its surroundings.
     */
    data class State(
        val document: RichTextDocument = RichTextDocument(),
        val rawHtmlText: String = "",
        val surfaceMode: SurfaceMode = SurfaceMode.WYSIWYG,
        val editorMode: MessageBodyEditorMode = MessageBodyEditorMode.RICH_HTML_AVAILABLE,
        val activeBlockIndex: Int = 0,
        val selectionStart: Int = 0,
        val selectionEnd: Int = 0,
        val pendingInlineStyles: Set<InlineStyle> = emptySet(),
        val activeInlineStyles: Set<InlineStyle> = emptySet(),
        val activeBlockType: BlockType = BlockType.Paragraph,
        val canUndo: Boolean = false,
        val canRedo: Boolean = false,
        val showLinkDialog: Boolean = false,
        val linkDialogInitialUrl: String = "",
        val linkDialogError: Boolean = false,
        val showSimplifyHtmlWarningDialog: Boolean = false,
        val containsComplexRawHtml: Boolean = false,
        val incognitoKeyboardEnabled: Boolean = false,
        val useFixedWidthFont: Boolean = false,
        val stashedRichContent: StashedRichContent? = null,
    )

    sealed interface Event {
        /** Changes to the text or selection made through an input field. */
        sealed interface TextEvent : Event

        /** Changes to inline styles or block types. */
        sealed interface FormattingEvent : Event

        sealed interface LinkEvent : Event

        /** Switching between the rich text and the HTML source surface. */
        sealed interface SurfaceEvent : Event

        sealed interface HistoryEvent : Event

        /** Content and configuration supplied by the host of the editor. */
        sealed interface ContentEvent : Event

        /** A line break in [text] splits the block, except for code blocks and plain text mode. */
        data class BlockTextChanged(
            val blockIndex: Int,
            val text: String,
            val selectionStart: Int,
            val selectionEnd: Int,
        ) : TextEvent

        /** Resets a non-paragraph block to a paragraph, otherwise merges it with the previous block. */
        data class BackspaceAtStart(val blockIndex: Int) : TextEvent

        data class RawHtmlChanged(
            val html: String,
            val selectionStart: Int,
            val selectionEnd: Int = selectionStart,
        ) : TextEvent

        data class ToggleInlineStyle(val style: InlineStyle) : FormattingEvent

        /** Toggles between [blockType] and a paragraph. A heading cycles through the levels instead. */
        data class ToggleBlockType(val blockType: BlockType) : FormattingEvent

        data object ClearFormatting : FormattingEvent

        data object OpenLinkDialog : LinkEvent

        data class ConfirmLink(val url: String) : LinkEvent

        data object RemoveLink : LinkEvent

        data object DismissLinkDialog : LinkEvent

        data object ToggleRawHtmlMode : SurfaceEvent

        data object ConfirmSimplifyComplexHtml : SurfaceEvent

        data object CancelSimplifyComplexHtml : SurfaceEvent

        data object Undo : HistoryEvent

        data object Redo : HistoryEvent

        data class SetPlainText(val text: String) : ContentEvent

        data class SetHtmlContent(val html: String) : ContentEvent

        /** Restores HTML source exactly as it was, without parsing it. */
        data class RestoreRawHtml(val html: String, val cursorPosition: Int) : ContentEvent

        data class SetEditorMode(val mode: MessageBodyEditorMode) : ContentEvent

        /** [position] is an offset into the whole body, with blocks separated by a single line break. */
        data class SetCursorPosition(val position: Int) : ContentEvent

        data class SetIncognitoKeyboard(val enabled: Boolean) : ContentEvent

        data class SetFixedWidthFont(val enabled: Boolean) : ContentEvent
    }

    sealed interface Effect {
        data class NotifyContentChanged(val hasRichFormatting: Boolean) : Effect

        data object RequestFocus : Effect
    }
}
