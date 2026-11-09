package com.fsck.k9.helper

import java.io.File
import java.io.IOException
import net.thunderbird.components.core.logging.Logger

object FileHelper {

    private const val TAG = "FileHelper"

    @JvmStatic
    @Suppress("TooGenericExceptionCaught")
    fun touchFile(parentDir: File, name: String, logger: Logger) {
        val file = File(parentDir, name)
        try {
            if (!file.exists()) {
                if (!file.createNewFile()) {
                    logger.debug(tag = TAG) { "Unable to create file: ${file.absolutePath}" }
                }
            } else {
                if (!file.setLastModified(System.currentTimeMillis())) {
                    logger.debug(tag = TAG) { "Unable to change last modification date: ${file.absolutePath}" }
                }
            }
        } catch (e: Exception) {
            logger.debug(tag = TAG, throwable = e) { "Unable to touch file: ${file.absolutePath}" }
        }
    }

    @JvmStatic
    @Throws(IOException::class)
    fun renameOrMoveByCopying(from: File, to: File, logger: Logger) {
        deleteFileIfExists(to)
        val renameFailed = !from.renameTo(to)
        if (renameFailed) {
            from.copyTo(target = to, overwrite = true)
            val deleteFromFailed = !from.delete()
            if (deleteFromFailed) {
                logger.error(tag = TAG) { "Unable to delete source file after copying to destination!" }
            }
        }
    }

    @Throws(IOException::class)
    private fun deleteFileIfExists(file: File) {
        if (file.exists() && !file.delete()) {
            throw IOException("Unable to delete file: ${file.absolutePath}")
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun move(from: File, to: File, logger: Logger): Boolean {
        if (to.exists()) {
            if (!to.delete()) {
                logger.debug(tag = TAG) { "Unable to delete file: ${to.absolutePath}" }
            }
        }

        val parent = to.parentFile
        if (parent != null && !parent.mkdirs()) {
            logger.debug(tag = TAG) { "Unable to make directories: ${parent.absolutePath}" }
        }
        return try {
            from.copyTo(target = to, overwrite = true)
            val deleteFromFailed = !from.delete()
            if (deleteFromFailed) {
                logger.error(tag = TAG) { "Unable to delete source file after copying to destination!" }
            }
            true
        } catch (e: Exception) {
            logger.warn(tag = TAG, throwable = e) { "cannot move ${from.absolutePath} to ${to.absolutePath}" }
            false
        }
    }
}
