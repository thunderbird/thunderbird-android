package com.fsck.k9.storage.notifications

import android.database.sqlite.SQLiteDatabase
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.mailstore.LockableDatabase
import com.fsck.k9.notification.NotificationStore
import com.fsck.k9.notification.NotificationStoreOperation
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

class K9NotificationStore(
    private val lockableDatabase: LockableDatabase,
    private val accountId: AccountId,
) : NotificationStore {
    override fun persistNotificationChanges(operations: List<NotificationStoreOperation>) {
        lockableDatabase.execute(true) { db ->
            for (operation in operations) {
                when (operation) {
                    is NotificationStoreOperation.Add -> {
                        addNotification(db, operation.messageReference, operation.notificationId, operation.timestamp)
                    }
                    is NotificationStoreOperation.ChangeToActive -> {
                        setNotificationId(db, operation.messageReference, operation.notificationId)
                    }
                    is NotificationStoreOperation.ChangeToInactive -> {
                        clearNotificationId(db, operation.messageReference)
                    }
                    is NotificationStoreOperation.Remove -> {
                        removeNotification(db, operation.messageReference)
                    }
                }
            }
        }
    }

    override fun clearNotifications() {
        lockableDatabase.execute<Unit>(false) { db ->
            db.delete("notifications", null, null)
        }
    }

    private fun addNotification(
        database: SQLiteDatabase,
        messageReference: MessageReference,
        notificationId: Int,
        timestamp: Long,
    ) {
        database.execSQL(
            "INSERT INTO notifications(message_id, notification_id, timestamp) " +
                "SELECT id, ?, ? FROM messages WHERE folder_id = ? AND uid = ?",
            arrayOf<Any>(notificationId, timestamp, messageReference.legacyFolderId, messageReference.uid),
        )
    }

    private fun setNotificationId(database: SQLiteDatabase, messageReference: MessageReference, notificationId: Int) {
        database.execSQL(
            "UPDATE notifications SET notification_id = ? WHERE message_id IN " +
                "(SELECT id FROM messages WHERE folder_id = ? AND uid = ?)",
            arrayOf<Any>(notificationId, messageReference.legacyFolderId, messageReference.uid),
        )
    }

    private fun clearNotificationId(database: SQLiteDatabase, messageReference: MessageReference) {
        database.execSQL(
            "UPDATE notifications SET notification_id = NULL WHERE message_id IN " +
                "(SELECT id FROM messages WHERE folder_id = ? AND uid = ?)",
            arrayOf<Any>(messageReference.legacyFolderId, messageReference.uid),
        )
    }

    private fun removeNotification(database: SQLiteDatabase, messageReference: MessageReference) {
        database.execSQL(
            "DELETE FROM notifications WHERE message_id IN (SELECT id FROM messages WHERE folder_id = ? AND uid = ?)",
            arrayOf<Any>(messageReference.legacyFolderId, messageReference.uid),
        )
    }

    private val MessageReference.legacyFolderId: Long
        get() {
            require(LegacyFolderIdFactory.isLegacy(folderId)) { "Folder ID is not backed by legacy storage" }
            require(LegacyFolderIdFactory.belongsToAccount(folderId, this@K9NotificationStore.accountId.value)) {
                "Folder ID does not belong to this account"
            }
            return LegacyFolderIdFactory.toLegacyId(folderId)
        }
}
