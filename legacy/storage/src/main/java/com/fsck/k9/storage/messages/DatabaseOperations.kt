package com.fsck.k9.storage.messages

import com.fsck.k9.mailstore.LockableDatabase
import com.fsck.k9.mailstore.StorageFilesProvider
import net.thunderbird.components.core.logging.Logger

private const val TAG = "DatabaseOperations"

internal class DatabaseOperations(
    private val lockableDatabase: LockableDatabase,
    private val storageFilesProvider: StorageFilesProvider,
    private val logger: Logger,
) {
    fun getSize(): Long {
        val attachmentDirectory = storageFilesProvider.getAttachmentDirectory()

        return lockableDatabase.execute(false) {
            val attachmentFiles = attachmentDirectory.listFiles() ?: emptyArray()
            val attachmentsSize = attachmentFiles.asSequence()
                .filter { file -> file.exists() }
                .fold(initial = 0L) { accumulatedSize, file ->
                    accumulatedSize + file.length()
                }

            val databaseFile = storageFilesProvider.getDatabaseFile()
            val databaseSize = databaseFile.length()

            databaseSize + attachmentsSize
        }
    }

    fun compact() {
        val sizeBefore = getSize()
        logger.info(tag = TAG) { "Before compaction size = $sizeBefore" }

        lockableDatabase.execute(false) { database ->
            database.execSQL("VACUUM")
        }

        val sizeAfter = getSize()
        logger.info(tag = TAG) { "After compaction size = $sizeAfter" }
    }
}
