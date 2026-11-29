package com.fsck.k9.activity.accounttabs

import app.k9mail.legacy.mailstore.MessageListChangedListener
import app.k9mail.legacy.mailstore.MessageListRepository
import app.k9mail.legacy.message.controller.MessageCountsProvider
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager

internal class AccountTabCountsObserver(
    private val accountManager: LegacyAccountManager,
    private val messageCountsProvider: MessageCountsProvider,
    private val messageListRepository: MessageListRepository,
    private val coroutineContext: CoroutineContext = Dispatchers.IO,
    private val refreshThrottleMillis: Long = DEFAULT_REFRESH_THROTTLE_MILLIS,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAccounts(): Flow<List<AccountTabSource>> {
        return accountManager
            .observeAll()
            .flatMapLatest { accounts ->
                if (accounts.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    val unreadFlows = accounts.map { account ->
                        observeUnreadCount(account)
                    }
                    combine(unreadFlows) { unreadCounts ->
                        accounts.mapIndexed { index, account ->
                            AccountTabSource(
                                uuid = account.id.toString(),
                                customName = account.profile.name,
                                email = runCatching { account.email }.getOrDefault(""),
                                chipColor = account.profile.color,
                                unreadCount = unreadCounts[index],
                            )
                        }
                    }
                }
            }
            .distinctUntilChanged()
    }

    private fun observeUnreadCount(account: LegacyAccount): Flow<Int> {
        return callbackFlow {
            val refreshSignals = Channel<Unit>(Channel.CONFLATED)
            refreshSignals.trySend(Unit)

            val listener = MessageListChangedListener {
                refreshSignals.trySend(Unit)
            }
            messageListRepository.addListener(account.id, listener)

            val worker = launch {
                var isFirstEmission = true
                for (ignored in refreshSignals) {
                    if (isFirstEmission) {
                        isFirstEmission = false
                    } else if (refreshThrottleMillis > 0L) {
                        delay(refreshThrottleMillis)
                        while (refreshSignals.tryReceive().isSuccess) {
                            // Drain coalesced signals accumulated during throttle window
                        }
                    }
                    val unread = runCatching {
                        messageCountsProvider.getMessageCounts(account.id).unread
                    }.getOrDefault(0)
                    trySend(unread.coerceAtLeast(0))
                }
            }

            awaitClose {
                messageListRepository.removeListener(listener)
                refreshSignals.close()
                worker.cancel()
            }
        }
            .distinctUntilChanged()
            .flowOn(coroutineContext)
    }

    companion object {
        private const val DEFAULT_REFRESH_THROTTLE_MILLIS = 200L
    }
}
