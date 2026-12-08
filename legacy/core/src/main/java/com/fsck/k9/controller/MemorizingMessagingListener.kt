package com.fsck.k9.controller

import app.k9mail.legacy.message.controller.MessagingListener
import app.k9mail.legacy.message.controller.SimpleMessagingListener
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

/**
 * TODO: Move this sync-state tracking into the sync feature and remove this legacy listener.
 */
internal class MemorizingMessagingListener : SimpleMessagingListener() {
    var memories: MutableMap<String?, Memory> = HashMap<String?, Memory>(31)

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
                if (memory.syncingState != null) {
                    when (memory.syncingState) {
                        MemorizingState.STARTED -> syncStarted = memory
                        MemorizingState.FINISHED -> other.synchronizeMailboxFinished(memory.accountId, memory.folderId)
                        MemorizingState.FAILED -> other.synchronizeMailboxFailed(
                            memory.accountId, memory.folderId,
                            memory.failureMessage
                        )
                    }
                }
            }
            var somethingStarted: Memory? = null
            if (syncStarted != null) {
                other.synchronizeMailboxStarted(syncStarted.accountId, syncStarted.folderId)
                somethingStarted = syncStarted
            }
            if (somethingStarted != null && somethingStarted.folderTotal > 0) {
                other.synchronizeMailboxProgress(
                    somethingStarted.accountId, somethingStarted.folderId,
                    somethingStarted.folderCompleted, somethingStarted.folderTotal
                )
            }
        }
    }

    @Synchronized
    public override fun synchronizeMailboxStarted(accountId: AccountId, folderId: FolderId?) {
        val memory = getMemory(accountId, folderId)
        memory.syncingState = MemorizingState.STARTED
        memory.folderCompleted = 0
        memory.folderTotal = 0
    }

    @Synchronized
    public override fun synchronizeMailboxFinished(accountId: AccountId, folderId: FolderId?) {
        val memory = getMemory(accountId, folderId)
        memory.syncingState = MemorizingState.FINISHED
    }

    @Synchronized
    public override fun synchronizeMailboxFailed(
        accountId: AccountId, folderId: FolderId?,
        message: String?
    ) {
        val memory = getMemory(accountId, folderId)
        memory.syncingState = MemorizingState.FAILED
        memory.failureMessage = message
    }

    @Synchronized
    public override fun synchronizeMailboxProgress(
        accountId: AccountId, folderId: FolderId?, completed: Int,
        total: Int
    ) {
        val memory = getMemory(accountId, folderId)
        memory.folderCompleted = completed
        memory.folderTotal = total
    }

    private fun getMemory(accountId: AccountId, folderId: FolderId?): Memory {
        var memory = memories.get(getMemoryKey(accountId, folderId))
        if (memory == null) {
            memory = Memory(accountId, folderId)
            memories.put(getMemoryKey(memory.accountId, memory.folderId), memory)
        }
        return memory
    }

    private enum class MemorizingState {
        STARTED, FINISHED, FAILED
    }

    private class Memory(var accountId: AccountId, var folderId: FolderId?) {
        var syncingState: MemorizingState? = null
        var failureMessage: String? = null

        var folderCompleted: Int = 0
        var folderTotal: Int = 0
    }

    companion object {
        private fun getMemoryKey(accountId: AccountId?, folderId: FolderId?): String {
            return accountId.toString() + ":" + folderId
        }
    }
}
