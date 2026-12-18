package com.fsck.k9.controller

import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

/**
 * Stores the folder of a pending command by its legacy database ID, the format pending commands have always been
 * stored in.
 *
 * Pending commands belong to one account, so the ID of that account turns a stored legacy database ID back into a
 * [FolderId]. Folders of another account are rejected.
 */
internal class LegacyFolderIdJsonAdapter(private val accountId: AccountId) {
    @ToJson
    fun toJson(folderId: FolderId): Long {
        require(LegacyFolderIdFactory.isLegacy(folderId)) { "Folder ID is not backed by legacy storage" }
        require(LegacyFolderIdFactory.belongsToAccount(folderId, accountId.value)) {
            "Folder ID does not belong to this account"
        }
        return LegacyFolderIdFactory.toLegacyId(folderId)
    }

    @FromJson
    fun fromJson(legacyFolderId: Long): FolderId {
        return LegacyFolderIdFactory.of(accountId.value, legacyFolderId)
    }
}
