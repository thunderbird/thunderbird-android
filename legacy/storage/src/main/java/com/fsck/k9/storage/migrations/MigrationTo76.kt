package com.fsck.k9.storage.migrations

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.fsck.k9.mailstore.MigrationsHelper
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.common.database.map
import net.thunderbird.core.common.mail.Protocols
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

private const val TAG = "MigrationTo76"

/**
 * Clean up special local folders
 *
 * In the past local special folders were not always created. For example, when importing settings or when setting up
 * an account, but checking the server settings didn't succeed and the user decided to continue anyway.
 *
 * Clicking "Next" in the incoming server settings screen would check the server settings and, in the case of success,
 * create new special local folders even if they already existed. So it's also possible existing installations have
 * multiple special local folders of one type.
 *
 * Here, we clean up local special folders to have exactly one of each type. Messages in additional folders will be
 * moved to the folder we keep and then the other folders will be deleted. An exception are messages in old Outbox
 * folders. They will be deleted and not be moved to the new/current Outbox folder because this would cause potentially
 * very old messages to be sent. The right thing would be to move them to the Drafts folder. But this is much more
 * complicated. They'd have to be uploaded if the Drafts folder is not a local folder. It's also not clear what should
 * happen if there is no Drafts folder configured.
 */
internal class MigrationTo76(
    private val db: SQLiteDatabase,
    private val migrationsHelper: MigrationsHelper,
    private val logger: Logger,
) {
    fun cleanUpSpecialLocalFolders() {
        val account = migrationsHelper.account
        if (!account.isPop3()) return

        logger.verbose(tag = TAG) { "Cleaning up Drafts folder" }
        val draftsFolderId = account.draftsFolderId?.toLegacyId()
            ?: createFolder("Drafts", "Drafts", DRAFTS_FOLDER_TYPE)
        moveMessages(DRAFTS_FOLDER_TYPE, draftsFolderId)

        logger.verbose(tag = TAG) { "Cleaning up Sent folder" }
        val sentFolderId = account.sentFolderId?.toLegacyId() ?: createFolder("Sent", "Sent", SENT_FOLDER_TYPE)
        moveMessages(SENT_FOLDER_TYPE, sentFolderId)

        logger.verbose(tag = TAG) { "Cleaning up Trash folder" }
        val trashFolderId = account.trashFolderId?.toLegacyId() ?: createFolder("Trash", "Trash", TRASH_FOLDER_TYPE)
        moveMessages(TRASH_FOLDER_TYPE, trashFolderId)

        migrationsHelper.updateAccount { latestAccount ->
            latestAccount.copy(
                draftsFolderId = LegacyFolderIdFactory.of(account.id.value, draftsFolderId),
                sentFolderId = LegacyFolderIdFactory.of(account.id.value, sentFolderId),
                trashFolderId = LegacyFolderIdFactory.of(account.id.value, trashFolderId),
            )
        }
    }

    private fun createFolder(name: String, serverId: String, type: String): Long {
        logger.verbose(tag = TAG) { "  Creating new local folder (name=$name, serverId=$serverId, type=$type)…" }
        val values = ContentValues().apply {
            put("name", name)
            put("visible_limit", 25)
            put("integrate", 0)
            put("top_group", 0)
            put("poll_class", "NO_CLASS")
            put("push_class", "SECOND_CLASS")
            put("display_class", "NO_CLASS")
            put("server_id", serverId)
            put("local_only", 1)
            put("type", type)
        }

        val folderId = db.insert("folders", null, values)
        logger.verbose(tag = TAG) { "    Created folder with ID $folderId" }

        return folderId
    }

    private fun getOtherFolders(folderType: String, excludeFolderId: Long): List<Long> {
        return db.query(
            "folders",
            arrayOf("id"),
            "local_only = 1 AND type = ? AND id != ?",
            arrayOf(folderType, excludeFolderId.toString()),
            null,
            null,
            null,
        ).use { cursor ->
            cursor.map { cursor.getLong(0) }
        }
    }

    private fun moveMessages(folderType: String, destinationFolderId: Long) {
        val sourceFolderIds = getOtherFolders(folderType, destinationFolderId)
        for (sourceFolderId in sourceFolderIds) {
            moveMessages(sourceFolderId, destinationFolderId)
            deleteFolder(sourceFolderId)
        }
    }

    private fun moveMessages(sourceFolderId: Long, destinationFolderId: Long) {
        logger.verbose(tag = TAG) {
            "  Moving messages from folder [$sourceFolderId] to folder [$destinationFolderId]…"
        }

        val values = ContentValues().apply {
            put("folder_id", destinationFolderId)
        }
        val rows = db.update("messages", values, "folder_id = ?", arrayOf(sourceFolderId.toString()))

        logger.verbose(tag = TAG) { "    $rows messages moved." }
    }

    private fun deleteFolder(folderId: Long) {
        logger.verbose(tag = TAG) { "  Deleting folder [$folderId]" }
        db.delete("folders", "id = ?", arrayOf(folderId.toString()))
    }

    private fun LegacyAccount.isPop3() = incomingServerSettings.type == Protocols.POP3

    private fun FolderId.toLegacyId(): Long {
        require(LegacyFolderIdFactory.isLegacy(this)) { "Folder ID is not backed by legacy storage" }
        return LegacyFolderIdFactory.toLegacyId(this)
    }

    companion object {
        private const val DRAFTS_FOLDER_TYPE = "drafts"
        private const val SENT_FOLDER_TYPE = "sent"
        private const val TRASH_FOLDER_TYPE = "trash"
    }
}
