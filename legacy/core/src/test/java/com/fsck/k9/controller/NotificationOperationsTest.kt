package com.fsck.k9.controller

import app.k9mail.legacy.message.controller.MessageReference
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.fsck.k9.FakeLegacyAccount
import com.fsck.k9.notification.NotificationController
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.legacy.core.mailstore.folder.FakeOutboxFolderManager
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock

class NotificationOperationsTest {
    private val firstInboxFolderId = FolderIdFactory.create()
    private val firstSpamFolderId = FolderIdFactory.create()
    private val secondInboxFolderId = FolderIdFactory.create()
    private val otherSpamFolderId = FolderIdFactory.create()
    private val otherFolderId = FolderIdFactory.create()

    private val firstAccount = createAccount(inboxFolderId = firstInboxFolderId, spamFolderId = firstSpamFolderId)
    private val secondAccount = createAccount(inboxFolderId = secondInboxFolderId, spamFolderId = null)
    private val accountWithoutInbox = createAccount(inboxFolderId = null, spamFolderId = otherSpamFolderId)

    private val selectors = mutableMapOf<AccountId, (List<MessageReference>) -> List<MessageReference>>()
    private val notificationController = mock<NotificationController> {
        on { clearNewMailNotifications(any(), any<(List<MessageReference>) -> List<MessageReference>>()) } doAnswer {
            selectors[it.getArgument(0)] = it.getArgument(1)
        }
    }

    private val testSubject = NotificationOperations(
        notificationController = notificationController,
        accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount, accountWithoutInbox)),
        outboxFolderManager = FakeOutboxFolderManager(),
    )

    @Test
    fun `clearing the unified inbox should clear notifications of each account's inbox only`() {
        // Act
        testSubject.clearNotifications(LocalMessageSearch.createUnifiedSearch(FolderRole.INBOX))

        // Assert
        assertThat(selectors.keys).isEqualTo(setOf(firstAccount.id, secondAccount.id))
        val firstAccountMessages = listOf(
            firstAccount.message(folderId = firstInboxFolderId),
            firstAccount.message(folderId = otherFolderId),
        )
        assertThat(selectors.getValue(firstAccount.id)(firstAccountMessages))
            .containsExactly(firstAccount.message(folderId = firstInboxFolderId))
        val secondAccountMessages = listOf(
            secondAccount.message(folderId = otherFolderId),
            secondAccount.message(folderId = secondInboxFolderId),
        )
        assertThat(selectors.getValue(secondAccount.id)(secondAccountMessages))
            .containsExactly(secondAccount.message(folderId = secondInboxFolderId))
    }

    @Test
    fun `clearing a unified folder should clear notifications of each account's folder with that role only`() {
        // Act
        testSubject.clearNotifications(LocalMessageSearch.createUnifiedSearch(FolderRole.SPAM))

        // Assert
        assertThat(selectors.keys).isEqualTo(setOf(firstAccount.id, accountWithoutInbox.id))
        val firstAccountMessages = listOf(
            firstAccount.message(folderId = firstInboxFolderId),
            firstAccount.message(folderId = firstSpamFolderId),
        )
        assertThat(selectors.getValue(firstAccount.id)(firstAccountMessages))
            .containsExactly(firstAccount.message(folderId = firstSpamFolderId))
        val otherAccountMessages = listOf(accountWithoutInbox.message(folderId = otherSpamFolderId))
        assertThat(selectors.getValue(accountWithoutInbox.id)(otherAccountMessages))
            .containsExactly(accountWithoutInbox.message(folderId = otherSpamFolderId))
    }

    private fun createAccount(inboxFolderId: FolderId?, spamFolderId: FolderId?) =
        FakeLegacyAccount.create(id = AccountIdFactory.create())
            .copy(inboxFolderId = inboxFolderId, spamFolderId = spamFolderId)

    private fun LegacyAccount.message(folderId: FolderId) = MessageReference(
        id,
        folderId,
        uid = "uid-$folderId",
    )
}
