package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.message.composer.internal.R
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State

/** Input field for a single block of the rich text document. */
@Composable
internal fun EditorBlockField(
    state: State,
    blockIndex: Int,
    onEvent: (Event) -> Unit,
    focusRequest: Int,
    modifier: Modifier = Modifier,
) {
    val block = state.document.blocks[blockIndex]
    val isActive = blockIndex == state.activeBlockIndex
    val spanColors = EditorSpanColors(
        link = BoltTheme.colors.primary,
        codeBackground = BoltTheme.colors.surfaceContainerHighest,
    )
    Row(modifier = modifier.fillMaxWidth().blockDecoration(block.type)) {
        BlockPrefix(document = state.document, blockIndex = blockIndex)
        BlockTextInput(
            state = state,
            blockIndex = blockIndex,
            onEvent = onEvent,
            focusRequest = focusRequest.takeIf { isActive } ?: 0,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BlockTextInput(
    state: State,
    blockIndex: Int,
    onEvent: (Event) -> Unit,
    focusRequest: Int,
    modifier: Modifier = Modifier,
) {
    val block = state.document.blocks[blockIndex]
    val isActive = blockIndex == state.activeBlockIndex
    val spanColors = EditorSpanColors(
        link = BoltTheme.colors.primary,
        codeBackground = BoltTheme.colors.surfaceContainerHighest,
    )
    // Keeps what only the input field knows about, like the region the keyboard is composing.
    var fieldValue by remember { mutableStateOf(TextFieldValue(block.text)) }
    var isFocused by remember { mutableStateOf(false) }
    val value = fieldValue.copy(
        annotatedString = block.toAnnotatedString(spanColors),
        selection = if (isActive) TextRange(state.selectionStart, state.selectionEnd) else fieldValue.selection,
        composition = fieldValue.composition.takeIf { fieldValue.text == block.text },
    )
    val dispatch: (TextFieldValue) -> Unit = {
        onEvent(
            Event.BlockTextChanged(
                blockIndex = blockIndex,
                text = it.text,
                selectionStart = it.selection.start,
                selectionEnd = it.selection.end,
            ),
        )
    }

    EditorTextField(
        value = value,
        onValueChange = { newValue ->
            val textChanged = newValue.text != value.text
            fieldValue = newValue
            // A field losing focus collapses its selection. That must not make its block the active one.
            if (textChanged || isFocused) dispatch(newValue)
        },
        textStyle = blockTextStyle(block.type, state.useFixedWidthFont),
        capitalization = KeyboardCapitalization.Sentences,
        placeholder = stringResource(R.string.message_composer_editor_placeholder)
            .takeIf { state.document.isEmpty() },
        focusRequest = focusRequest,
        isPrimary = isActive,
        modifier = modifier
            .onFocusChanged {
                val gainedFocus = it.isFocused && !isFocused
                isFocused = it.isFocused
                if (gainedFocus && !isActive) dispatch(value)
            }
            .onBackspaceAtStart(value.selection) { onEvent(Event.BackspaceAtStart(blockIndex)) },
    )
}

/** Handles backspace of hardware keyboards when the cursor is at the start of the field. */
private fun Modifier.onBackspaceAtStart(selection: TextRange, action: () -> Unit): Modifier =
    onPreviewKeyEvent { keyEvent ->
        val isBackspaceAtStart = keyEvent.type == KeyEventType.KeyDown &&
            keyEvent.key == Key.Backspace &&
            selection == TextRange.Zero
        if (isBackspaceAtStart) action()
        isBackspaceAtStart
    }

@Composable
private fun BlockPrefix(
    document: RichTextDocument,
    blockIndex: Int,
) {
    val prefix = when (document.blocks[blockIndex].type) {
        BlockType.BulletListItem -> "•"

        BlockType.NumberedListItem -> {
            val number = document.blocks.take(blockIndex + 1)
                .takeLastWhile { it.type == BlockType.NumberedListItem }
                .size
            "$number."
        }

        else -> null
    }
    if (prefix != null) {
        TextBodyLarge(text = prefix, modifier = Modifier.padding(end = BoltTheme.spacings.default))
    }
}

@Composable
private fun Modifier.blockDecoration(type: BlockType): Modifier {
    val quoteColor = BoltTheme.colors.outline
    val barWidth = BoltTheme.spacings.quarter

    return when (type) {
        BlockType.Blockquote ->
            drawBehind { drawRect(color = quoteColor, size = Size(barWidth.toPx(), size.height)) }
                .padding(start = BoltTheme.spacings.default)

        BlockType.CodeBlock -> background(BoltTheme.colors.surfaceContainerHighest)

        BlockType.BulletListItem,
        BlockType.NumberedListItem,
        -> padding(start = BoltTheme.spacings.default)

        BlockType.Paragraph,
        is BlockType.Heading,
        -> this
    }
}

@Composable
private fun blockTextStyle(type: BlockType, useFixedWidthFont: Boolean): TextStyle {
    val style = when {
        type !is BlockType.Heading -> BoltTheme.typography.bodyLarge
        type.level == 1 -> BoltTheme.typography.headlineMedium
        type.level == 2 -> BoltTheme.typography.headlineSmall
        else -> BoltTheme.typography.titleLarge
    }
    val isMonospace = useFixedWidthFont || type == BlockType.CodeBlock

    return style.copy(
        color = BoltTheme.colors.onSurface,
        fontFamily = if (isMonospace) FontFamily.Monospace else style.fontFamily,
    )
}
