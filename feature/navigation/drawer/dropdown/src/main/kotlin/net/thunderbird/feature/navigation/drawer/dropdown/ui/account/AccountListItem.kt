package net.thunderbird.feature.navigation.drawer.dropdown.ui.account

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import net.thunderbird.components.ui.bolt.atom.icon.Icon
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLargeAutoResize
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.organism.drawer.NavigationDrawerItem
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.account.avatar.ui.Avatar
import net.thunderbird.feature.account.avatar.ui.AvatarSize
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.DisplayAccount
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.MailDisplayAccount
import net.thunderbird.feature.navigation.drawer.dropdown.ui.common.getDisplayAccountAvatar
import net.thunderbird.feature.navigation.drawer.dropdown.ui.common.getDisplayAccountColor
import net.thunderbird.feature.navigation.drawer.dropdown.ui.common.getDisplayAccountName

private val ACCOUNT_ITEM_MIN_HEIGHT = 56.dp

@Composable
internal fun AccountListItem(
    account: DisplayAccount,
    onClick: (DisplayAccount) -> Unit,
    selected: Boolean,
    showStarredCount: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = getDisplayAccountColor(account)
    val avatar = getDisplayAccountAvatar(account)

    NavigationDrawerItem(
        label = { AccountLabel(account = account) },
        selected = selected,
        onClick = { onClick(account) },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ACCOUNT_ITEM_MIN_HEIGHT),
        icon = {
            Avatar(
                avatar = avatar,
                color = color,
                size = AvatarSize.MEDIUM,
            )
        },
        badge = {
            Crossfade(account.hasError) { hasError ->
                if (hasError) {
                    Icon(
                        imageVector = Icons.DualTone.Warning,
                        tint = if (selected) {
                            BoltTheme.colors.onSecondaryContainer
                        } else {
                            BoltTheme.colors.error
                        },
                    )
                } else {
                    AccountListItemBadge(
                        unreadCount = account.unreadMessageCount,
                        starredCount = account.starredMessageCount,
                        showStarredCount = showStarredCount,
                    )
                }
            }
        },
    )
}

@Composable
private fun AccountLabel(
    account: DisplayAccount,
    modifier: Modifier = Modifier,
) {
    val name = getDisplayAccountName(account)

    Column(
        verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.half),
        modifier = modifier.fillMaxWidth(),
    ) {
        TextBodyLargeAutoResize(
            text = buildAnnotatedString {
                withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(name)
                }
            },
            softWrap = true,
            maxLines = 2,
        )
        if (account is MailDisplayAccount && account.name != account.email) {
            TextBodyMedium(
                text = account.email,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
    }
}
