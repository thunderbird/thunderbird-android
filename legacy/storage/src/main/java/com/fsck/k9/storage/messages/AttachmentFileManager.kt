package com.fsck.k9.storage.messages

import com.fsck.k9.helper.FileHelper
import com.fsck.k9.mailstore.StorageFilesProvider
import java.io.File
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.GeneralSettingsManager

private const val TAG = "AttachmentFileManager"

internal class AttachmentFileManager(
    private val storageFilesProvider: StorageFilesProvider,
    private val generalSettingsManager: GeneralSettingsManager,
    private val logger: Logger,
) {
    fun deleteFile(messagePartId: Long) {
        val file = getAttachmentFile(messagePartId)
        if (file.exists() && !file.delete() && generalSettingsManager.getConfig().debugging.isDebugLoggingEnabled) {
            logger.warn(tag = TAG) { "Couldn't delete message part file: ${file.absolutePath}" }
        }
    }

    fun moveTemporaryFile(temporaryFile: File, messagePartId: Long) {
        val destinationFile = getAttachmentFile(messagePartId)
        FileHelper.renameOrMoveByCopying(temporaryFile, destinationFile, logger)
    }

    fun copyFile(sourceMessagePartId: Long, destinationMessagePartId: Long) {
        val sourceFile = getAttachmentFile(sourceMessagePartId)
        val destinationFile = getAttachmentFile(destinationMessagePartId)
        sourceFile.copyTo(destinationFile)
    }

    fun getAttachmentFile(messagePartId: Long): File {
        val attachmentDirectory = storageFilesProvider.getAttachmentDirectory()
        return File(attachmentDirectory, messagePartId.toString())
    }
}
