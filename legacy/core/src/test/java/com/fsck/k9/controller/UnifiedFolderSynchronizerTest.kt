package com.fsck.k9.controller

import assertk.assertThat
import assertk.assertions.containsExactly
import com.fsck.k9.FakeLegacyAccount
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.legacy.core.mailstore.folder.FakeOutboxFolderManager
import org.junit.Test

class UnifiedFolderSynchronizerTest {
    private val firstSentFolderId = FolderIdFactory.create()
    private val secondSentFolderId = FolderIdFactory.create()
    private val firstAccount = createAccount(sentFolderId = firstSentFolderId)
    private val secondAccount = createAccount(sentFolderId = secondSentFolderId)
    private val folderSynchronizer = FakeFolderSynchronizer()

    private val testSubject = UnifiedFolderSynchronizer(
        accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount)),
        outboxFolderManager = FakeOutboxFolderManager(),
        folderSynchronizer = folderSynchronizer,
    )

    @Test
    fun `should synchronize each account's folder with the role and send its pending messages`() {
        testSubject.synchronize(FolderRole.SENT, listener = null)

        assertThat(folderSynchronizer.synchronizedFolders).containsExactly(
            firstAccount.id to firstSentFolderId,
            secondAccount.id to secondSentFolderId,
        )
        assertThat(folderSynchronizer.sentPendingMessages).containsExactly(firstAccount.id, secondAccount.id)
    }

    private fun createAccount(sentFolderId: FolderId): LegacyAccount =
        FakeLegacyAccount.create(id = AccountIdFactory.create()).copy(sentFolderId = sentFolderId)
}
