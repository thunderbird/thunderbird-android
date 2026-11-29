package com.fsck.k9.activity.accounttabs

import app.k9mail.legacy.mailstore.MessageListChangedListener
import app.k9mail.legacy.mailstore.MessageListRepository
import app.k9mail.legacy.mailstore.MessageMapper
import app.k9mail.legacy.message.controller.MessageCounts
import app.k9mail.legacy.message.controller.MessageCountsProvider
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.fsck.k9.FakeLegacyAccount
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import net.thunderbird.core.android.account.Identity
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.feature.search.legacy.SearchAccount
import org.junit.Test

class AccountTabCountsObserverTest {

    @Test
    fun `emits empty list immediately when no accounts exist`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val accountsFlow = MutableStateFlow<List<LegacyAccount>>(emptyList())
        val observer = AccountTabCountsObserver(
            accountManager = FlowAccountManager(accountsFlow),
            messageCountsProvider = FakeMessageCountsProvider(mutableMapOf()),
            messageListRepository = FakeMessageListRepository(),
            coroutineContext = dispatcher,
        )

        val result = observer.observeAccounts().first()

        assertThat(result).isEmpty()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `emits updated unread counts when message list changes`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val qqId = AccountIdFactory.of("11111111-1111-1111-1111-111111111111")
        val gmailId = AccountIdFactory.of("22222222-2222-2222-2222-222222222222")
        val qq = createAccount(qqId, "1234567890@qq.com", 0xFF1E88E5.toInt())
        val gmail = createAccount(gmailId, "alice@gmail.com", 0xFFE53935.toInt())
        val accountsFlow = MutableStateFlow(listOf(qq, gmail))
        val unreadCounts = mutableMapOf(qqId to 2, gmailId to 5)
        val repository = FakeMessageListRepository()

        val observer = AccountTabCountsObserver(
            accountManager = FlowAccountManager(accountsFlow),
            messageCountsProvider = FakeMessageCountsProvider(unreadCounts),
            messageListRepository = repository,
            coroutineContext = dispatcher,
        )

        val emissions = mutableListOf<List<AccountTabSource>>()
        val job = launch {
            observer.observeAccounts().take(2).toList(emissions)
        }
        advanceUntilIdle()

        unreadCounts[qqId] = 7
        repository.notifyMessageListChanged(qqId)
        advanceUntilIdle()
        job.join()

        assertThat(emissions).hasSize(2)
        assertThat(emissions[0].map { it.unreadCount }).isEqualTo(listOf(2, 5))
        assertThat(emissions[1].map { it.unreadCount }).isEqualTo(listOf(7, 5))
    }

    private fun createAccount(id: AccountId, email: String, color: Int): LegacyAccount {
        val base = FakeLegacyAccount.create(
            id = id,
            name = email,
            email = email,
            identities = listOf(Identity(email = email)),
        )
        return base.copy(profile = base.profile.copy(color = color))
    }

    private class FlowAccountManager(
        private val accountsFlow: Flow<List<LegacyAccount>>,
    ) : FakeLegacyAccountManager(emptyList()) {
        override fun observeAll(): Flow<List<LegacyAccount>> = accountsFlow
    }

    private class FakeMessageCountsProvider(
        private val counts: Map<AccountId, Int>,
    ) : MessageCountsProvider {
        override fun getMessageCounts(accountId: AccountId): MessageCounts {
            return MessageCounts(unread = counts[accountId] ?: 0, starred = 0)
        }

        override fun getMessageCounts(searchAccount: SearchAccount): MessageCounts = MessageCounts(0, 0)
        override fun getMessageCounts(search: LocalMessageSearch): MessageCounts = MessageCounts(0, 0)
        override fun getMessageCountsFlow(search: LocalMessageSearch): Flow<MessageCounts> = error("Not implemented")
        override fun getUnreadMessageCount(accountId: AccountId, folderId: Long): Int = 0
    }

    private class FakeMessageListRepository : MessageListRepository {
        private val listenersByAccount = mutableMapOf<AccountId, MutableList<MessageListChangedListener>>()

        override fun addListener(listener: MessageListChangedListener) = Unit

        override fun addListener(accountId: AccountId, listener: MessageListChangedListener) {
            listenersByAccount.getOrPut(accountId) { mutableListOf() }.add(listener)
        }

        override fun removeListener(listener: MessageListChangedListener) {
            listenersByAccount.values.forEach { it.remove(listener) }
        }

        override fun notifyMessageListChanged(accountId: AccountId) {
            listenersByAccount[accountId]?.toList()?.forEach { it.onMessageListChanged() }
        }

        override fun <T> getMessages(
            accountId: AccountId,
            selection: String,
            selectionArgs: Array<String>,
            sortOrder: String,
            messageMapper: MessageMapper<T>,
        ): List<T> = emptyList()

        override fun <T> getThreadedMessages(
            accountId: AccountId,
            selection: String,
            selectionArgs: Array<String>,
            sortOrder: String,
            messageMapper: MessageMapper<T>,
        ): List<T> = emptyList()

        override fun <T> getThread(
            accountId: AccountId,
            threadId: Long,
            sortOrder: String,
            messageMapper: MessageMapper<T>,
        ): List<T> = emptyList()
    }
}
