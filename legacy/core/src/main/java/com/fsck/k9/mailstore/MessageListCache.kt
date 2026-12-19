package com.fsck.k9.mailstore

import app.k9mail.legacy.di.DI
import app.k9mail.legacy.mailstore.MessageListRepository
import kotlin.collections.set
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.ThreadId

/**
 * Cache to bridge the time needed to write (user-initiated) changes to the database.
 */
class MessageListCache private constructor(private val accountId: AccountId) {
    private val messageCache = mutableMapOf<MessageId, MutableMap<Flag, Boolean>>()
    private val threadCache = mutableMapOf<ThreadId, MutableMap<Flag, Boolean>>()
    private val hiddenMessageCache = mutableMapOf<MessageId, FolderId>()

    fun getFlagForMessage(messageId: MessageId, flag: Flag): Boolean? {
        synchronized(messageCache) {
            val columnMap = messageCache[messageId]
            return columnMap?.get(flag)
        }
    }

    fun getFlagForThread(threadId: ThreadId, flag: Flag): Boolean? {
        synchronized(threadCache) {
            val columnMap = threadCache[threadId]
            return columnMap?.get(flag)
        }
    }

    fun setFlagForMessages(messageIds: List<MessageId>, flag: Flag, value: Boolean) {
        synchronized(messageCache) {
            for (messageId in messageIds) {
                val columnMap = messageCache.getOrPut(messageId) { mutableMapOf() }
                columnMap[flag] = value
            }
        }

        notifyChange()
    }

    fun setValueForThreads(threadIds: List<ThreadId>, flag: Flag, value: Boolean) {
        synchronized(threadCache) {
            for (threadId in threadIds) {
                val columnMap = threadCache.getOrPut(threadId) { mutableMapOf() }
                columnMap[flag] = value
            }
        }

        notifyChange()
    }

    fun removeFlagForMessages(messageIds: List<MessageId>, flag: Flag) {
        synchronized(messageCache) {
            for (messageId in messageIds) {
                val columnMap = messageCache[messageId]
                if (columnMap != null) {
                    columnMap.remove(flag)
                    if (columnMap.isEmpty()) {
                        messageCache.remove(messageId)
                    }
                }
            }
        }
    }

    fun removeFlagForThreads(threadIds: List<ThreadId>, flag: Flag) {
        synchronized(threadCache) {
            for (threadId in threadIds) {
                val columnMap = threadCache[threadId]
                if (columnMap != null) {
                    columnMap.remove(flag)
                    if (columnMap.isEmpty()) {
                        threadCache.remove(threadId)
                    }
                }
            }
        }
    }

    fun hideMessages(messages: List<LocalMessage>) {
        synchronized(hiddenMessageCache) {
            for (message in messages) {
                val messageId = message.id
                val folderId = message.folder.folderId
                hiddenMessageCache[messageId] = folderId
            }
        }

        notifyChange()
    }

    fun isMessageHidden(messageId: MessageId, folderId: FolderId): Boolean {
        synchronized(hiddenMessageCache) {
            val hiddenInFolder = hiddenMessageCache[messageId]
            return hiddenInFolder == folderId
        }
    }

    fun unhideMessages(messages: List<LocalMessage>) {
        synchronized(hiddenMessageCache) {
            for (message in messages) {
                val messageId = message.id
                val folderId = message.folder.folderId
                val hiddenInFolder = hiddenMessageCache[messageId]
                if (hiddenInFolder == folderId) {
                    hiddenMessageCache.remove(messageId)
                }
            }
        }
    }

    fun isEmpty(): Boolean {
        return isMessageCacheEmpty() && isThreadCacheEmpty() && isHiddenMessageCacheEmpty()
    }

    private fun isMessageCacheEmpty(): Boolean {
        return synchronized(messageCache) { messageCache.isEmpty() }
    }

    private fun isThreadCacheEmpty(): Boolean {
        return synchronized(threadCache) { threadCache.isEmpty() }
    }

    private fun isHiddenMessageCacheEmpty(): Boolean {
        return synchronized(hiddenMessageCache) { hiddenMessageCache.isEmpty() }
    }

    private fun notifyChange() {
        val messageListRepository = DI.get<MessageListRepository>()
        messageListRepository.notifyMessageListChanged(accountId)
    }

    companion object {
        private val instances = mutableMapOf<AccountId, MessageListCache>()

        @JvmStatic
        @Synchronized
        fun getCache(accountId: AccountId): MessageListCache {
            return instances.getOrPut(accountId) { MessageListCache(accountId) }
        }
    }
}
