package net.thunderbird.feature.navigation.drawer.dropdown.domain.entity

import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.api.FolderPathDelimiter

/**
 * A level in the drawer's folder tree that has no folder of its own, only sub-folders.
 *
 * It stands for the [path] of that level, for example `Projects` when the account has `Projects/Alpha` but no
 * `Projects` folder. It can't be opened; it only groups its children.
 */
internal data class PlaceholderDisplayFolder(
    override val accountId: AccountId,
    val path: String,
    override val pathDelimiter: FolderPathDelimiter,
) : DisplayFolder {
    override val folderId: String = "${accountId}_placeholder_$path"
    override val unreadMessageCount: Int = 0
    override val starredMessageCount: Int = 0
}
