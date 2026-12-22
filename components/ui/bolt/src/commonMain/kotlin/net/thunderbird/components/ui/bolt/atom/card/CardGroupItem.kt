package net.thunderbird.components.ui.bolt.atom.card

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import net.thunderbird.components.ui.bolt.PreviewWithThemes
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.theme.BoltTheme

private val CARD_GROUP_CORNER_RADIUS = 20.dp
private val CARD_GROUP_INNER_CORNER_RADIUS = 4.dp
private val CARD_GROUP_ITEM_GAP = 2.dp

/**
 * An item of a list that is displayed as one card on top of the page background.
 *
 * Because each item draws its own part of the card, the items can be placed directly in a lazy list.
 *
 * @param isFirst Whether this is the topmost item of the card.
 * @param isLast Whether this is the item at the bottom of the card.
 * @param modifier The modifier to be applied to the item.
 * @param content The content of the item.
 */
@Composable
fun CardGroupItem(
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val topRadius = if (isFirst) CARD_GROUP_CORNER_RADIUS else CARD_GROUP_INNER_CORNER_RADIUS
    val bottomRadius = if (isLast) CARD_GROUP_CORNER_RADIUS else CARD_GROUP_INNER_CORNER_RADIUS

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = if (isLast) 0.dp else CARD_GROUP_ITEM_GAP),
        shape = RoundedCornerShape(
            topStart = topRadius,
            topEnd = topRadius,
            bottomStart = bottomRadius,
            bottomEnd = bottomRadius,
        ),
        color = BoltTheme.colors.card,
        contentColor = BoltTheme.colors.onSurface,
        content = content,
    )
}

@Composable
@Preview(showBackground = true)
internal fun CardGroupItemPreview() {
    PreviewWithThemes {
        Surface(color = BoltTheme.colors.background) {
            Column(modifier = Modifier.padding(BoltTheme.spacings.double)) {
                CardGroupItem(isFirst = true, isLast = false) {
                    TextBodyLarge(text = "First", modifier = Modifier.padding(BoltTheme.spacings.double))
                }
                CardGroupItem(isFirst = false, isLast = true) {
                    TextBodyLarge(text = "Last", modifier = Modifier.padding(BoltTheme.spacings.double))
                }
            }
        }
    }
}
