package com.fsck.k9.mailstore

import app.k9mail.legacy.mailstore.ListenableMessageStore
import app.k9mail.legacy.mailstore.MessageDetailsAccessor
import app.k9mail.legacy.mailstore.MessageListChangedListener
import app.k9mail.legacy.mailstore.MessageListRepository
import app.k9mail.legacy.mailstore.MessageMapper
import app.k9mail.legacy.mailstore.MessageStoreManager
import app.k9mail.legacy.message.extractors.PreviewResult
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.fsck.k9.mail.Address
import java.util.UUID
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.MessageIdFactory
import net.thunderbird.feature.mail.message.ThreadId
import net.thunderbird.feature.mail.message.ThreadIdFactory
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

private val MESSAGE_ID = MessageIdFactory.create()
private val MESSAGE_ID_2 = MessageIdFactory.create()
private val MESSAGE_ID_3 = MessageIdFactory.create()
private val FOLDER_ID = FolderIdFactory.create()
private val FOLDER_ID_2 = FolderIdFactory.create()
private val THREAD_ROOT = ThreadIdFactory.create()
private val THREAD_ROOT_2 = ThreadIdFactory.create()

private const val SELECTION = "irrelevant"
private val SELECTION_ARGS = arrayOf("irrelevant")
private const val SORT_ORDER = "irrelevant"

class MessageListRepositoryTest {
    private val accountId = AccountIdFactory.create()
    private val accountIdOther = AccountIdFactory.create()
    private val threadId = ThreadIdFactory.create()

    private val messageStore = mock<ListenableMessageStore>()
    private val messageStoreManager = mock<MessageStoreManager> {
        on { getMessageStore(accountId) } doReturn messageStore
    }

    private val messageListRepository: MessageListRepository = DefaultMessageListRepository(messageStoreManager)

