package com.fsck.k9.ui.messagelist

import androidx.annotation.ColorInt
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.mail.Address
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.ThreadId

data class MessageListItem(
    val account: LegacyAccount,
    val subject: String?,
    val threadCount: Int,
    val messageDate: Long,
    val internalDate: Long,
    val displayName: CharSequence,
    val displayAddress: Address?,
    val displayMessageDateTime: String,
    val previewText: String,
    val isMessageEncrypted: Boolean,
    val isRead: Boolean,
    val isStarred: Boolean,
    val isAnswered: Boolean,
    val isForwarded: Boolean,
    val hasAttachments: Boolean,
    val uniqueId: Long,
    val folderId: FolderId,
    val messageUid: String,
    val messageId: MessageId,
    val threadRoot: ThreadId,
    @get:ColorInt
    val contactColor: Int,
) {
    val messageReference: MessageReference
        get() = MessageReference(account.id, folderId, messageUid)

    val key: MessageListItemKey
        get() = MessageListItemKey(account.id, messageId)
}

/**
 * Identifies a message in a list that can show messages of several accounts.
 *
 * A [MessageId] alone is not enough: accounts that existed before message IDs carried an account key can share that
 * key, and then their messages with the same legacy database ID have equal message IDs.
 */
data class MessageListItemKey(val accountId: AccountId, val messageId: MessageId)
