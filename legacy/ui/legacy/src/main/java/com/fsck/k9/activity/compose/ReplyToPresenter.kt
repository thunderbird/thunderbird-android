package com.fsck.k9.activity.compose

import android.os.Bundle
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.Message
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.outcome.fold
import net.thunderbird.core.android.account.Identity

private const val TAG = "ReplyToPresenter"
private const val STATE_KEY_REPLY_TO_SHOWN = "com.fsck.k9.activity.compose.ReplyToPresenter.replyToShown"

class ReplyToPresenter(
    private val view: ReplyToView,
    private val logger: Logger,
) {
    private lateinit var identity: Identity
    private var identityReplyTo: Array<Address>? = null

    fun initFromDraftMessage(message: Message) {
        message.replyTo.takeIf { it.isNotEmpty() }?.let { addresses ->
            view.silentlyAddAddresses(addresses)
            view.isVisible = true
        }
    }

    fun getAddresses(): Array<Address> {
        return view.getAddresses()
    }

    fun isNotReadyForSending(): Boolean {
        return if (view.hasUncompletedText()) {
            view.showError()
            view.isVisible = true
            true
        } else {
            false
        }
    }

    fun setIdentity(identity: Identity) {
        this.identity = identity

        removeIdentityReplyTo()
        addIdentityReplyTo()
    }

    private fun addIdentityReplyTo() {
        identityReplyTo = Address.tryParse(identity.replyTo).fold(
            onSuccess = { it },
            onFailure = { error ->
                logger.error(tag = TAG, throwable = error) { "Failed to parse address list" }
                emptyArray()
            },
        ).takeIf { it.isNotEmpty() }
        identityReplyTo?.let { addresses ->
            view.silentlyAddAddresses(addresses)
        }
    }

    private fun removeIdentityReplyTo() {
        identityReplyTo?.let { addresses ->
            view.silentlyRemoveAddresses(addresses)
        }
    }

    fun onNonRecipientFieldFocused() {
        view.hideIfBlank()
    }

    fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_KEY_REPLY_TO_SHOWN, view.isVisible)
    }

    fun onRestoreInstanceState(savedInstanceState: Bundle) {
        view.isVisible = savedInstanceState.getBoolean(STATE_KEY_REPLY_TO_SHOWN)
    }
}
