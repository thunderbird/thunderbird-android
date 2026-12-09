package app.k9mail.legacy.mailstore

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.fsck.k9.mail.AuthType
import com.fsck.k9.mail.ConnectionSecurity
import com.fsck.k9.mail.ServerSettings
import kotlin.test.Test
import net.thunderbird.core.android.account.Identity
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.storage.profile.AvatarDto
import net.thunderbird.feature.account.storage.profile.AvatarTypeDto
import net.thunderbird.feature.account.storage.profile.ProfileDto
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

class FolderTypeMapperTest {
    private val testSubject = FolderTypeMapper

    @Test
    fun `folderTypeOf should return the type of each special folder`() {
        // Arrange
        val account = createAccount().copy(
            inboxFolderId = INBOX_FOLDER_ID,
            sentFolderId = SENT_FOLDER_ID,
            trashFolderId = TRASH_FOLDER_ID,
            draftsFolderId = DRAFTS_FOLDER_ID,
            archiveFolderId = ARCHIVE_FOLDER_ID,
            spamFolderId = SPAM_FOLDER_ID,
        )
        val expected = mapOf(
            INBOX_FOLDER_ID to FolderType.INBOX,
            SENT_FOLDER_ID to FolderType.SENT,
            TRASH_FOLDER_ID to FolderType.TRASH,
            DRAFTS_FOLDER_ID to FolderType.DRAFTS,
            ARCHIVE_FOLDER_ID to FolderType.ARCHIVE,
            SPAM_FOLDER_ID to FolderType.SPAM,
        )

        // Act
        val result = expected.keys.associateWith { folderId ->
            testSubject.folderTypeOf(account, folderId)
        }

        // Assert
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun `folderTypeOf should return REGULAR for a folder that is no special folder`() {
        // Arrange
        val account = createAccount().copy(inboxFolderId = INBOX_FOLDER_ID)

        // Act
        val result = testSubject.folderTypeOf(account, REGULAR_FOLDER_ID)

        // Assert
        assertThat(result).isEqualTo(FolderType.REGULAR)
    }

    private fun createAccount(): LegacyAccount {
        val accountId = AccountIdFactory.create()
        return LegacyAccount(
            id = accountId,
            name = "Account",
            email = "user@example.com",
            profile = ProfileDto(
                id = accountId,
                name = "Account",
                color = 0,
                avatar = AvatarDto(accountId = accountId, AvatarTypeDto.MONOGRAM, "A", null, null),
            ),
            incomingServerSettings = createServerSettings(type = "imap", host = "imap.example.com", port = 993),
            outgoingServerSettings = createServerSettings(type = "smtp", host = "smtp.example.com", port = 465),
            identities = listOf(Identity(name = "Account", email = "user@example.com")),
        )
    }

    private fun createServerSettings(type: String, host: String, port: Int) = ServerSettings(
        type = type,
        host = host,
        port = port,
        connectionSecurity = ConnectionSecurity.SSL_TLS_REQUIRED,
        authenticationType = AuthType.PLAIN,
        username = "user",
        password = "password",
        clientCertificateAlias = null,
    )

    private companion object {
        val INBOX_FOLDER_ID = LegacyFolderIdFactory.of(1L)
        val SENT_FOLDER_ID = LegacyFolderIdFactory.of(2L)
        val TRASH_FOLDER_ID = LegacyFolderIdFactory.of(3L)
        val DRAFTS_FOLDER_ID = LegacyFolderIdFactory.of(4L)
        val ARCHIVE_FOLDER_ID = LegacyFolderIdFactory.of(5L)
        val SPAM_FOLDER_ID = LegacyFolderIdFactory.of(6L)
        val REGULAR_FOLDER_ID = LegacyFolderIdFactory.of(7L)
    }
}
