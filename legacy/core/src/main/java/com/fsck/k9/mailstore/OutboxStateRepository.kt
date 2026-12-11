package com.fsck.k9.mailstore

import android.content.ContentValues
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import net.thunderbird.core.android.common.database.getIntOrThrow
import net.thunderbird.core.android.common.database.getLongOrThrow
import net.thunderbird.core.android.common.database.getStringOrNull
import net.thunderbird.core.android.common.database.getStringOrThrow
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageId

class OutboxStateRepository
@OptIn(ExperimentalTime::class)
constructor(
    private val database: LockableDatabase,
    private val clock: Clock,
    private val accountId: AccountId,
) {

    fun getOutboxState(messageId: MessageId): OutboxState {
        val legacyMessageId = messageId.toLegacyId()
        return database.execute(false) { db ->
            db.query(
                TABLE_NAME,
                COLUMNS,
                "$COLUMN_MESSAGE_ID = ?",
                arrayOf(legacyMessageId.toString()),
                null,
                null,
                null,
            ).use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw IllegalStateException("No outbox_state entry for message with id $messageId")
                }

                val sendStateString = cursor.getStringOrThrow(COLUMN_SEND_STATE)
                val numberOfSendAttempts = cursor.getIntOrThrow(COLUMN_NUMBER_OF_SEND_ATTEMPTS)
                val sendErrorTimestamp = cursor.getLongOrThrow(COLUMN_ERROR_TIMESTAMP)
                val sendError = cursor.getStringOrNull(COLUMN_ERROR)

                val sendState = SendState.fromDatabaseName(sendStateString)

                OutboxState(sendState, numberOfSendAttempts, sendError, sendErrorTimestamp)
            }
        }
    }

    fun initializeOutboxState(messageId: MessageId) {
        val legacyMessageId = messageId.toLegacyId()
        database.execute(false) { db ->
            val contentValues = ContentValues().apply {
                put(COLUMN_MESSAGE_ID, legacyMessageId)
                put(COLUMN_SEND_STATE, SendState.READY.databaseName)
            }

            db.insert(TABLE_NAME, null, contentValues)
        }
    }

    fun removeOutboxState(messageId: MessageId) {
        val legacyMessageId = messageId.toLegacyId()
        database.execute(false) { db ->
            db.delete(TABLE_NAME, "$COLUMN_MESSAGE_ID = ?", arrayOf(legacyMessageId.toString()))
        }
    }

    fun incrementSendAttempts(messageId: MessageId) {
        val legacyMessageId = messageId.toLegacyId()
        database.execute(false) { db ->
            db.execSQL(
                "UPDATE $TABLE_NAME " +
                    "SET $COLUMN_NUMBER_OF_SEND_ATTEMPTS = $COLUMN_NUMBER_OF_SEND_ATTEMPTS + 1 " +
                    "WHERE $COLUMN_MESSAGE_ID = ?",
                arrayOf(legacyMessageId.toString()),
            )
        }
    }

    fun decrementSendAttempts(messageId: MessageId) {
        val legacyMessageId = messageId.toLegacyId()
        database.execute(false) { db ->
            db.execSQL(
                "UPDATE $TABLE_NAME " +
                    "SET $COLUMN_NUMBER_OF_SEND_ATTEMPTS = $COLUMN_NUMBER_OF_SEND_ATTEMPTS - 1 " +
                    "WHERE $COLUMN_MESSAGE_ID = ?",
                arrayOf(legacyMessageId.toString()),
            )
        }
    }

    fun setSendAttemptError(messageId: MessageId, errorMessage: String) {
        val legacyMessageId = messageId.toLegacyId()
        @OptIn(ExperimentalTime::class)
        val sendErrorTimestamp = clock.now().toEpochMilliseconds()

        database.execute(false) { db ->
            val contentValues = ContentValues().apply {
                put(COLUMN_SEND_STATE, SendState.ERROR.databaseName)
                put(COLUMN_ERROR_TIMESTAMP, sendErrorTimestamp)
                put(COLUMN_ERROR, errorMessage)
            }

            db.update(TABLE_NAME, contentValues, "$COLUMN_MESSAGE_ID = ?", arrayOf(legacyMessageId.toString()))
        }
    }

    fun setSendAttemptsExceeded(messageId: MessageId) {
        val legacyMessageId = messageId.toLegacyId()
        @OptIn(ExperimentalTime::class)
        val sendErrorTimestamp = clock.now().toEpochMilliseconds()

        database.execute(false) { db ->
            val contentValues = ContentValues().apply {
                put(COLUMN_SEND_STATE, SendState.RETRIES_EXCEEDED.databaseName)
                put(COLUMN_ERROR_TIMESTAMP, sendErrorTimestamp)
                putNull(COLUMN_ERROR)
            }

            db.update(TABLE_NAME, contentValues, "$COLUMN_MESSAGE_ID = ?", arrayOf(legacyMessageId.toString()))
        }
    }

    private fun MessageId.toLegacyId(): Long {
        require(LegacyMessageIdFactory.isLegacy(this)) { "Message ID is not backed by legacy storage" }
        require(LegacyMessageIdFactory.belongsToAccount(this, accountId.value)) {
            "Message ID does not belong to this account"
        }
        return LegacyMessageIdFactory.toLegacyId(this)
    }

    companion object {
        private const val TABLE_NAME = "outbox_state"
        private const val COLUMN_MESSAGE_ID = "message_id"
        private const val COLUMN_SEND_STATE = "send_state"
        private const val COLUMN_NUMBER_OF_SEND_ATTEMPTS = "number_of_send_attempts"
        private const val COLUMN_ERROR_TIMESTAMP = "error_timestamp"
        private const val COLUMN_ERROR = "error"

        private val COLUMNS = arrayOf(
            COLUMN_SEND_STATE,
            COLUMN_NUMBER_OF_SEND_ATTEMPTS,
            COLUMN_ERROR_TIMESTAMP,
            COLUMN_ERROR,
        )
    }
}
