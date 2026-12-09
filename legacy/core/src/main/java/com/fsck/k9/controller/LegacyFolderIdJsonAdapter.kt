package com.fsck.k9.controller

import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

/**
 * Stores the folder of a pending command by its legacy database ID, the format pending commands have always been
 * stored in.
 */
internal class LegacyFolderIdJsonAdapter {
    @ToJson
    fun toJson(folderId: FolderId): Long {
        require(LegacyFolderIdFactory.isLegacy(folderId)) { "Folder ID is not backed by legacy storage" }
        return LegacyFolderIdFactory.toLegacyId(folderId)
    }

    @FromJson
    fun fromJson(legacyFolderId: Long): FolderId {
        return LegacyFolderIdFactory.of(legacyFolderId)
    }
}