    @Before
    fun setUp() {
        startKoin {
            modules(
                module {
                    single { messageListRepository }
                },
            )
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `adding and removing listener`() {
        var messageListChanged = 0
        val listener = MessageListChangedListener {
            messageListChanged++
        }
        messageListRepository.addListener(accountId, listener)

        messageListRepository.notifyMessageListChanged(accountId)

        assertThat(messageListChanged).isEqualTo(1)

        messageListRepository.removeListener(listener)

        messageListRepository.notifyMessageListChanged(accountId)

        assertThat(messageListChanged).isEqualTo(1)
    }

    @Test
    fun `only notify listener when account UUID matches`() {
        var messageListChanged = 0
        val listener = MessageListChangedListener {
            messageListChanged++
        }
        messageListRepository.addListener(accountId, listener)

        messageListRepository.notifyMessageListChanged(accountIdOther)

        assertThat(messageListChanged).isEqualTo(0)
    }

    @Test
    fun `notifyMessageListChanged() without any listeners should not throw`() {
        messageListRepository.notifyMessageListChanged(accountId)
    }

    @Test
    fun `getMessages() should use flag values from the cache`() {
        addMessages(
            MessageData(
                messageId = MESSAGE_ID,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = false,
                isStarred = true,
                isAnswered = false,
                isForwarded = true,
            ),
        )
        MessageListCache.getCache(accountId).apply {
            setFlagForMessages(listOf(MESSAGE_ID), Flag.SEEN, true)
            setValueForThreads(listOf(THREAD_ROOT), Flag.FLAGGED, false)
        }

        val result = messageListRepository.getMessages(accountId, SELECTION, SELECTION_ARGS, SORT_ORDER) { message ->
            MessageData(
                messageId = message.id,
                folderId = message.folderId,
                threadRoot = message.threadRoot,
                isRead = message.isRead,
                isStarred = message.isStarred,
                isAnswered = message.isAnswered,
                isForwarded = message.isForwarded,
            )
        }

        assertThat(result).containsExactly(
            MessageData(
                messageId = MESSAGE_ID,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = true,
                isStarred = false,
                isAnswered = false,
                isForwarded = true,
            ),
        )
    }

    @Test
    fun `getMessages() should skip messages marked as hidden in the cache`() {
        addMessages(
            MessageData(messageId = MESSAGE_ID, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_2, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
        )
        hideMessage(MESSAGE_ID, FOLDER_ID)

        val result = messageListRepository.getMessages(accountId, SELECTION, SELECTION_ARGS, SORT_ORDER) { message ->
            message.id
        }

        assertThat(result).containsExactly(MESSAGE_ID_2)
    }

    @Test
    fun `getMessages() should not skip message when marked as hidden in a different folder`() {
        addMessages(
            MessageData(messageId = MESSAGE_ID, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_2, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
        )
        hideMessage(MESSAGE_ID, FOLDER_ID_2)

        val result = messageListRepository.getMessages(accountId, SELECTION, SELECTION_ARGS, SORT_ORDER) { message ->
            message.id
        }

        assertThat(result).containsExactly(MESSAGE_ID, MESSAGE_ID_2)
    }

    @Test
    fun `getThreadedMessages() should use flag values from the cache`() {
        addThreadedMessages(
            MessageData(
                messageId = MESSAGE_ID,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = false,
                isStarred = true,
                isAnswered = false,
                isForwarded = true,
            ),
        )
        MessageListCache.getCache(accountId).apply {
            setFlagForMessages(listOf(MESSAGE_ID), Flag.SEEN, true)
            setValueForThreads(listOf(THREAD_ROOT), Flag.FLAGGED, false)
        }

        val result = messageListRepository.getThreadedMessages(
            accountId,
            SELECTION,
            SELECTION_ARGS,
            SORT_ORDER,
        ) { message ->
            MessageData(
                messageId = message.id,
                folderId = message.folderId,
                threadRoot = message.threadRoot,
                isRead = message.isRead,
                isStarred = message.isStarred,
                isAnswered = message.isAnswered,
                isForwarded = message.isForwarded,
            )
        }

        assertThat(result).containsExactly(
            MessageData(
                messageId = MESSAGE_ID,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = true,
                isStarred = false,
                isAnswered = false,
                isForwarded = true,
            ),
        )
    }

    @Test
    fun `getThreadedMessages() should skip messages marked as hidden in the cache`() {
        addThreadedMessages(
            MessageData(messageId = MESSAGE_ID, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_2, folderId = FOLDER_ID, threadRoot = THREAD_ROOT_2),
        )
        hideMessage(MESSAGE_ID, FOLDER_ID)

        val result = messageListRepository.getThreadedMessages(
            accountId,
            SELECTION,
            SELECTION_ARGS,
            SORT_ORDER,
        ) { message ->
            message.id
        }

        assertThat(result).containsExactly(MESSAGE_ID_2)
    }

    @Test
    fun `getThreadedMessages() should not skip message when marked as hidden in a different folder`() {
        addThreadedMessages(
            MessageData(messageId = MESSAGE_ID, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_2, folderId = FOLDER_ID, threadRoot = THREAD_ROOT_2),
        )
        hideMessage(MESSAGE_ID, FOLDER_ID_2)

        val result = messageListRepository.getThreadedMessages(
            accountId,
            SELECTION,
            SELECTION_ARGS,
            SORT_ORDER,
        ) { message ->
            message.id
        }

        assertThat(result).containsExactly(MESSAGE_ID, MESSAGE_ID_2)
    }

    @Test
    fun `getThread() should use flag values from the cache`() {
        addMessagesToThread(
            threadId,
            MessageData(
                messageId = MESSAGE_ID,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = false,
                isStarred = true,
                isAnswered = false,
                isForwarded = true,
            ),
            MessageData(
                messageId = MESSAGE_ID_2,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = false,
                isStarred = true,
                isAnswered = true,
                isForwarded = false,
            ),
        )
        MessageListCache.getCache(accountId).apply {
            setFlagForMessages(listOf(MESSAGE_ID), Flag.SEEN, true)
            setValueForThreads(listOf(THREAD_ROOT), Flag.FLAGGED, false)
        }

        val result = messageListRepository.getThread(
            accountId,
            threadId,
            SORT_ORDER,
        ) { message ->
            MessageData(
                messageId = message.id,
                folderId = message.folderId,
                threadRoot = message.threadRoot,
                isRead = message.isRead,
                isStarred = message.isStarred,
                isAnswered = message.isAnswered,
                isForwarded = message.isForwarded,
            )
        }

        assertThat(result).containsExactly(
            MessageData(
                messageId = MESSAGE_ID,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = true,
                isStarred = false,
                isAnswered = false,
                isForwarded = true,
            ),
            MessageData(
                messageId = MESSAGE_ID_2,
                folderId = FOLDER_ID,
                threadRoot = THREAD_ROOT,
                isRead = false,
                isStarred = false,
                isAnswered = true,
                isForwarded = false,
            ),
        )
    }

    @Test
    fun `getThread() should skip messages marked as hidden in the cache`() {
        addMessagesToThread(
            threadId,
            MessageData(messageId = MESSAGE_ID, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_2, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_3, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
        )
        hideMessage(MESSAGE_ID, FOLDER_ID)

        val result = messageListRepository.getThread(accountId, threadId, SORT_ORDER) { message -> message.id }

        assertThat(result).containsExactly(MESSAGE_ID_2, MESSAGE_ID_3)
    }

    @Test
    fun `getThread() should not skip message when marked as hidden in a different folder`() {
        addMessagesToThread(
            threadId,
            MessageData(messageId = MESSAGE_ID, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_2, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
            MessageData(messageId = MESSAGE_ID_3, folderId = FOLDER_ID, threadRoot = THREAD_ROOT),
        )
        hideMessage(MESSAGE_ID, FOLDER_ID_2)

        val result = messageListRepository.getThread(accountId, threadId, SORT_ORDER) { message -> message.id }

        assertThat(result).containsExactly(MESSAGE_ID, MESSAGE_ID_2, MESSAGE_ID_3)
    }

    private fun addMessages(vararg messages: MessageData) {
        messageStore.stub {
            on { getMessages<Any>(eq(SELECTION), eq(SELECTION_ARGS), eq(SORT_ORDER), any()) } doAnswer {
                val mapper: MessageMapper<Any?> = it.getArgument(3)

                runMessageMapper(messages, mapper)
            }
        }
    }

    private fun addThreadedMessages(vararg messages: MessageData) {
        messageStore.stub {
            on { getThreadedMessages<Any>(eq(SELECTION), eq(SELECTION_ARGS), eq(SORT_ORDER), any()) } doAnswer {
                val mapper: MessageMapper<Any?> = it.getArgument(3)

                runMessageMapper(messages, mapper)
            }
        }
    }

    @Suppress("SameParameterValue")
    private fun addMessagesToThread(threadId: ThreadId, vararg messages: MessageData) {
        messageStore.stub {
            on { getThread<Any>(eq(threadId), eq(SORT_ORDER), any()) } doAnswer {
                val mapper: MessageMapper<Any?> = it.getArgument(2)

                runMessageMapper(messages, mapper)
            }
        }
    }

    private fun runMessageMapper(messages: Array<out MessageData>, mapper: MessageMapper<Any?>): List<Any> {
        return messages.mapNotNull { message ->
            mapper.map(
                object : MessageDetailsAccessor {
                    override val id = message.messageId
                    override val messageServerId = "irrelevant"
                    override val folderId = message.folderId
                    override val fromAddresses = emptyList<Address>()
                    override val toAddresses = emptyList<Address>()
                    override val ccAddresses = emptyList<Address>()
                    override val messageDate = 0L
                    override val internalDate = 0L
                    override val subject = "irrelevant"
                    override val preview = PreviewResult.error()
                    override val isRead = message.isRead
                    override val isStarred = message.isStarred
                    override val isAnswered = message.isAnswered
                    override val isForwarded = message.isForwarded
                    override val hasAttachments = false
                    override val threadRoot = message.threadRoot
                    override val threadCount = 0
                },
            )
        }
    }

    @Suppress("SameParameterValue")
    private fun hideMessage(messageId: MessageId, folderId: FolderId) {
        val cache = MessageListCache.getCache(accountId)

        val localFolder = mock<LocalFolder> {
            on { this.folderId } doReturn folderId
        }

        val localMessage = mock<LocalMessage> {
            on { id } doReturn messageId
            on { folder } doReturn localFolder
        }

        cache.hideMessages(listOf(localMessage))
    }
}

private data class MessageData(
    val messageId: MessageId,
    val folderId: FolderId,
    val threadRoot: ThreadId,
    val isRead: Boolean = false,
    val isStarred: Boolean = false,
    val isAnswered: Boolean = false,
    val isForwarded: Boolean = false,
)
