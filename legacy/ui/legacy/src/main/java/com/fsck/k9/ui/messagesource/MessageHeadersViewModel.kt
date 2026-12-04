package com.fsck.k9.ui.messagesource

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.mail.Header
import com.fsck.k9.mailstore.MessageRepository
import com.fsck.k9.ui.base.loader.LoaderState
import com.fsck.k9.ui.base.loader.liveDataLoader
import net.thunderbird.components.core.logging.Logger

private typealias MessageHeaderState = LoaderState<List<Header>>

class MessageHeadersViewModel(
    private val messageRepository: MessageRepository,
    private val logger: Logger,
) : ViewModel() {
    private var messageHeaderLiveData: LiveData<MessageHeaderState>? = null

    fun loadHeaders(messageReference: MessageReference): LiveData<MessageHeaderState> {
        return messageHeaderLiveData ?: loadMessageHeader(messageReference).also { messageHeaderLiveData = it }
    }

    private fun loadMessageHeader(messageReference: MessageReference): LiveData<MessageHeaderState> {
        return liveDataLoader(logger) {
            messageRepository.getHeaders(messageReference)
        }
    }
}
