package app.k9mail.legacy.message.controller

import com.fsck.k9.mail.filter.Base64
import java.util.StringTokenizer
import net.thunderbird.core.architecture.model.LegacyEntityIdFactory
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

data class MessageReference(
    val accountId: AccountId,
    val folderId: FolderId,
    val uid: String,
) {
    /**
     * Returns the text form of this reference.
     *
     * The folder is written as its legacy database ID, so the format stays readable for references that were written
     * before folders had a [FolderId].
     *
     * @throws IllegalArgumentException If [folderId] is not backed by legacy storage of the account with [accountId].
     */
    fun toIdentityString(): String {
        require(LegacyFolderIdFactory.isLegacy(folderId)) { "Folder ID is not backed by legacy storage" }
        require(LegacyFolderIdFactory.belongsToAccount(folderId, accountId.value)) {
            "Folder ID does not belong to this account"
        }
        val legacyFolderId = LegacyFolderIdFactory.toLegacyId(folderId)

        return buildString {
            append(IDENTITY_VERSION_2)
            append(IDENTITY_SEPARATOR)
            append(Base64.encode(accountId.toString()))
            append(IDENTITY_SEPARATOR)
            append(Base64.encode(legacyFolderId.toString()))
            append(IDENTITY_SEPARATOR)
            append(Base64.encode(uid))
        }
    }

    fun equals(accountId: AccountId, folderId: FolderId, uid: String): Boolean {
        return this.accountId == accountId && this.folderId == folderId && this.uid == uid
    }

    fun withModifiedUid(newUid: String): MessageReference {
        return copy(uid = newUid)
    }

    companion object {
        private const val IDENTITY_VERSION_2 = '#'
        private const val IDENTITY_SEPARATOR = ":"

        @Suppress("ReturnCount", "MagicNumber")
        @JvmStatic
        fun parse(identity: String?): MessageReference? {
            if (identity == null || identity.isEmpty() || identity[0] != IDENTITY_VERSION_2) {
                return null
            }

            val tokens = StringTokenizer(identity.substring(2), IDENTITY_SEPARATOR, false)
            if (tokens.countTokens() < 3) {
                return null
            }

            val accountId = runCatching { AccountIdFactory.of(Base64.decode(tokens.nextToken())) }
                .getOrNull() ?: return null
            if (LegacyEntityIdFactory.accountKeyOf(accountId.value) == LegacyEntityIdFactory.NO_ACCOUNT_KEY) {
                return null
            }
            val legacyFolderId = Base64.decode(tokens.nextToken()).toLongOrNull() ?: return null
            if (!LegacyFolderIdFactory.isValidLegacyId(legacyFolderId)) {
                return null
            }
            val uid = Base64.decode(tokens.nextToken())
            return MessageReference(accountId, LegacyFolderIdFactory.of(accountId.value, legacyFolderId), uid)
        }
    }
}
