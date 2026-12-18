package net.thunderbird.feature.account.storage.legacy

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import kotlin.test.Test
import net.thunderbird.account.fake.FakeAccountData
import net.thunderbird.feature.account.storage.legacy.fake.FakeStorage
import net.thunderbird.feature.account.storage.legacy.fake.FakeStorageEditor
import net.thunderbird.feature.mail.folder.AccountFolderSettings
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.UnifiedFolderSettings

class LegacyAccountFolderSettingsStorageHandlerTest {
    private val testSubject = LegacyAccountFolderSettingsStorageHandler()

    @Test
    fun `load should return defaults when nothing is stored`() {
        // Arrange
        val storage = FakeStorage()

        // Act
        val result = testSubject.load(ACCOUNT_ID, storage)

        // Assert
        assertThat(result).isEqualTo(AccountFolderSettings())
    }

    @Test
    fun `load should populate unified folder settings from storage`() {
        // Arrange
        val storage = FakeStorage(
            mapOf(
                "$ACCOUNT_ID.unifiedFoldersIncluded" to "false",
                "$ACCOUNT_ID.unifiedFoldersInbox" to "true",
                "$ACCOUNT_ID.unifiedFoldersSent" to "false",
                "$ACCOUNT_ID.unifiedFoldersSpam" to "false",
            ),
        )

        // Act
        val result = testSubject.load(ACCOUNT_ID, storage)

        // Assert
        assertThat(result).isEqualTo(
            AccountFolderSettings(
                unified = UnifiedFolderSettings(
                    isAccountIncluded = false,
                    excludedRoles = setOf(FolderRole.SENT, FolderRole.SPAM),
                ),
            ),
        )
    }

    @Test
    fun `save should store unified folder settings`() {
        // Arrange
        val settings = AccountFolderSettings(
            unified = UnifiedFolderSettings(
                isAccountIncluded = false,
                excludedRoles = setOf(FolderRole.DRAFTS),
            ),
        )
        val editor = FakeStorageEditor()

        // Act
        testSubject.save(ACCOUNT_ID, settings, editor)

        // Assert
        assertThat(editor.values).isEqualTo(
            mapOf(
                "$ACCOUNT_ID.unifiedFoldersIncluded" to "false",
                "$ACCOUNT_ID.unifiedFoldersInbox" to "true",
                "$ACCOUNT_ID.unifiedFoldersDrafts" to "false",
                "$ACCOUNT_ID.unifiedFoldersSent" to "true",
                "$ACCOUNT_ID.unifiedFoldersArchive" to "true",
                "$ACCOUNT_ID.unifiedFoldersSpam" to "true",
                "$ACCOUNT_ID.unifiedFoldersTrash" to "true",
            ),
        )
    }

    @Test
    fun `save should not store an excluded outbox`() {
        // Arrange
        val settings = AccountFolderSettings(
            unified = UnifiedFolderSettings(excludedRoles = setOf(FolderRole.OUTBOX)),
        )
        val editor = FakeStorageEditor()

        // Act
        testSubject.save(ACCOUNT_ID, settings, editor)
        val result = testSubject.load(ACCOUNT_ID, FakeStorage(editor.values.mapValues { it.value.orEmpty() }))

        // Assert
        assertThat(result).isEqualTo(AccountFolderSettings())
    }

    @Test
    fun `delete should remove unified folder settings`() {
        // Arrange
        val editor = FakeStorageEditor()

        // Act
        testSubject.delete(ACCOUNT_ID, editor)

        // Assert
        assertThat(editor.removedKeys).containsExactlyInAnyOrder(
            "$ACCOUNT_ID.unifiedFoldersIncluded",
            "$ACCOUNT_ID.unifiedFoldersInbox",
            "$ACCOUNT_ID.unifiedFoldersDrafts",
            "$ACCOUNT_ID.unifiedFoldersSent",
            "$ACCOUNT_ID.unifiedFoldersArchive",
            "$ACCOUNT_ID.unifiedFoldersSpam",
            "$ACCOUNT_ID.unifiedFoldersTrash",
        )
    }

    private companion object {
        val ACCOUNT_ID = FakeAccountData.ACCOUNT_ID
    }
}
