package net.thunderbird.feature.search.legacy

import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

/**
 * Reads the value of a [net.thunderbird.feature.search.legacy.api.MessageSearchField.FOLDER] condition.
 *
 * A condition names its folder by the text form of its [FolderId]. Searches saved by older versions name it by its
 * legacy number instead, so a non-negative number is read as a folder backed by legacy storage.
 *
 * @return the folder, or `null` if the value names no folder.
 */
internal fun parseFolderConditionValue(value: String): FolderId? {
    val legacyFolderId = value.toLongOrNull()
    if (legacyFolderId != null) {
        return legacyFolderId.takeIf { it >= 0 }?.let(LegacyFolderIdFactory::of)
    }

    return runCatching { FolderIdFactory.of(value) }.getOrNull()
}
