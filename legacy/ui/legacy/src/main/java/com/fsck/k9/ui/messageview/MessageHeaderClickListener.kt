package com.fsck.k9.ui.messageview

interface MessageHeaderClickListener {
    fun onParticipantsContainerClick()
    fun onMenuItemClick(itemId: Int)

    /**
     * Reply to the sender only, without offering to reply to all recipients first.
     */
    fun onReplyToSenderClick()
    fun onViewAllAttachmentsClick()
}
