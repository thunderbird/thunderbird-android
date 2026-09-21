package com.fsck.k9.mailstore.folder

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.fsck.k9.mail.AuthType
import com.fsck.k9.mail.ConnectionSecurity
import com.fsck.k9.mail.ServerSettings
import com.fsck.k9.mailstore.LocalStore
import com.fsck.k9.mailstore.LocalStoreProvider
import com.fsck.k9.mailstore.LockableDatabase
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import net.thunderbird.core.android.account.Identity
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.common.cache.TimeLimitedCache
import net.thunderbird.core.common.exception.MessagingException
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.storage.profile.AvatarDto
import net.thunderbird.feature.account.storage.profile.AvatarTypeDto
import net.thunderbird.feature.account.storage.profile.ProfileDto
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalUuidApi::class, ExperimentalTime::class)
class DefaultOutboxFolderManagerTest {
    private val logger = TestLogger()

    @Test
    fun `getOutboxFolderId should return cached value when available`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val localStoreProvider = createLocalStoreProvider(accountId)
        val expectedFolderId = LegacyFolderIdFactory.of(123L)
        val cache = TimeLimitedCache<AccountId, FolderId>()
        cache.set(accountId, expectedFolderId)
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.getOutboxFolderId(accountId)

        // Assert
        assertThat(result).isEqualTo(expectedFolderId)
    }

    @Test
    fun `getOutboxFolderId should read from DB when not cached and folder exists`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val localStoreProvider = createLocalStoreProvider(accountId)
        val expectedId = 1L
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.getOutboxFolderId(accountId)

        // Assert
        assertThat(result).isEqualTo(LegacyFolderIdFactory.of(expectedId))
    }

    @Test
    fun `getOutboxFolderId should read from DB and refill cache when cached value expired`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val expectedFolderId = 42L
        val localStoreProvider = createLocalStoreProvider(accountId, folderId = expectedFolderId)
        val fakeClock = FakeClock(nowInstant = Clock.System.now())
        val cache = TimeLimitedCache<AccountId, FolderId>(clock = fakeClock)

        // Put a value into the cache and then advance time so it expires
        cache.set(accountId, LegacyFolderIdFactory.of(999L), expiresIn = 1.hours)
        fakeClock.advanceBy(2.hours)

        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.getOutboxFolderId(accountId)

        // Assert: result is read from DB and cache is repopulated
        assertThat(result).isEqualTo(LegacyFolderIdFactory.of(expectedFolderId))
        assertThat(cache.getValue(accountId)).isEqualTo(LegacyFolderIdFactory.of(expectedFolderId))
    }

    @Test
    fun `getOutboxFolderId should create folder when not found`() = runTest {
        // Arrange
        val expectedFolderId = 42L
        val accountId = AccountIdFactory.create()
        val localStoreProvider = createLocalStoreProvider(
            accountId = accountId,
            folderId = expectedFolderId,
            moveToFirst = false,
        )
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.getOutboxFolderId(accountId)

        // Assert
        assertThat(result).isEqualTo(LegacyFolderIdFactory.of(expectedFolderId))
    }

    @Test
    fun `getOutboxFolderId should throw and not cache when the folder could not be created`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val localStoreProvider = createLocalStoreProvider(
            accountId = accountId,
            folderId = -1L,
            moveToFirst = false,
        )
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val testSubject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act & Assert
        assertFailure {
            testSubject.getOutboxFolderId(accountId)
        }.isInstanceOf<MessagingException>()
        assertThat(cache[accountId]).isNull()
    }

    @Test
    fun `createOutboxFolder should return Failure when LocalStore creates no row`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val localStoreProvider = createLocalStoreProvider(
            accountId = accountId,
            folderId = -1L,
            moveToFirst = false,
        )
        val testSubject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = TimeLimitedCache(),
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = testSubject.createOutboxFolder(accountId)

        // Assert
        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun `createOutboxFolder should return Success when LocalStore creates folder`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val expectedFolderId = 99L
        val localStore = mock<LocalStore> {
            on { createLocalFolder(any(), any(), any(), any()) } doReturn expectedFolderId
        }
        val localStoreProvider = mock<LocalStoreProvider> {
            on { getInstance(accountId) } doReturn localStore
        }
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val outcome = subject.createOutboxFolder(accountId)

        // Assert
        assertThat(outcome.isSuccess).isTrue()
        val data = (outcome as Outcome.Success).data
        assertThat(data).isEqualTo(LegacyFolderIdFactory.of(expectedFolderId))
    }

    @Test
    fun `createOutboxFolder should return Failure when LocalStore throws`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val localStore = mock<LocalStore> {
            on { createLocalFolder(any(), any(), any(), any()) } doAnswer { throw MessagingException("boom") }
        }
        val localStoreProvider = mock<LocalStoreProvider> {
            on { getInstance(accountId) } doReturn localStore
        }
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val outcome = subject.createOutboxFolder(accountId)

        // Assert
        assertThat(outcome.isFailure).isTrue()
    }

    @Test
    fun `hasPendingMessages should return true when DB count is greater than zero`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val expectedCount = 123
        val localStoreProvider = createLocalStoreProvider(accountId = accountId, count = expectedCount)
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.hasPendingMessages(accountId)

        // Assert
        assertThat(result).isTrue()
    }

    @Test
    fun `hasPendingMessages should return false when DB count is zero`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val expectedCount = 0
        val localStoreProvider = createLocalStoreProvider(accountId = accountId, count = expectedCount)
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.hasPendingMessages(accountId)

        // Assert
        assertThat(result).isFalse()
    }

    @Test
    fun `hasPendingMessages should return false when DB throws MessagingException`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val localStoreProvider = createLocalStoreProvider(
            accountId = accountId,
            messagingException = MessagingException("db-fail"),
        )
        val cache = TimeLimitedCache<AccountId, FolderId>()
        val subject = DefaultOutboxFolderManager(
            logger = logger,
            localStoreProvider = localStoreProvider,
            outboxFolderIdCache = cache,
            ioDispatcher = Dispatchers.Unconfined,
        )

        // Act
        val result = subject.hasPendingMessages(accountId)

        // Assert
        assertThat(result).isFalse()
    }

    private fun createLocalStoreProvider(
        accountId: AccountId,
        folderId: Long? = 1L,
        count: Int? = null,
        moveToFirst: Boolean = folderId != null || count != null,
        messagingException: MessagingException? = null,
    ): LocalStoreProvider {
        val cursor = mock<Cursor> {
            on { moveToFirst() } doReturn moveToFirst
            folderId?.let { on { getLong(0) } doReturn it }
            count?.let { on { getInt(0) } doReturn it }
        }
        val db = mock<SQLiteDatabase> {
            if (messagingException == null) {
                on { rawQuery(any(), any()) } doReturn cursor
            } else {
                on { rawQuery(any(), any()) } doAnswer { throw messagingException }
            }
        }
        val lockableDb = mock<LockableDatabase> {
            on { execute(any(), any<LockableDatabase.DbCallback<Any>>()) } doAnswer { invocation ->
                val callback = invocation.getArgument<LockableDatabase.DbCallback<Any>>(1)
                callback.doDbWork(db)
            }
        }
        val localStore = mock<LocalStore> {
            on { database } doReturn lockableDb
            folderId?.let { folderId ->
                on {
                    createLocalFolder(any(), any(), any(), any())
                } doReturn folderId
            }
        }
        val localStoreProvider = mock<LocalStoreProvider> {
            on { getInstance(accountId) } doReturn localStore
        }
        return localStoreProvider
    }
}

@OptIn(ExperimentalTime::class)
private class FakeClock(var nowInstant: Instant) : Clock {
    override fun now(): Instant = nowInstant
    fun advanceBy(duration: Duration) {
        nowInstant += duration
    }
}
