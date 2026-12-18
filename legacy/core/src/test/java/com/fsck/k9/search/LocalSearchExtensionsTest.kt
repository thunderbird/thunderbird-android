package com.fsck.k9.search

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import com.fsck.k9.FakeLegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.AccountFolderSettings
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.UnifiedFolderSettings
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.legacy.core.mailstore.folder.FakeOutboxFolderManager
import org.junit.Test

class LocalSearchExtensionsTest {

    @Test
    fun `unifiedFolderRole should return the role of a unified search`() {
        val search = LocalMessageSearch.createUnifiedSearch(FolderRole.SENT)

        assertThat(search.unifiedFolderRole).isEqualTo(FolderRole.SENT)
    }

    @Test
    fun `unifiedFolderRole should return null for an account search`() {
        val search = LocalMessageSearch()

        assertThat(search.unifiedFolderRole).isNull()
    }

    @Test
    fun `unifiedFolderIdsFor should return each account's folder with the role and leave out accounts without one`() {
        // Arrange
        val firstSentFolderId = FolderIdFactory.create()
        val secondSentFolderId = FolderIdFactory.create()
        val firstAccount = createAccount(sentFolderId = firstSentFolderId)
        val secondAccount = createAccount(sentFolderId = secondSentFolderId)
        val accountWithoutSentFolder = createAccount(sentFolderId = null)
        val accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount, accountWithoutSentFolder))

        // Act
        val result = accountManager.unifiedFolderIdsFor(FolderRole.SENT, FakeOutboxFolderManager())

        // Assert
        assertThat(result).isEqualTo(
            mapOf(
                firstAccount.id to firstSentFolderId,
                secondAccount.id to secondSentFolderId,
            ),
        )
    }

    @Test
    fun `unifiedFolderIdsFor should return each account's outbox`() {
        // Arrange
        val firstAccount = createAccount(sentFolderId = null)
        val secondAccount = createAccount(sentFolderId = null)
        val firstOutboxFolderId = FolderIdFactory.create()
        val secondOutboxFolderId = FolderIdFactory.create()
        val accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount))
        val outboxFolderManager = FakeOutboxFolderManager(
            outboxIdMapping = mutableMapOf(
                firstAccount.id to firstOutboxFolderId,
                secondAccount.id to secondOutboxFolderId,
            ),
        )

        // Act
        val result = accountManager.unifiedFolderIdsFor(FolderRole.OUTBOX, outboxFolderManager)

        // Assert
        assertThat(result).isEqualTo(
            mapOf(
                firstAccount.id to firstOutboxFolderId,
                secondAccount.id to secondOutboxFolderId,
            ),
        )
    }

    @Test
    fun `unifiedFolderIdsFor should leave out excluded accounts and excluded roles`() {
        // Arrange
        val includedFolderId = FolderIdFactory.create()
        val includedAccount = createAccount(sentFolderId = includedFolderId)
        val excludedAccount = createAccount(
            sentFolderId = FolderIdFactory.create(),
            unifiedFolderSettings = UnifiedFolderSettings(isAccountIncluded = false),
        )
        val accountWithExcludedRole = createAccount(
            sentFolderId = FolderIdFactory.create(),
            unifiedFolderSettings = UnifiedFolderSettings(excludedRoles = setOf(FolderRole.SENT)),
        )
        val accountManager = FakeLegacyAccountManager(listOf(includedAccount, excludedAccount, accountWithExcludedRole))

        // Act
        val result = accountManager.unifiedFolderIdsFor(FolderRole.SENT, FakeOutboxFolderManager())

        // Assert
        assertThat(result).isEqualTo(mapOf(includedAccount.id to includedFolderId))
    }

    @Test
    fun `unifiedFolderIdsFor should keep the outbox of an excluded account`() {
        // Arrange
        val excludedAccount = createAccount(
            sentFolderId = null,
            unifiedFolderSettings = UnifiedFolderSettings(isAccountIncluded = false),
        )
        val accountManager = FakeLegacyAccountManager(listOf(excludedAccount))
        val outboxFolderId = FolderIdFactory.create()
        val outboxFolderManager = FakeOutboxFolderManager(
            outboxIdMapping = mutableMapOf(excludedAccount.id to outboxFolderId),
        )

        // Act
        val result = accountManager.unifiedFolderIdsFor(FolderRole.OUTBOX, outboxFolderManager)

        // Assert
        assertThat(result).isEqualTo(mapOf(excludedAccount.id to outboxFolderId))
    }

    @Test
    fun `conditionsFor should return null for a unified search when the account is excluded`() {
        // Arrange
        val search = LocalMessageSearch.createUnifiedSearch(FolderRole.SENT)
        val account = createAccount(
            sentFolderId = FolderIdFactory.create(),
            unifiedFolderSettings = UnifiedFolderSettings(isAccountIncluded = false),
        )

        // Act
        val result = search.conditionsFor(account, FakeOutboxFolderManager())

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `conditionsFor should return conditions for a unified search when the account is included`() {
        // Arrange
        val search = LocalMessageSearch.createUnifiedSearch(FolderRole.SENT)
        val account = createAccount(sentFolderId = FolderIdFactory.create())

        // Act
        val result = search.conditionsFor(account, FakeOutboxFolderManager())

        // Assert
        assertThat(result).isNotNull()
    }

    @Test
    fun `folderIdFor should ignore the unified folder settings`() {
        // Arrange
        val sentFolderId = FolderIdFactory.create()
        val account = createAccount(
            sentFolderId = sentFolderId,
            unifiedFolderSettings = UnifiedFolderSettings(isAccountIncluded = false),
        )

        // Act
        val result = account.folderIdFor(FolderRole.SENT, FakeOutboxFolderManager())

        // Assert
        assertThat(result).isEqualTo(sentFolderId)
    }

    private fun createAccount(
        sentFolderId: FolderId?,
        unifiedFolderSettings: UnifiedFolderSettings = UnifiedFolderSettings(),
    ) = FakeLegacyAccount.create(id = AccountIdFactory.create()).copy(
        sentFolderId = sentFolderId,
        folderSettings = AccountFolderSettings(unified = unifiedFolderSettings),
    )
}
