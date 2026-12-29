package net.thunderbird.app.common.feature.mail.message.data.repository

import app.k9mail.legacy.mailstore.ListenableMessageStore
import app.k9mail.legacy.mailstore.MessageStore
import app.k9mail.legacy.mailstore.MessageStoreFactory
import app.k9mail.legacy.mailstore.MessageStoreManager
import assertk.assertThat
import assertk.assertions.isEqualTo
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.thunderbird.app.common.feature.mail.FakeData
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.message.MessageAddress
import net.thunderbird.feature.mail.message.domain.ContactedRecipientCriteria
import net.thunderbird.feature.mail.message.domain.ContactedRecipientError

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultContactedRecipientRepositoryTest {
    private val account1 = FakeData.legacyAccount.copy(id = AccountIdFactory.create())
    private val account2 = FakeData.legacyAccount.copy(id = AccountIdFactory.create())
    private var isStorageBroken = false
    private val testSubject = DefaultContactedRecipientRepository(
        logger = TestLogger(),
        messageStoreManager = MessageStoreManager(
            messageStoreFactory = object : MessageStoreFactory {
                override fun create(accountId: AccountId) =
                    ListenableMessageStore(createFakeMessageStore(), UnconfinedTestDispatcher())
            },
        ),
        accountManager = FakeLegacyAccountManager(listOf(account1, account2)),
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `find by address and name, most recently contacted first`() = runTest {
        testSubject.create(account1.id, listOf(ALICE, BOB))
        testSubject.create(account1.id, listOf(CAROL))
        testSubject.create(account1.id, listOf(BOB))

        assertThat(find("DOMAIN")).isEqualTo(Outcome.success(listOf(BOB, CAROL, ALICE)))
        assertThat(find("smith")).isEqualTo(Outcome.success(listOf(CAROL)))
    }

    @Test
    fun `find recent recipients of all accounts before older ones`() = runTest {
        testSubject.create(account1.id, listOf(ALICE))
        testSubject.create(account1.id, listOf(CAROL))
        testSubject.create(account2.id, listOf(BOB))

        assertThat(find("domain")).isEqualTo(Outcome.success(listOf(CAROL, BOB, ALICE)))
    }

    @Test
    fun `merge duplicates of all accounts and keep the name`() = runTest {
        testSubject.create(account1.id, listOf(createRecipient("Carol@domain.example")))
        testSubject.create(account2.id, listOf(CAROL))
        testSubject.create(account2.id, listOf(createRecipient("carol@domain.example")))

        assertThat(find("carol")).isEqualTo(Outcome.success(listOf(CAROL)))
    }

    @Test
    fun `don't remember a name that looks like an email address`() = runTest {
        testSubject.create(account1.id, listOf(MessageAddress("eve@domain.example", "boss@company.example")))

        assertThat(find("eve")).isEqualTo(Outcome.success(listOf(createRecipient("eve@domain.example"))))
    }

    @Test
    fun `delete only the given address in all accounts`() = runTest {
        testSubject.create(account1.id, listOf(ALICE, BOB))
        testSubject.create(account2.id, listOf(ALICE))

        testSubject.delete(createRecipient("Alice@domain.example"))

        assertThat(find("domain")).isEqualTo(Outcome.success(listOf(BOB)))
    }

    @Test
    fun `return an error when the storage is not available`() = runTest {
        isStorageBroken = true
        val error = Outcome.failure(ContactedRecipientError.StorageUnavailable)

        assertThat(testSubject.create(account1.id, listOf(ALICE))).isEqualTo(error)
        assertThat(find("alice")).isEqualTo(error)
        assertThat(testSubject.delete(ALICE)).isEqualTo(error)
    }

    private suspend fun find(query: String) = testSubject.findAllByCriteria(ContactedRecipientCriteria(query))

    private fun createFakeMessageStore(): MessageStore {
        var value: String? = null
        return Proxy.newProxyInstance(
            MessageStore::class.java.classLoader,
            arrayOf(MessageStore::class.java),
        ) { _, method, arguments ->
            check(!isStorageBroken) { "Storage is broken" }
            when (method.name) {
                "getExtraString" -> value

                "setExtraString" -> {
                    value = arguments[1] as String
                    null
                }

                else -> error("Unexpected call: ${method.name}")
            }
        } as MessageStore
    }

    private companion object {
        val ALICE = createRecipient("alice@domain.example")
        val BOB = createRecipient("bob@domain.example")
        val CAROL = MessageAddress("carol@domain.example", "Carol Smith")

        fun createRecipient(address: String) = MessageAddress(value = address, label = address)
    }
}
