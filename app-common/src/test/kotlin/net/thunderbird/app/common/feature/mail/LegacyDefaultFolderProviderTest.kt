package net.thunderbird.app.common.feature.mail

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import net.thunderbird.account.fake.FakeAccountData
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.testing.FakeOutboxFolderManager

class LegacyDefaultFolderProviderTest {

    private val outboxFolderId = FolderIdFactory.create()
    private val inboxFolderId = FolderIdFactory.create()
    private val autoExpandFolderId = FolderIdFactory.create()

    @Test
    fun `returns the auto-expand folder when set`() {
        // Arrange
        val testSubject = createTestSubject(
            FakeData.legacyAccount.copy(autoExpandFolderId = autoExpandFolderId, inboxFolderId = inboxFolderId),
        )

        // Act
        val result = testSubject.getDefaultFolder(FakeData.legacyAccount.id)

        // Assert
        assertThat(result).isEqualTo(autoExpandFolderId)
    }

    @Test
    fun `falls back to the inbox when no auto-expand folder is set`() {
        // Arrange
        val testSubject = createTestSubject(FakeData.legacyAccount.copy(inboxFolderId = inboxFolderId))

        // Act
        val result = testSubject.getDefaultFolder(FakeData.legacyAccount.id)

        // Assert
        assertThat(result).isEqualTo(inboxFolderId)
    }

    @Test
    fun `falls back to the outbox when neither auto-expand nor inbox is set`() {
        // Arrange
        val testSubject = createTestSubject(FakeData.legacyAccount)

        // Act
        val result = testSubject.getDefaultFolder(FakeData.legacyAccount.id)

        // Assert
        assertThat(result).isEqualTo(outboxFolderId)
    }

    @Test
    fun `throws when the account does not exist`() {
        // Arrange
        val testSubject = createTestSubject(FakeData.legacyAccount)

        // Act & Assert
        assertFailure { testSubject.getDefaultFolder(FakeAccountData.ACCOUNT_ID_OTHER) }
            .isInstanceOf<IllegalStateException>()
    }

    private fun createTestSubject(account: LegacyAccount) =
        LegacyDefaultFolderProvider(
            outboxFolderManager = FakeOutboxFolderManager(outboxFolderId = outboxFolderId),
            accountManager = FakeLegacyAccountManager(listOf(account)),
        )
}
