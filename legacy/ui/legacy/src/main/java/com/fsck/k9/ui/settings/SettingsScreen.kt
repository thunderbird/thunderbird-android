package com.fsck.k9.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.fsck.k9.ui.R
import com.fsck.k9.ui.settings.SettingsContract.AccountItem
import com.fsck.k9.ui.settings.SettingsContract.Event
import com.fsck.k9.ui.settings.SettingsContract.State
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.atom.text.TextTitleMedium
import net.thunderbird.components.ui.bolt.atom.text.TextTitleSmall
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.funding.api.FundingType
import app.k9mail.core.ui.legacy.designsystem.atom.icon.Icons as LegacyIcons
import app.k9mail.feature.settings.importing.R as SettingsImportR

private const val DRAGGED_ROW_SCALE = 1.02f
private val LEADING_ICON_CONTAINER_SIZE = 40.dp
private val DRAG_HANDLE_WIDTH = 56.dp

@Composable
internal fun SettingsScreen(
    state: State,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reorderController = remember(onEvent) {
        SettingsAccountReorderController(
            initialAccounts = state.accounts,
            onAccountMoved = { accountId, newPosition ->
                onEvent(Event.OnAccountMove(accountId, newPosition))
            },
        )
    }

    LaunchedEffect(state.accounts, reorderController.draggedAccountId) {
        reorderController.setAccounts(state.accounts)
    }

    val listState = rememberLazyListState()
    val onDrag: (Float) -> Unit = { deltaY ->
        reorderController.dragBy(
            deltaY = deltaY,
            visibleItems = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                val key = info.key as? String ?: return@mapNotNull null
                AccountReorderVisibleItem(
                    key = key,
                    offset = info.offset,
                    size = info.size,
                )
            },
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
        ) {
            item(key = "general_settings") {
                SettingsActionRow(
                    text = stringResource(R.string.general_settings_title),
                    iconRes = LegacyIcons.Outlined.Settings,
                    onClick = { onEvent(Event.OnGeneralSettingsClick) },
                )
            }

            accountsSection(
                reorderController = reorderController,
                onDrag = onDrag,
                onEvent = onEvent,
            )

            backupSection(onEvent = onEvent)

            miscellaneousSection(
                fundingType = state.fundingType,
                brandName = state.brandName,
                onEvent = onEvent,
            )
        }
    }
}

private fun LazyListScope.accountsSection(
    reorderController: SettingsAccountReorderController,
    onDrag: (Float) -> Unit,
    onEvent: (Event) -> Unit,
) {
    item(key = "section_accounts") {
        SettingsSectionHeader(
            title = stringResource(R.string.accounts_title),
        )
    }

    val isDraggable = reorderController.items.size > 1
    itemsIndexed(
        items = reorderController.items,
        key = { _, account -> SettingsAccountReorderController.accountItemKey(account.id) },
    ) { _, account ->
        val isDragged = reorderController.draggedAccountId == account.id
        val rowModifier = if (isDragged) Modifier else Modifier.animateItem()
        SettingsAccountRow(
            account = account,
            dragState = AccountRowDragState(
                isDraggable = isDraggable,
                isDragged = isDragged,
                draggedOffsetY = reorderController.draggedOffsetY,
                canMoveUp = isDraggable && reorderController.canMove(account.id, -1),
                canMoveDown = isDraggable && reorderController.canMove(account.id, 1),
            ),
            callbacks = AccountRowCallbacks(
                onClick = { onEvent(Event.OnAccountClick(account.id)) },
                onMoveUp = { reorderController.moveByStep(account.id, -1) },
                onMoveDown = { reorderController.moveByStep(account.id, 1) },
                onDragStart = { reorderController.startDrag(account.id) },
                onDrag = onDrag,
                onDragEnd = reorderController::endDrag,
            ),
            modifier = rowModifier,
        )
    }

    item(key = "add_account") {
        SettingsActionRow(
            text = stringResource(R.string.add_account_action),
            iconRes = LegacyIcons.Outlined.Add,
            onClick = { onEvent(Event.OnAddAccountClick) },
        )
    }
}

private fun LazyListScope.backupSection(
    onEvent: (Event) -> Unit,
) {
    item(key = "section_backup") {
        SettingsSectionHeader(
            title = stringResource(R.string.settings_list_backup_category),
        )
    }

    item(key = "export_settings") {
        SettingsActionRow(
            text = stringResource(R.string.settings_export_title),
            iconRes = LegacyIcons.Outlined.Upload,
            onClick = { onEvent(Event.OnExportSettingsClick) },
        )
    }

    item(key = "import_settings") {
        SettingsActionRow(
            text = stringResource(SettingsImportR.string.settings_import_title),
            iconRes = LegacyIcons.Outlined.Download,
            onClick = { onEvent(Event.OnImportSettingsClick) },
        )
    }
}

private fun LazyListScope.miscellaneousSection(
    fundingType: FundingType,
    brandName: String,
    onEvent: (Event) -> Unit,
) {
    item(key = "section_miscellaneous") {
        SettingsSectionHeader(
            title = stringResource(R.string.settings_list_miscellaneous_category),
        )
    }

    item(key = "about") {
        SettingsActionRow(
            text = stringResource(R.string.about_action),
            iconRes = LegacyIcons.Outlined.Info,
            onClick = { onEvent(Event.OnAboutClick) },
        )
    }

    item(key = "get_help") {
        SettingsActionRow(
            text = stringResource(R.string.get_help_title),
            iconRes = LegacyIcons.Outlined.Help,
            onClick = { onEvent(Event.OnGetHelpClick) },
        )
    }

    if (fundingType != FundingType.NO_FUNDING) {
        item(key = "support") {
            SettingsActionRow(
                text = stringResource(R.string.settings_list_action_support, brandName),
                iconRes = LegacyIcons.Outlined.Favorite,
                onClick = { onEvent(Event.OnSupportClick) },
            )
        }
    }
}

