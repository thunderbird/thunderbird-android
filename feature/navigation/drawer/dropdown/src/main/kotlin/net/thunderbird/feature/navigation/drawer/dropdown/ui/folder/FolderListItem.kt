package net.thunderbird.feature.navigation.drawer.dropdown.ui.folder

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.k9mail.legacy.ui.folder.FolderNameFormatter
import net.thunderbird.components.ui.bolt.atom.icon.Icon
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextLabelLarge
import net.thunderbird.components.ui.bolt.organism.drawer.NavigationDrawerItem
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.navigation.drawer.dropdown.R
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.DisplayFolder
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.DisplayTreeFolder
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.MailDisplayFolder
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.PlaceholderDisplayFolder
import net.thunderbird.feature.navigation.drawer.dropdown.domain.entity.UnifiedDisplayFolder
import net.thunderbird.feature.navigation.drawer.dropdown.ui.common.AnimatedExpandIcon

@Suppress("LongMethod")
@Composable
internal fun FolderListItem(
    displayFolder: DisplayFolder,
    onClick: (DisplayFolder) -> Unit,
    showStarredCount: Boolean,
    folderNameFormatter: FolderNameFormatter,
    selectedFolderId: String?,
    modifier: Modifier = Modifier,
    isExpandInitial: Boolean = false,
    treeFolder: DisplayTreeFolder? = null,
    parentPrefix: String? = "",
    indentationLevel: Int = 1,
) {
    val isExpanded = rememberSaveable(isExpandInitial) { mutableStateOf(isExpandInitial) }

    var unreadCount = displayFolder.unreadMessageCount
    var starredCount = displayFolder.starredMessageCount

    if (treeFolder !== null && !isExpanded.value) {
        unreadCount = treeFolder.totalUnreadCount
        starredCount = treeFolder.totalStarredCount
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        NavigationDrawerItem(
            label = {
                NavigationDrawerLabel(
                    label = mapFolderName(displayFolder, folderNameFormatter, parentPrefix),
                    expandableState = if (treeFolder !== null && treeFolder.children.isNotEmpty()) {
                        isExpanded
                    } else {
                        null
                    },
                    badge = {
                        FolderListItemBadge(
                            unreadCount = unreadCount,
                            starredCount = starredCount,
                            showStarredCount = showStarredCount,
                        )
                    },
                )
            },
            selected = selectedFolderId == displayFolder.folderId,
            onClick = {
                when (displayFolder) {
                    is PlaceholderDisplayFolder -> isExpanded.value = !isExpanded.value
                    else -> onClick(displayFolder)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            icon = { Icon(imageVector = mapFolderIcon(displayFolder)) },
        )

        // Managing children
        if (!isExpanded.value) return
        if (treeFolder === null) return
        for (child in treeFolder.children) {
            val displayParent = treeFolder.displayFolder
            val displayChild = child.displayFolder
            if (displayChild == null) continue
            FolderListItem(
                displayFolder = displayChild,
                selectedFolderId = selectedFolderId,
                showStarredCount = showStarredCount,
                onClick = onClick,
                folderNameFormatter = folderNameFormatter,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = BoltTheme.spacings.double * indentationLevel),
                treeFolder = child,
                parentPrefix = when (displayParent) {
                    is MailDisplayFolder -> displayParent.folder.name
                    is PlaceholderDisplayFolder -> displayParent.path
                    else -> null
                },
                indentationLevel = indentationLevel + 1,
            )
        }
    }
}

@Composable
private fun NavigationDrawerLabel(
    label: String,
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    expandableState: MutableState<Boolean>? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextLabelLarge(
            text = label,
            overflow = TextOverflow.Ellipsis,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (expandableState?.value != null) {
            Box(
                modifier = Modifier
                    .size(BoltTheme.sizes.iconAvatar)
                    .padding(
                        start = BoltTheme.spacings.quarter,
                        end = BoltTheme.spacings.quarter,
                    )
                    .clip(CircleShape)
                    .clickable(onClick = { expandableState.value = !expandableState.value }),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedExpandIcon(
                    isExpanded = expandableState.value,
                )
            }
        }
        badge()
    }
}

@Composable
private fun mapFolderName(
    displayFolder: DisplayFolder,
    folderNameFormatter: FolderNameFormatter,
    parentPrefix: String? = "",
): String {
    return when (displayFolder) {
        is MailDisplayFolder ->
            folderNameFormatter
                .displayName(displayFolder.folder)
                .removePrefix("$parentPrefix${displayFolder.pathDelimiter}")

        is PlaceholderDisplayFolder ->
            displayFolder.path.removePrefix("$parentPrefix${displayFolder.pathDelimiter}")

        is UnifiedDisplayFolder -> mapUnifiedFolderName(displayFolder)

        else -> throw IllegalArgumentException("Unknown display folder: $displayFolder")
    }
}

@Composable
private fun mapUnifiedFolderName(folder: UnifiedDisplayFolder): String {
    return when (folder.role) {
        FolderRole.INBOX -> stringResource(R.string.navigation_drawer_dropdown_unified_inbox_title)
        FolderRole.OUTBOX -> stringResource(R.string.navigation_drawer_dropdown_unified_outbox_title)
        FolderRole.DRAFTS -> stringResource(R.string.navigation_drawer_dropdown_unified_drafts_title)
        FolderRole.SENT -> stringResource(R.string.navigation_drawer_dropdown_unified_sent_title)
        FolderRole.ARCHIVE -> stringResource(R.string.navigation_drawer_dropdown_unified_archive_title)
        FolderRole.SPAM -> stringResource(R.string.navigation_drawer_dropdown_unified_spam_title)
        FolderRole.TRASH -> stringResource(R.string.navigation_drawer_dropdown_unified_trash_title)
    }
}

private fun mapFolderIcon(folder: DisplayFolder): ImageVector {
    return when (folder) {
        is MailDisplayFolder -> mapDisplayAccountFolderIcon(folder)
        is PlaceholderDisplayFolder -> Icons.Outlined.Folder
        is UnifiedDisplayFolder -> mapDisplayUnifiedFolderIcon(folder)
        else -> throw IllegalArgumentException("Unknown display folder type: $folder")
    }
}

private fun mapDisplayAccountFolderIcon(folder: MailDisplayFolder): ImageVector {
    if (folder.folder.type == FolderType.REGULAR && folder.isInTopGroup) {
        return Icons.Outlined.FavoriteFolder
    }

    return when (folder.folder.type) {
        FolderType.INBOX -> Icons.Outlined.Inbox
        FolderType.OUTBOX -> Icons.Outlined.Outbox
        FolderType.SENT -> Icons.Outlined.Send
        FolderType.TRASH -> Icons.Outlined.Delete
        FolderType.DRAFTS -> Icons.Outlined.Drafts
        FolderType.ARCHIVE -> Icons.Outlined.Archive
        FolderType.SPAM -> Icons.Outlined.Report
        FolderType.REGULAR -> Icons.Outlined.Folder
    }
}

private fun mapDisplayUnifiedFolderIcon(folder: UnifiedDisplayFolder): ImageVector {
    return when (folder.role) {
        FolderRole.INBOX -> Icons.Outlined.AllInbox
        FolderRole.OUTBOX -> Icons.Outlined.Outbox
        FolderRole.DRAFTS -> Icons.Outlined.Drafts
        FolderRole.SENT -> Icons.Outlined.Send
        FolderRole.ARCHIVE -> Icons.Outlined.Archive
        FolderRole.SPAM -> Icons.Outlined.Report
        FolderRole.TRASH -> Icons.Outlined.Delete
    }
}
