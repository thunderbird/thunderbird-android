package net.thunderbird.components.ui.bolt.organism.drawer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material3.Surface as Material3Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import net.thunderbird.components.ui.bolt.PreviewWithThemes
import net.thunderbird.components.ui.bolt.atom.icon.Icon
import net.thunderbird.components.ui.bolt.atom.text.TextLabelLarge
import net.thunderbird.components.ui.bolt.atom.text.TextLabelMedium
import net.thunderbird.components.ui.bolt.atom.text.TextLabelSmall
import net.thunderbird.components.ui.bolt.theme.BoltTheme

/**
 * A navigation drawer item that can be used in a navigation drawer.
 *
 * @param label The content of the label to be displayed in the item as a String.
 * @param selected Whether this item is selected.
 * @param onClick The callback to be invoked when this item is clicked.
 * @param modifier The [Modifier] to be applied to this item.
 * @param icon An optional composable that represents an icon for this item.
 * @param badge An optional composable that represents a badge for this item.
 */
@Composable
fun NavigationDrawerItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    reduceTextSize: Boolean = false,
) {
    NavigationDrawerItem(
        label = {
            if (reduceTextSize) {
                TextLabelLarge(
                    text = label,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                )
            } else {
                TextLabelLarge(
                    text = label,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                )
            }
        },
        selected = selected,
        onClick = onClick,
        modifier = if (reduceTextSize) {
            modifier
                .height((BoltTheme.typography.labelLarge.lineHeight.value + BoltTheme.spacings.double.value).dp)
        } else {
            modifier
        },
        icon = icon,
        badge = badge,
    )
}

/**
 * A navigation drawer item that can be used in a navigation drawer.
 *
 * @param label The content of the label to be displayed in the item as AnnotatedString.
 * @param selected Whether this item is selected.
 * @param onClick The callback to be invoked when this item is clicked.
 * @param modifier The [Modifier] to be applied to this item.
 * @param icon An optional composable that represents an icon for this item.
 * @param badge An optional composable that represents a badge for this item.
 */
@Composable
fun NavigationDrawerItem(
    label: AnnotatedString,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    NavigationDrawerItem(
        label = {
            TextLabelLarge(
                text = label,
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
            )
        },
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        badge = badge,
    )
}

/**
 * A navigation drawer item that can be used in a navigation drawer.
 *
 * @param label The content of the label to be displayed in the item.
 * @param selected Whether this item is selected.
 * @param onClick The callback to be invoked when this item is clicked.
 * @param modifier The [Modifier] to be applied to this item.
 * @param icon An optional composable that represents an icon for this item.
 * @param badge An optional composable that represents a badge for this item.
 */
@Composable
fun NavigationDrawerItem(
    label: @Composable () -> Unit,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    // Material's NavigationDrawerItem has a fixed minimum height of 56dp and wide insets
    Material3Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = BoltTheme.spacings.default)
            .then(modifier)
            .semantics { role = Role.Tab }
            .heightIn(min = BoltTheme.sizes.minTouchTarget)
            .fillMaxWidth(),
        shape = CircleShape,
        color = if (selected) BoltTheme.colors.secondaryContainer else Color.Transparent,
        contentColor = if (selected) BoltTheme.colors.onSecondaryContainer else BoltTheme.colors.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(start = BoltTheme.spacings.oneHalf, end = BoltTheme.spacings.double),
            horizontalArrangement = Arrangement.spacedBy(BoltTheme.spacings.oneHalf),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.invoke()
            Box(modifier = Modifier.weight(1f)) {
                label()
            }
            badge?.invoke()
        }
    }
}

@Composable
@Preview(showBackground = true)
internal fun NavigationDrawerItemSelectedPreview() {
    PreviewWithThemes {
        NavigationDrawerItem(
            label = "DrawerItem",
            selected = true,
            onClick = {},
        )
    }
}

@Composable
@Preview(showBackground = true)
internal fun NavigationDrawerItemUnselectedPreview() {
    PreviewWithThemes {
        NavigationDrawerItem(
            label = "DrawerItem",
            selected = false,
            onClick = {},
        )
    }
}

@Composable
@Preview(showBackground = true)
internal fun NavigationDrawerItemWithIconPreview() {
    PreviewWithThemes {
        NavigationDrawerItem(
            label = "DrawerItem",
            selected = false,
            onClick = {},
            icon = {
                Icon(
                    imageVector = Icons.Outlined.AccountBox,
                )
            },
        )
    }
}

@Composable
@Preview(showBackground = true)
internal fun NavigationDrawerItemWithLabelBadgePreview() {
    PreviewWithThemes {
        NavigationDrawerItem(
            label = "DrawerItem",
            selected = false,
            onClick = {},
            badge = {
                TextLabelLarge(
                    text = "100+",
                )
            },
        )
    }
}