private data class AccountRowDragState(
    val isDraggable: Boolean,
    val isDragged: Boolean,
    val draggedOffsetY: Float,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
)

private data class AccountRowCallbacks(
    val onClick: () -> Unit,
    val onMoveUp: () -> Boolean,
    val onMoveDown: () -> Boolean,
    val onDragStart: () -> Unit,
    val onDrag: (Float) -> Unit,
    val onDragEnd: () -> Unit,
)

@Composable
private fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    TextTitleSmall(
        text = title,
        color = BoltTheme.colors.secondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = BoltTheme.spacings.double,
                vertical = BoltTheme.spacings.half,
            ),
    )
}

@Composable
private fun SettingsActionRow(
    text: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = BoltTheme.sizes.minTouchTarget)
            .padding(start = BoltTheme.spacings.default, end = BoltTheme.spacings.zero),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsLeadingIcon(iconRes = iconRes)

        TextTitleMedium(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = BoltTheme.spacings.triple,
                    top = BoltTheme.spacings.default,
                    end = BoltTheme.spacings.double,
                    bottom = BoltTheme.spacings.default,
                ),
        )
    }
}

@Composable
private fun SettingsLeadingIcon(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(LEADING_ICON_CONTAINER_SIZE),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(BoltTheme.colors.onSurfaceVariant),
            modifier = Modifier.size(BoltTheme.sizes.icon),
        )
    }
}

@Composable
private fun SettingsAccountRow(
    account: AccountItem,
    dragState: AccountRowDragState,
    callbacks: AccountRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val dragScale by animateFloatAsState(
        targetValue = if (dragState.isDragged) DRAGGED_ROW_SCALE else 1.0f,
        label = "accountRowDragScale",
    )
    val density = LocalDensity.current
    val draggedElevation = BoltTheme.elevations.level5
    val dragElevationPx = with(density) {
        if (dragState.isDragged) draggedElevation.toPx() else 0f
    }

    val accountLabel = account.name ?: account.email
    val moveUpLabel = stringResource(R.string.accessibility_move_item_up, accountLabel)
    val moveDownLabel = stringResource(R.string.accessibility_move_item_down, accountLabel)
    val accessibilityActions = buildList {
        if (dragState.canMoveUp) {
            add(CustomAccessibilityAction(label = moveUpLabel, action = callbacks.onMoveUp))
        }
        if (dragState.canMoveDown) {
            add(CustomAccessibilityAction(label = moveDownLabel, action = callbacks.onMoveDown))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = if (dragState.isDragged) dragState.draggedOffsetY else 0f
                scaleX = dragScale
                scaleY = dragScale
                shadowElevation = dragElevationPx
            }
            .zIndex(if (dragState.isDragged) 1f else 0f)
            .background(BoltTheme.colors.surface)
            .semantics {
                if (accessibilityActions.isNotEmpty()) {
                    customActions = accessibilityActions
                }
            }
            .clickable(onClick = callbacks.onClick)
            .padding(start = BoltTheme.spacings.default, end = BoltTheme.spacings.zero),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsLeadingIcon(iconRes = LegacyIcons.Outlined.Mail)

        SettingsAccountDetails(
            account = account,
            modifier = Modifier.weight(1f),
        )

        if (dragState.isDraggable) {
            SettingsAccountDragHandle(
                accountId = account.id,
                onDragStart = callbacks.onDragStart,
                onDrag = callbacks.onDrag,
                onDragEnd = callbacks.onDragEnd,
            )
        }
    }
}

@Composable
private fun SettingsAccountDetails(
    account: AccountItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = BoltTheme.sizes.minTouchTarget)
            .padding(
                start = BoltTheme.spacings.triple,
                end = BoltTheme.spacings.double,
                bottom = BoltTheme.spacings.half,
            ),
        verticalArrangement = Arrangement.Center,
    ) {
        if (account.name != null) {
            TextTitleMedium(
                text = account.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    top = BoltTheme.spacings.default,
                    bottom = BoltTheme.spacings.half,
                ),
            )
            TextBodyMedium(
                text = account.email,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = BoltTheme.spacings.half),
            )
        } else {
            TextTitleMedium(
                text = account.email,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    top = BoltTheme.spacings.default,
                    bottom = BoltTheme.spacings.half,
                ),
            )
        }
    }
}

@Composable
private fun SettingsAccountDragHandle(
    accountId: AccountId,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Box(
        modifier = modifier
            .width(DRAG_HANDLE_WIDTH)
            .heightIn(min = BoltTheme.sizes.minTouchTarget)
            .pointerInput(accountId) {
                detectDragGestures(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                    onDrag = { _, dragAmount ->
                        if (dragAmount.y != 0f) {
                            currentOnDrag(dragAmount.y)
                        }
                    },
                )
            }
            .padding(BoltTheme.spacings.double),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = LegacyIcons.Outlined.DragHandle),
            contentDescription = null,
            colorFilter = ColorFilter.tint(BoltTheme.colors.onSurfaceVariant),
            modifier = Modifier.size(BoltTheme.sizes.icon),
        )
    }
}
