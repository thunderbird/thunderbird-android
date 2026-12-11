package com.fsck.k9.mailstore

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import com.fsck.k9.K9RobolectricTest
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import net.thunderbird.core.testing.TestClock
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageIdFactory
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject

private val ACCOUNT_ID = AccountIdFactory.create()

@OptIn(ExperimentalTime::class)
class OutboxStateRepositoryTest : K9RobolectricTest() {
    private val localStoreProvider: LocalStoreProvider by inject()
    private val messageId = LegacyMessageIdFactory.of(ACCOUNT_ID.value, 42)
    private val nonLegacyMessageId = MessageIdFactory.create()
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private lateinit var database: LockableDatabase
    private lateinit var testSubject: OutboxStateRepository

    @Before
    fun setUp() {
        database = localStoreProvider.getInstance(AccountIdFactory.create()).database
        database.execute(false) { db ->
            db.execSQL("INSERT INTO messages (id) VALUES (42)")
        }
        testSubject = OutboxStateRepository(database, TestClock(now), ACCOUNT_ID)
    }

    @Test
    fun `getOutboxState reads state stored with a numeric message id`() {
        // Arrange
        insertOutboxState()

        // Act
        val result = testSubject.getOutboxState(messageId)

        // Assert
        assertThat(result).isEqualTo(OutboxState(SendState.READY, 0, null, 0))
    }

    @Test
    fun `initializeOutboxState stores the numeric message id`() {
        // Act
        testSubject.initializeOutboxState(messageId)

        // Assert
        database.execute(false) { db ->
            db.rawQuery("SELECT message_id, typeof(message_id), send_state FROM outbox_state", null).use { cursor ->
                assertThat(cursor.moveToFirst()).isTrue()
                assertThat(cursor.getLong(0)).isEqualTo(42L)
                assertThat(cursor.getString(1)).isEqualTo("integer")
                assertThat(cursor.getString(2)).isEqualTo("ready")
            }
        }
    }

    @Test
    fun `removeOutboxState removes state stored with a numeric message id`() {
        // Arrange
        insertOutboxState()

        // Act
        testSubject.removeOutboxState(messageId)

        // Assert
        database.execute(false) { db ->
            db.rawQuery("SELECT COUNT(*) FROM outbox_state WHERE message_id = 42", null).use { cursor ->
                cursor.moveToFirst()
                assertThat(cursor.getInt(0)).isEqualTo(0)
            }
        }
    }

    @Test
    fun `incrementSendAttempts updates state stored with a numeric message id`() {
        // Arrange
        insertOutboxState()

        // Act
        testSubject.incrementSendAttempts(messageId)

        // Assert
        assertThat(testSubject.getOutboxState(messageId)).isEqualTo(OutboxState(SendState.READY, 1, null, 0))
    }

    @Test
    fun `decrementSendAttempts updates state stored with a numeric message id`() {
        // Arrange
        insertOutboxState(numberOfSendAttempts = 2)

        // Act
        testSubject.decrementSendAttempts(messageId)

        // Assert
        assertThat(testSubject.getOutboxState(messageId)).isEqualTo(OutboxState(SendState.READY, 1, null, 0))
    }

    @Test
    fun `setSendAttemptError updates state stored with a numeric message id`() {
        // Arrange
        insertOutboxState(numberOfSendAttempts = 1)

        // Act
        testSubject.setSendAttemptError(messageId, "Sending failed")

        // Assert
        assertThat(testSubject.getOutboxState(messageId)).isEqualTo(
            OutboxState(SendState.ERROR, 1, "Sending failed", now.toEpochMilliseconds()),
        )
    }

    @Test
    fun `setSendAttemptsExceeded updates state stored with a numeric message id and clears the error`() {
        // Arrange
        insertOutboxState(numberOfSendAttempts = 5)
        testSubject.setSendAttemptError(messageId, "Sending failed")

        // Act
        testSubject.setSendAttemptsExceeded(messageId)

        // Assert
        assertThat(testSubject.getOutboxState(messageId)).isEqualTo(
            OutboxState(SendState.RETRIES_EXCEEDED, 5, null, now.toEpochMilliseconds()),
        )
    }

    @Test
    fun `getOutboxState rejects a message id created without an account`() {
        // Act & Assert
        assertFailure {
            testSubject.getOutboxState(LegacyMessageIdFactory.of(42))
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID does not belong to this account")
    }

    @Test
    fun `getOutboxState rejects a message id of another account`() {
        // Act & Assert
        assertFailure {
            testSubject.getOutboxState(LegacyMessageIdFactory.of(AccountIdFactory.create().value, 42))
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID does not belong to this account")
    }

    @Test
    fun `getOutboxState rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.getOutboxState(nonLegacyMessageId)
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    @Test
    fun `initializeOutboxState rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.initializeOutboxState(nonLegacyMessageId)
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    @Test
    fun `removeOutboxState rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.removeOutboxState(nonLegacyMessageId)
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    @Test
    fun `incrementSendAttempts rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.incrementSendAttempts(nonLegacyMessageId)
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    @Test
    fun `decrementSendAttempts rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.decrementSendAttempts(nonLegacyMessageId)
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    @Test
    fun `setSendAttemptError rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.setSendAttemptError(nonLegacyMessageId, "Sending failed")
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    @Test
    fun `setSendAttemptsExceeded rejects a non-legacy message id`() {
        // Act & Assert
        assertFailure {
            testSubject.setSendAttemptsExceeded(nonLegacyMessageId)
        }.isInstanceOf<IllegalArgumentException>()
            .hasMessage("Message ID is not backed by legacy storage")
    }

    private fun insertOutboxState(numberOfSendAttempts: Int = 0) {
        database.execute(false) { db ->
            db.execSQL(
                "INSERT INTO outbox_state (message_id, send_state, number_of_send_attempts) VALUES (42, 'ready', ?)",
                arrayOf(numberOfSendAttempts),
            )
        }
    }
}
