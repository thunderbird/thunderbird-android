package app.k9mail.legacy.mailstore

import com.fsck.k9.mail.FolderType
import net.thunderbird.feature.mail.folder.FolderId

internal class FakeFolderDetailsAccessor(
    override val id: FolderId,
    override val name: String = "Folder",
    override val serverId: String? = "serverId",
    override val type: FolderType = FolderType.REGULAR,
    override val isLocalOnly: Boolean = false,
    override val isInTopGroup: Boolean = false,
    override val isSyncEnabled: Boolean = true,
    override val isVisible: Boolean = true,
    override val isNotificationsEnabled: Boolean = true,
    override val isPushEnabled: Boolean = false,
    override val visibleLimit: Int = 25,
    override val moreMessages: MoreMessages = MoreMessages.UNKNOWN,
    override val lastChecked: Long? = null,
    override val unreadMessageCount: Int = 0,
    override val starredMessageCount: Int = 0,
) : FolderDetailsAccessor {
    override fun serverIdOrThrow(): String = serverId ?: error("serverId is null")
}
