package com.fsck.k9.controller

import app.k9mail.legacy.message.controller.MessagingListener
import app.k9mail.legacy.message.controller.SimpleMessagingListener
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

private const val INITIAL_MEMORY_CAPACITY = 31

/**
 * TODO: Move this sync-state tracking into the sync feature and remove this legacy listener.
 */
internal class MemorizingMessagingListener : SimpleMessagingListener() {
    private val memories: MutableMap<String, Memory> = HashMap(INITIAL_MEMORY_CAPACITY)

    @Synchronized
    fun removeAccount(accountId: AccountId) {
        val memIt = memories.entries.iterator()

        while (memIt.hasNext()) {
            val memoryEntry = memIt.next()

            val uuidForMemory = memoryEntry.value.accountId.toString()

            if (uuidForMemory == accountId.toString()) {
                memIt.remove()
            }
        }
    }

    @Synchronized
    fun refreshOther(other: MessagingListener?) {
        if (other != null) {
            var syncStarted: Memory? = null

            for (memory in memories.values) {
                when (memory.syncingState) {
                    MemorizingState.STARTED -> syncStarted = memory
                    MemorizingState.FINISHED -> other.synchronizeMailboxFinished(memory.accountId, memory.folderId)
                    MemorizingState.FAILED -> other.synchronizeMailboxFailed(
                        memory.accountId,
                        memory.folderId,
                        memory.failureMessage,
                    )

                    null -> Unit
                }
            }
            var somethingStarted: Memory? = null
            if (syncStarted != null) {
                other.synchronizeMailboxStarted(syncStarted.accountId, syncStarted.folderId)
                somethingStarted = syncStarted
            }
            if (somethingStarted != null && somethingStarted.folderTotal > 0) {
                other.synchronizeMailboxProgress(
                    somethingStarted.accountId,
                    somethingStarted.folderId,
                    somethingStarted.folderCompleted,
                    somethingStarted.folderTotal,
                )
            }
        }
    }

    @Synchronized
    override fun synchronizeMailboxStarted(accountId: AccountId, folderId: FolderId) {
        val memory = getMemory(accountId, folderId)
        memory.syncingState = MemorizingState.STARTED
        memory.folderCompleted = 0
        memory.folderTotal = 0
    }

    @Synchronized
    override fun synchronizeMailboxFinished(accountId: AccountId, folderId: FolderId) {
        val memory = getMemory(accountId, folderId)
        memory.syncingState = MemorizingState.FINISHED
    }

    @Synchronized
    override fun synchronizeMailboxFailed(accountId: AccountId, folderId: FolderId, message: String?) {
        val memory = getMemory(accountId, folderId)
        memory.syncingState = MemorizingState.FAILED
        memory.failureMessage = message
    }

    @Synchronized
    override fun synchronizeMailboxProgress(accountId: AccountId, folderId: FolderId, completed: Int, total: Int) {
        val memory = getMemory(accountId, folderId)
        memory.folderCompleted = completed
        memory.folderTotal = total
    }

    private fun getMemory(accountId: AccountId, folderId: FolderId): Memory {
        var memory = memories[getMemoryKey(accountId, folderId)]
        if (memory == null) {
            memory = Memory(accountId, folderId)
            memories[getMemoryKey(memory.accountId, memory.folderId)] = memory
        }
        return memory
    }

    private fun getMemoryKey(accountId: AccountId, folderId: FolderId): String {
        return "$accountId:$folderId"
    }

    private enum class MemorizingState {
        STARTED,
        FINISHED,
        FAILED,
    }

    private class Memory(val accountId: AccountId, val folderId: FolderId) {
        var syncingState: MemorizingState? = null
        var failureMessage: String? = null

        var folderCompleted: Int = 0
        var folderTotal: Int = 0
    }
}
