package com.fsck.k9.controller

import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

/**
 * Returns the legacy database ID of this folder, for calls into the legacy store.
 *
 * @throws IllegalArgumentException If this folder ID is not backed by legacy storage.
 */
internal fun FolderId.toLegacyId(): Long {
    require(LegacyFolderIdFactory.isLegacy(this)) { "Folder ID is not backed by legacy storage" }
    return LegacyFolderIdFactory.toLegacyId(this)
}
