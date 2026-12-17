package com.fsck.k9.activity

import android.os.Bundle
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageIdFactory
import org.junit.Test

private val ACCOUNT_ID = AccountIdFactory.create()
private const val STATE_KEY_DRAFT_ID = "com.fsck.k9.activity.MessageCompose.draftId"

class MessageComposeDraftIdStateTest : RobolectricTest() {

    @Test
    fun `draft backed by legacy storage should be stored as text and restored`() {
        // Arrange
        val draftId = LegacyMessageIdFactory.of(ACCOUNT_ID.value, 42L)
        val outState = Bundle()

        // Act
        MessageCompose.putDraftId(outState, draftId)
        val result = MessageCompose.getDraftId(outState, ACCOUNT_ID)

        // Assert
        assertThat(outState.getString(STATE_KEY_DRAFT_ID)).isEqualTo(draftId.toString())
        assertThat(result).isEqualTo(draftId)
    }

    @Test
    fun `draft not backed by legacy storage should be stored as its text`() {
        // Arrange
        val draftId = MessageIdFactory.create()
        val outState = Bundle()

        // Act
        MessageCompose.putDraftId(outState, draftId)

        // Assert
        assertThat(outState.getString(STATE_KEY_DRAFT_ID)).isEqualTo(draftId.toString())
    }

    @Test
    fun `stored legacy number should be read as legacy draft`() {
        // Arrange
        val savedInstanceState = Bundle().apply { putLong(STATE_KEY_DRAFT_ID, 42L) }

        // Act
        val result = MessageCompose.getDraftId(savedInstanceState, ACCOUNT_ID)

        // Assert
        assertThat(result).isEqualTo(LegacyMessageIdFactory.of(ACCOUNT_ID.value, 42L))
    }

    @Test
    fun `stored draft text should be read as draft id`() {
        // Arrange
        val draftId = MessageIdFactory.create()
        val savedInstanceState = Bundle().apply { putString(STATE_KEY_DRAFT_ID, draftId.toString()) }

        // Act
        val result = MessageCompose.getDraftId(savedInstanceState, ACCOUNT_ID)

        // Assert
        assertThat(result).isEqualTo(draftId)
    }

    @Test
    fun `missing draft id should be read as no draft`() {
        // Act
        val result = MessageCompose.getDraftId(Bundle(), ACCOUNT_ID)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `stored negative number should be read as no draft`() {
        // Arrange
        val savedInstanceState = Bundle().apply { putLong(STATE_KEY_DRAFT_ID, -1L) }

        // Act
        val result = MessageCompose.getDraftId(savedInstanceState, ACCOUNT_ID)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `unreadable stored text should be read as no draft`() {
        // Arrange
        val savedInstanceState = Bundle().apply { putString(STATE_KEY_DRAFT_ID, "not a message id") }

        // Act
        val result = MessageCompose.getDraftId(savedInstanceState, ACCOUNT_ID)

        // Assert
        assertThat(result).isNull()
    }
}
