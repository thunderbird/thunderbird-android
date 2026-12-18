package com.fsck.k9.activity

import assertk.assertThat
import assertk.assertions.isSameInstanceAs
import com.fsck.k9.FakeLegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import org.junit.Test

class MessageHomeAccountSelectorTest {
    private val firstAccount = FakeLegacyAccount.create(AccountIdFactory.create())
    private val secondAccount = FakeLegacyAccount.create(AccountIdFactory.create())
    private val accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount))

    @Test
    fun `single-account search should replace current account`() {
        // Arrange
        val testSubject = LocalMessageSearch().apply {
            addAccountId(secondAccount.id)
        }

        // Act
        val result = testSubject.resolveAccount(
            currentAccount = firstAccount,
            accountManager = accountManager,
        )

        // Assert
        assertThat(result).isSameInstanceAs(secondAccount)
    }

    @Test
    fun `unified search should keep current account`() {
        // Arrange
        val testSubject = LocalMessageSearch.createUnifiedSearch(FolderRole.SENT)

        // Act
        val result = testSubject.resolveAccount(
            currentAccount = firstAccount,
            accountManager = accountManager,
        )

        // Assert
        assertThat(result).isSameInstanceAs(firstAccount)
    }
}
