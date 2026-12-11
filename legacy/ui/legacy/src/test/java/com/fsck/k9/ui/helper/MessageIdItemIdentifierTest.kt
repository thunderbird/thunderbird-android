package com.fsck.k9.ui.helper

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import kotlin.uuid.Uuid
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageIdFactory
import org.junit.Test

class MessageIdItemIdentifierTest {

    @Test
    fun `toItemIdentifier should put the account number above the legacy id when given a legacy message id`() {
        // Arrange
        val testSubject = LegacyMessageIdFactory.of(Uuid.random(), 42L)

        // Act
        val result = testSubject.toItemIdentifier(accountNumber = 2)

        // Assert
        assertThat(result).isEqualTo((3L shl 52) + 42L)
    }

    @Test
    fun `toItemIdentifier should differ for messages of different accounts with the same legacy id`() {
        // Arrange
        val testSubject = LegacyMessageIdFactory.of(Uuid.parse("00000000-0000-7000-8000-000000000001"), 42L)
        val otherMessageId = LegacyMessageIdFactory.of(Uuid.parse("00000000-0000-7000-8000-000000000031"), 42L)

        // Act
        val result = testSubject.toItemIdentifier(accountNumber = 0)
        val otherResult = otherMessageId.toItemIdentifier(accountNumber = 1)

        // Assert
        assertThat(result).isNotEqualTo(otherResult)
    }

    @Test
    fun `toItemIdentifier should combine both halves when given a message id not backed by legacy storage`() {
        // Arrange
        val testSubject = MessageIdFactory.of("01234567-89ab-7def-8123-456789abcdef")

        // Act
        val result = testSubject.toItemIdentifier(accountNumber = 0)

        // Assert
        assertThat(result).isEqualTo(0x0123_4567_89AB_7DEFL xor -0x7EDC_BA98_7654_3211L)
    }
}
