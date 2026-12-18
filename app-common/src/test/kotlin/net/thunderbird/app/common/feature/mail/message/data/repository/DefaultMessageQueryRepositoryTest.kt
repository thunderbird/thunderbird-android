package net.thunderbird.app.common.feature.mail.message.data.repository

import app.k9mail.legacy.mailstore.ListenableMessageStore
import app.k9mail.legacy.mailstore.MessageStore
import app.k9mail.legacy.mailstore.MessageStoreFactory
import app.k9mail.legacy.mailstore.MessageStoreManager
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageServerId
import net.thunderbird.feature.mail.message.domain.GetMessageIdCriteria
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultMessageQueryRepositoryTest {

    private val accountId = AccountIdFactory.create()
    private val folderId = FolderIdFactory.create()
    private val serverId = "server-msg-id-123"
    private val criteria = GetMessageIdCriteria(
        folderId = folderId,
        messageServerId = MessageServerId(serverId),
    )

    private val messageStore = mock<MessageStore>()
    private val messageStoreManager = MessageStoreManager(
        messageStoreFactory = object : MessageStoreFactory {
            override fun create(accountId: AccountId): ListenableMessageStore {
                check(accountId == this@DefaultMessageQueryRepositoryTest.accountId) { "Unexpected account" }
                return ListenableMessageStore(messageStore, mainImmediateDispatcher = UnconfinedTestDispatcher())
            }
        },
    )

    private val testSubject = DefaultMessageQueryRepository(
        logger = TestLogger(),
        messageStoreManager = messageStoreManager,
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `findIdByCriteria returns message id when matching message is found`() = runTest {
        // Arrange
        val expectedLegacyMessageId = 42L
        whenever(messageStore.getMessageId(folderId, serverId)).thenReturn(expectedLegacyMessageId)

        // Act
        val result = testSubject.findIdByCriteria(accountId, criteria)

        // Assert
        assertThat(result).isEqualTo(Outcome.success(LegacyMessageIdFactory.of(expectedLegacyMessageId)))
    }

    @Test
    fun `findIdByCriteria returns null when no matching message is found`() = runTest {
        // Arrange
        whenever(messageStore.getMessageId(folderId, serverId)).thenReturn(null)

        // Act
        val result = testSubject.findIdByCriteria(accountId, criteria)

        // Assert
        assertThat(result).isEqualTo(Outcome.success(null))
    }
}
