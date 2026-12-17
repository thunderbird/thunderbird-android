package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.core.ui.contract.mvi.BaseViewModel
import net.thunderbird.feature.mail.message.composer.editor.ComposedBodyContent
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlEditorDocumentCodec
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Effect
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

internal class HtmlMessageEditorViewModel(
    private val codec: HtmlEditorDocumentCodec,
    private val sanitizer: HtmlMessageBodySanitizer,
) : BaseViewModel<State, Event, Effect>(initialState = State()),
    HtmlMessageEditorContract.ViewModel {

    private val history = EditorHistory()

    override fun event(event: Event) {
        when (event) {
            is Event.TextEvent -> onTextEvent(event)
            is Event.FormattingEvent -> commit(state.value.applyFormatting(event))
            is Event.LinkEvent -> onLinkEvent(event)
            is Event.SurfaceEvent -> onSurfaceEvent(event)
            is Event.HistoryEvent -> onHistoryEvent(event)
            is Event.ContentEvent -> onContentEvent(event)
        }
    }

    fun currentComposedBodyContent(): ComposedBodyContent {
        val current = state.value
        return when {
            current.editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED -> ComposedBodyContent(
                plainText = current.document.toPlainText(),
                htmlFragment = null,
                hasRichFormatting = false,
                cursorPosition = current.selectionStart,
            )

            current.surfaceMode == SurfaceMode.RAW_HTML -> {
                val sanitized = sanitizer.sanitize(current.rawHtmlText)
                ComposedBodyContent(
                    plainText = codec.htmlToPlainText(sanitized),
                    htmlFragment = sanitized,
                    hasRichFormatting = current.hasRichContent(),
                    cursorPosition = 0,
                )
            }

            else -> ComposedBodyContent(
                plainText = current.document.toPlainText(),
                htmlFragment = codec.serializeToHtml(current.document),
                hasRichFormatting = current.hasRichContent(),
                cursorPosition = current.document.globalOffset(current.activeBlockIndex, current.selectionStart),
            )
        }
    }

    private fun onTextEvent(event: Event.TextEvent) {
        val current = state.value
        // The dialogs own the input while shown.
        if (current.showLinkDialog || current.showSimplifyHtmlWarningDialog) return

        val isWysiwyg = current.surfaceMode == SurfaceMode.WYSIWYG
        val updated = when (event) {
            is Event.BlockTextChanged -> if (isWysiwyg) current.editBlockText(event) else current

            is Event.BackspaceAtStart -> if (isWysiwyg) current.backspaceAtStart(event.blockIndex) else current

            is Event.RawHtmlChanged -> if (isWysiwyg) {
                current
            } else {
                current.copy(
                    rawHtmlText = event.html,
                    selectionStart = event.selectionStart.coerceIn(0, event.html.length),
                    selectionEnd = event.selectionEnd.coerceIn(0, event.html.length),
                )
            }
        }
        if (updated == current) return

        commit(updated, coalesceKey = typingCoalesceKey(current, updated))
        if (updated.activeBlockIndex != current.activeBlockIndex && event.changesBlockStructure(current, updated)) {
            emitEffect(Effect.RequestFocus)
        }
    }

    private fun onLinkEvent(event: Event.LinkEvent) {
        val current = state.value
        when (event) {
            Event.OpenLinkDialog -> publish(current.openLinkDialog())

            Event.DismissLinkDialog -> publish(current.copy(showLinkDialog = false, linkDialogError = false))

            Event.RemoveLink -> commit(current.removeLink())

            is Event.ConfirmLink -> {
                val url = normalizeLinkUrl(event.url)
                if (url == null) {
                    publish(current.copy(linkDialogError = true))
                } else if (current.isFormattingAvailable) {
                    commit(current.applyLink(url))
                    emitEffect(Effect.RequestFocus)
                }
            }
        }
    }

    private fun onSurfaceEvent(event: Event.SurfaceEvent) {
        val current = state.value
        if (current.editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED) return

        val isRawHtml = current.surfaceMode == SurfaceMode.RAW_HTML
        when (event) {
            Event.ToggleRawHtmlMode -> if (isRawHtml) {
                leaveRawHtml(simplifyConfirmed = false)
            } else {
                showSurface(current.toRawHtmlSurface(codec), contentModified = false)
            }

            Event.ConfirmSimplifyComplexHtml -> if (isRawHtml) leaveRawHtml(simplifyConfirmed = true)

            Event.CancelSimplifyComplexHtml -> publish(current.copy(showSimplifyHtmlWarningDialog = false))
        }
    }

    private fun leaveRawHtml(simplifyConfirmed: Boolean) {
        val current = state.value
        val result = codec.parseHtml(current.rawHtmlText)
        if (result.containsUnsupportedComplexHtml && !simplifyConfirmed) {
            publish(current.copy(showSimplifyHtmlWarningDialog = true, containsComplexRawHtml = true))
        } else {
            // Parsing can be lossy, so keep the source around for undo.
            history.record(current)
            val updated = current.toWysiwygSurface(result)
            val modified = simplifyConfirmed || codec.serializeToHtml(updated.document) != result.sanitizedHtml
            showSurface(updated, contentModified = modified)
        }
    }

    private fun showSurface(updated: State, contentModified: Boolean) {
        val previousRich = state.value.hasRichContent()
        history.endCoalescing()
        publish(updated)
        if (contentModified || updated.hasRichContent() != previousRich) {
            emitEffect(Effect.NotifyContentChanged(updated.hasRichContent()))
        }
        emitEffect(Effect.RequestFocus)
    }

    private fun onHistoryEvent(event: Event.HistoryEvent) {
        val current = state.value
        val snapshot = when (event) {
            Event.Undo -> history.undo(current)
            Event.Redo -> history.redo(current)
        } ?: return

        val restored = current.restoredFrom(snapshot)
        publish(restored)
        emitEffect(Effect.NotifyContentChanged(restored.hasRichContent()))
        emitEffect(Effect.RequestFocus)
    }

    private fun onContentEvent(event: Event.ContentEvent) {
        val current = state.value
        val updated = when (event) {
            is Event.SetPlainText -> current.withNewContent(plainTextDocument(event.text, current.editorMode))

            is Event.SetHtmlContent -> current.withHtmlContent(event.html, codec, sanitizer)

            is Event.RestoreRawHtml -> current.withNewContent(
                document = current.document,
                surfaceMode = SurfaceMode.RAW_HTML,
                rawHtmlText = event.html,
            ).withCursorPosition(event.cursorPosition)

            is Event.SetEditorMode -> current.withEditorMode(event.mode, codec, sanitizer)

            is Event.SetCursorPosition -> current.withCursorPosition(event.position)

            is Event.SetIncognitoKeyboard -> current.copy(incognitoKeyboardEnabled = event.enabled)

            is Event.SetFixedWidthFont -> current.copy(useFixedWidthFont = event.enabled)
        }
        // History must not lead back to content the host has replaced, except across temporary mode locks.
        val hostReplacedContent = event !is Event.SetEditorMode &&
            (updated.document != current.document || updated.rawHtmlText != current.rawHtmlText)
        if (hostReplacedContent) {
            history.clear()
        } else {
            history.endCoalescing()
        }
        publish(updated)
    }

    /** Applies a change made by the user, recording it for undo and notifying about content changes. */
    private fun commit(updated: State, coalesceKey: String? = null) {
        val current = state.value
        val contentChanged = updated.document != current.document || updated.rawHtmlText != current.rawHtmlText
        if (contentChanged) {
            history.record(current, coalesceKey)
        } else {
            history.endCoalescing()
        }
        publish(updated)
        if (contentChanged) {
            emitEffect(Effect.NotifyContentChanged(updated.hasRichContent()))
        }
    }

    private fun publish(updated: State) {
        updateState { updated.withDerivedValues(canUndo = history.canUndo, canRedo = history.canRedo) }
    }
}

/** A split or merge moves the cursor to another input field, unlike the user focusing a different block. */
private fun Event.TextEvent.changesBlockStructure(before: State, after: State): Boolean =
    this is Event.BackspaceAtStart || before.document.blocks.size != after.document.blocks.size

/** Typing a word is undone as a whole. Anything else gets its own undo step. */
private fun typingCoalesceKey(before: State, after: State): String? {
    val (oldText, newText) = if (after.surfaceMode == SurfaceMode.RAW_HTML) {
        before.rawHtmlText to after.rawHtmlText
    } else {
        before.document.blocks.getOrNull(after.activeBlockIndex)?.text.orEmpty() to
            after.document.blocks.getOrNull(after.activeBlockIndex)?.text.orEmpty()
    }
    val typed = newText.getOrNull(after.selectionStart - 1)
    val isTyping = before.document.blocks.size == after.document.blocks.size &&
        newText.length == oldText.length + 1 &&
        typed?.isWhitespace() == false
    return if (isTyping) "typing:${after.activeBlockIndex}" else null
}
