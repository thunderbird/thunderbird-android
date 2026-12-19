package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import net.thunderbird.components.ui.bolt.atom.button.ButtonIcon
import net.thunderbird.components.ui.bolt.atom.button.ButtonIconToggle
import net.thunderbird.components.ui.bolt.atom.button.ButtonText
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.feature.mail.message.composer.internal.R
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

@Composable
internal fun EditorToolbar(
    state: State,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRawHtml = state.surfaceMode == SurfaceMode.RAW_HTML

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        ButtonText(
            text = stringResource(
                if (isRawHtml) {
                    R.string.message_composer_editor_show_rich_text
                } else {
                    R.string.message_composer_editor_show_html_source
                },
            ),
            onClick = { onEvent(Event.ToggleRawHtmlMode) },
        )
        ToolbarAction(
            imageVector = Icons.Outlined.Undo,
            description = R.string.message_composer_editor_undo,
            onClick = { onEvent(Event.Undo) },
            enabled = state.canUndo,
        )
        ToolbarAction(
            imageVector = Icons.Outlined.Redo,
            description = R.string.message_composer_editor_redo,
            onClick = { onEvent(Event.Redo) },
            enabled = state.canRedo,
        )
        if (!isRawHtml) {
            InlineStyleActions(state = state, onEvent = onEvent)
            BlockTypeActions(state = state, onEvent = onEvent)
            LinkActions(state = state, onEvent = onEvent)
        }
    }
}

@Composable
private fun RowScope.InlineStyleActions(
    onEvent: (Event) -> Unit,
    state: State,
) {
    val actions = listOf(
        Triple(InlineStyle.Bold, Icons.Outlined.FormatBold, R.string.message_composer_editor_bold),
        Triple(InlineStyle.Italic, Icons.Outlined.FormatItalic, R.string.message_composer_editor_italic),
        Triple(InlineStyle.Underline, Icons.Outlined.FormatUnderlined, R.string.message_composer_editor_underline),
        Triple(
            InlineStyle.Strikethrough,
            Icons.Outlined.FormatStrikethrough,
            R.string.message_composer_editor_strikethrough,
        ),
        Triple(InlineStyle.InlineCode, Icons.Outlined.Code, R.string.message_composer_editor_inline_code),
    )
    actions.forEach { (style, imageVector, description) ->
        ToolbarToggle(
            checked = style in state.activeInlineStyles,
            imageVector = imageVector,
            description = description,
            onClick = { onEvent(Event.ToggleInlineStyle(style)) },
        )
    }
}

@Composable
private fun RowScope.BlockTypeActions(
    onEvent: (Event) -> Unit,
    state: State,
) {
    ToolbarToggle(
        checked = state.activeBlockType is BlockType.Heading,
        imageVector = Icons.Outlined.FormatSize,
        description = R.string.message_composer_editor_heading,
        onClick = { onEvent(Event.ToggleBlockType(BlockType.Heading(BlockType.Heading.MIN_HEADING_LEVEL))) },
    )
    val actions = listOf(
        Triple(
            BlockType.BulletListItem,
            Icons.Outlined.FormatListBulleted,
            R.string.message_composer_editor_bullet_list,
        ),
        Triple(
            BlockType.NumberedListItem,
            Icons.Outlined.FormatListNumbered,
            R.string.message_composer_editor_numbered_list,
        ),
        Triple(BlockType.Blockquote, Icons.Outlined.FormatQuote, R.string.message_composer_editor_quote),
    )
    actions.forEach { (blockType, imageVector, description) ->
        ToolbarToggle(
            checked = state.activeBlockType == blockType,
            imageVector = imageVector,
            description = description,
            onClick = { onEvent(Event.ToggleBlockType(blockType)) },
        )
    }
}

@Composable
private fun RowScope.LinkActions(
    onEvent: (Event) -> Unit,
    state: State,
) {
    val hasLink = state.activeInlineStyles.any { it is InlineStyle.Link }

    ToolbarToggle(
        checked = hasLink,
        imageVector = Icons.Outlined.Link,
        description = R.string.message_composer_editor_add_link,
        onClick = { onEvent(Event.OpenLinkDialog) },
    )
    ToolbarAction(
        imageVector = Icons.Outlined.LinkOff,
        description = R.string.message_composer_editor_remove_link,
        onClick = { onEvent(Event.RemoveLink) },
        enabled = hasLink,
    )
    ToolbarAction(
        imageVector = Icons.Outlined.FormatClear,
        description = R.string.message_composer_editor_clear_formatting,
        onClick = { onEvent(Event.ClearFormatting) },
    )
}

@Composable
private fun ToolbarToggle(
    onClick: () -> Unit,
    checked: Boolean,
    imageVector: ImageVector,
    @StringRes description: Int,
) {
    ButtonIconToggle(
        checked = checked,
        onCheckedChange = { onClick() },
        imageVector = imageVector,
        contentDescription = stringResource(description),
    )
}

@Composable
private fun ToolbarAction(
    onClick: () -> Unit,
    imageVector: ImageVector,
    @StringRes description: Int,
    enabled: Boolean = true,
) {
    ButtonIcon(
        onClick = onClick,
        imageVector = imageVector,
        enabled = enabled,
        contentDescription = stringResource(description),
    )
}
