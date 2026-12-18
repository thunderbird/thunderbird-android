package net.thunderbird.feature.search.legacy

import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

/**
 * Reads the value of a [net.thunderbird.feature.search.legacy.api.MessageSearchField.FOLDER] condition.
 *
 * A condition names its folder by the text form of its [FolderId]. Searches saved by older versions name it by its
 * legacy number instead. A legacy number is only unique within one account, so a number is read as a folder of the
 * account with the given [accountId]. It names no folder without it, or if it is no legacy ID, such as a negative
 * number.
 *
 * @param accountId The ID of the account the search covers, or `null` if it covers none or several.
 * @return the folder, or `null` if the value names no folder.
 */
internal fun parseFolderConditionValue(value: String, accountId: AccountId?): FolderId? {
    val legacyFolderId = value.toLongOrNull()
    if (legacyFolderId != null) {
        return if (accountId != null && LegacyFolderIdFactory.isValidLegacyId(legacyFolderId)) {
            LegacyFolderIdFactory.of(accountId.value, legacyFolderId)
        } else {
            null
        }
    }

    return runCatching { FolderIdFactory.of(value) }.getOrNull()
}
