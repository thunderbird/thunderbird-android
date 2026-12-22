package net.thunderbird.feature.navigation.drawer.dropdown.ui.account

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLargeAutoResize
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.navigation.drawer.dropdown.R
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.DisplayAccount
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.MailDisplayAccount
import net.thunderbird.feature.navigation.drawer.dropdown.ui.common.AnimatedExpandIcon
import net.thunderbird.feature.navigation.drawer.dropdown.ui.common.getDisplayAccountName

private val ACCOUNT_VIEW_MIN_HEIGHT = 56.dp

@Composable
internal fun AccountView(
    account: DisplayAccount,
    onClick: () -> Unit,
    onAvatarClick: () -> Unit,
    showAccountSelection: Boolean,
    isShowAnimations: Boolean,
    modifier: Modifier = Modifier,
) {
    AccountLayout(
        onClick = onClick,
        modifier = modifier,
    ) {
        if (showAccountSelection) {
            AccountSelectionView()
        } else {
            AccountSelectedView(
                account = account,
                onAvatarClick = onAvatarClick,
                isShowAnimations = isShowAnimations,
            )
        }

        AnimatedExpandIcon(
            isExpanded = showAccountSelection,
            isShowAnimations = isShowAnimations,
            modifier = Modifier.padding(end = BoltTheme.spacings.double),
            tint = BoltTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun RowScope.AccountSelectedView(
    account: DisplayAccount,
    onAvatarClick: () -> Unit,
    isShowAnimations: Boolean,
) {
    AnimatedContent(
        targetState = account,
        transitionSpec = {
            if (isShowAnimations) {
                (slideInHorizontally { it } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it } + fadeOut())
            } else {
                (slideInHorizontally(animationSpec = snap()) { 0 } + fadeIn(animationSpec = snap())) togetherWith
                    (slideOutHorizontally(animationSpec = snap()) { 0 } + fadeOut(animationSpec = snap()))
            }
        },
        label = "AccountSelectedContent",
        contentKey = { it.id },
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    ) { targetAccount ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BoltTheme.spacings.oneHalf),
        ) {
            AccountAvatar(
                account = targetAccount,
                onClick = { onAvatarClick() },
                selected = false,
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.half),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val name = getDisplayAccountName(targetAccount)
                TextBodyLargeAutoResize(
                    text = buildAnnotatedString {
                        withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(name)
                        }
                    },
                    softWrap = true,
                    maxLines = 2,
                )
                if (targetAccount is MailDisplayAccount && targetAccount.name != targetAccount.email) {
                    TextBodyMedium(
                        text = targetAccount.email,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.AccountSelectionView() {
    TextBodyLarge(
        text = buildAnnotatedString {
            withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                append(stringResource(R.string.navigation_drawer_dropdown_avount_view_selection_title))
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    )
}

@Composable
private fun AccountLayout(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(
                top = BoltTheme.spacings.half,
                start = BoltTheme.spacings.double,
                end = BoltTheme.spacings.default,
                bottom = BoltTheme.spacings.half,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ACCOUNT_VIEW_MIN_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BoltTheme.spacings.oneHalf),
        ) {
            content()
        }
    }
}

@Composable
fun getDisplayCutOutHorizontalInsetPadding(): WindowInsets {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return WindowInsets.displayCutout.only(if (isRtl) WindowInsetsSides.Right else WindowInsetsSides.Left)
}
