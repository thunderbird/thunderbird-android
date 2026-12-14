package app.k9mail.feature.widget.unread

import app.k9mail.feature.widget.unread.UnreadWidgetRepository.Companion.fromStoredFolderId
import app.k9mail.feature.widget.unread.UnreadWidgetRepository.Companion.toStoredFolderId
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import kotlin.test.Test
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.UnifiedAccountId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

private val ACCOUNT_ID = AccountIdFactory.create()

class UnreadWidgetRepositoryTest {
    @Test
    fun `folder backed by legacy storage should be stored as its legacy number`() {
        // Arrange
        val folderId = LegacyFolderIdFactory.of(ACCOUNT_ID.value, 42L)

        // Act
        val result = toStoredFolderId(folderId, ACCOUNT_ID)

        // Assert
        assertThat(result).isEqualTo("42")
    }

    @Test
    fun `folder backed by legacy storage of another account should be rejected`() {
        // Arrange
        val folderId = LegacyFolderIdFactory.of(AccountIdFactory.create().value, 42L)

        // Act & Assert
        assertFailure { toStoredFolderId(folderId, ACCOUNT_ID) }
            .isInstanceOf<IllegalArgumentException>()
            .hasMessage("Folder ID does not belong to this account")
    }

    @Test
    fun `folder not backed by legacy storage should be stored as its text`() {
        // Arrange
        val folderId = FolderIdFactory.create()

        // Act
        val result = toStoredFolderId(folderId, ACCOUNT_ID)

        // Assert
        assertThat(result).isEqualTo(folderId.toString())
    }

    @Test
    fun `stored legacy number should be read as legacy folder`() {
        // Act
        val result = fromStoredFolderId("42", ACCOUNT_ID)

        // Assert
        assertThat(result).isEqualTo(LegacyFolderIdFactory.of(ACCOUNT_ID.value, 42L))
    }

    @Test
    fun `stored folder text should be read as folder id`() {
        // Arrange
        val folderId = FolderIdFactory.create()

        // Act
        val result = fromStoredFolderId(folderId.toString(), ACCOUNT_ID)

        // Assert
        assertThat(result).isEqualTo(folderId)
    }

    @Test
    fun `stored negative number should be read as no folder`() {
        // Act
        val result = fromStoredFolderId("-1", ACCOUNT_ID)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `stored number that does not fit into a legacy folder ID should be read as no folder`() {
        // Act
        val result = fromStoredFolderId("281474976710656", ACCOUNT_ID)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `stored number of the unified account should be read as no folder`() {
        // Act
        val result = fromStoredFolderId("42", UnifiedAccountId)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `unreadable stored value should be read as no folder`() {
        // Act
        val result = fromStoredFolderId("not a folder id", ACCOUNT_ID)

        // Assert
        assertThat(result).isNull()
    }
}
