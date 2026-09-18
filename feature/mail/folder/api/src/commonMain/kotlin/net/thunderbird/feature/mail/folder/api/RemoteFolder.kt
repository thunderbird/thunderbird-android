package net.thunderbird.feature.mail.folder.api

import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.piisafe.annotation.PiiSafe

@PiiSafe.HasPii
public data class RemoteFolder(
    val id: FolderId,
    @get:PiiSafe.Mask
    val serverId: String,
    @get:PiiSafe.Mask
    val name: String,
    val type: FolderType,
)
