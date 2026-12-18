package com.fsck.k9.ui.settings

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.fsck.k9.FakeLegacyAccount
import com.fsck.k9.ui.settings.SettingsContract.AccountItem
import com.fsck.k9.ui.settings.SettingsContract.Effect
import com.fsck.k9.ui.settings.SettingsContract.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.core.common.provider.BrandNameProvider
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.funding.api.FundingManager
import net.thunderbird.feature.funding.api.FundingType
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val account1 = createAccount(
        uuid = "11111111-1111-4111-8111-111111111111",
        name = "Personal",
        email = "personal@example.org",
    )
    private val account2 = createAccount(
        uuid = "22222222-2222-4222-8222-222222222222",
        name = "Work",
        email = "work@example.org",
    )
    private val account3 = createAccount(
        uuid = "33333333-3333-4333-8333-333333333333",
        name = null,
        email = "minimal@example.org",
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads accounts, funding type, and brand name`() = runTest(testDispatcher) {
        val accountManager = FakeLegacyAccountManager(listOf(account1, account2, account3))
        val testSubject = createViewModel(
            accountManager = accountManager,
            fundingType = FundingType.GOOGLE_PLAY,
            brandName = "Thunderbird",
        )

        advanceUntilIdle()

        val state = testSubject.state.value
        assertThat(state.fundingType).isEqualTo(FundingType.GOOGLE_PLAY)
        assertThat(state.brandName).isEqualTo("Thunderbird")
        assertThat(state.accounts).containsExactly(
            AccountItem(id = account1.id, name = "Personal", email = "personal@example.org"),
            AccountItem(id = account2.id, name = "Work", email = "work@example.org"),
            AccountItem(id = account3.id, name = null, email = "minimal@example.org"),
        )
    }

    @Test
    fun `empty accounts emits LaunchOnboarding effect`() = runTest(testDispatcher) {
        val accountManager = FakeLegacyAccountManager(emptyList())
        val testSubject = createViewModel(accountManager = accountManager)

        testSubject.effect.test {
            advanceUntilIdle()

            assertThat(awaitItem()).isEqualTo(Effect.LaunchOnboarding)
        }
    }

    @Test
    fun `navigation events emit corresponding effects`() = runTest(testDispatcher) {
        val accountManager = FakeLegacyAccountManager(listOf(account1))
        val testSubject = createViewModel(accountManager = accountManager)
        advanceUntilIdle()

        testSubject.effect.test {
            testSubject.event(Event.OnGeneralSettingsClick)
            assertThat(awaitItem()).isEqualTo(Effect.NavigateToGeneralSettings)

            testSubject.event(Event.OnAccountClick(account1.id))
            assertThat(awaitItem()).isEqualTo(Effect.NavigateToAccountSettings(account1.id))

            testSubject.event(Event.OnAddAccountClick)
            assertThat(awaitItem()).isEqualTo(Effect.NavigateToAddAccount)

            testSubject.event(Event.OnExportSettingsClick)
            assertThat(awaitItem()).isEqualTo(Effect.NavigateToExportSettings)

            testSubject.event(Event.OnImportSettingsClick)
            assertThat(awaitItem()).isEqualTo(Effect.NavigateToImportSettings)

            testSubject.event(Event.OnAboutClick)
            assertThat(awaitItem()).isEqualTo(Effect.NavigateToAbout)

            testSubject.event(Event.OnGetHelpClick)
            assertThat(awaitItem()).isEqualTo(Effect.OpenHelpUrl)
        }
    }

    @Test
    fun `OnSupportClick emits NavigateToFunding for GOOGLE_PLAY`() = runTest(testDispatcher) {
        val testSubject = createViewModel(
            accountManager = FakeLegacyAccountManager(listOf(account1)),
            fundingType = FundingType.GOOGLE_PLAY,
        )
        advanceUntilIdle()

        testSubject.effect.test {
            testSubject.event(Event.OnSupportClick)

            assertThat(awaitItem()).isEqualTo(Effect.NavigateToFunding)
        }
    }

    @Test
    fun `OnSupportClick emits OpenFundingUrl for LINK`() = runTest(testDispatcher) {
        val testSubject = createViewModel(
            accountManager = FakeLegacyAccountManager(listOf(account1)),
            fundingType = FundingType.LINK,
        )
        advanceUntilIdle()

        testSubject.effect.test {
            testSubject.event(Event.OnSupportClick)

            assertThat(awaitItem()).isEqualTo(Effect.OpenFundingUrl)
        }
    }

    @Test
    fun `OnSupportClick emits no effect for NO_FUNDING`() = runTest(testDispatcher) {
        val testSubject = createViewModel(
            accountManager = FakeLegacyAccountManager(listOf(account1)),
            fundingType = FundingType.NO_FUNDING,
        )
        advanceUntilIdle()

        testSubject.effect.test {
            testSubject.event(Event.OnSupportClick)
            advanceUntilIdle()

            expectNoEvents()
        }
    }

    @Test
    fun `OnAccountMove reorders accounts in account manager and updates state`() = runTest(testDispatcher) {
        val accountManager = FakeLegacyAccountManager(listOf(account1, account2, account3))
        val testSubject = createViewModel(accountManager = accountManager)
        advanceUntilIdle()

        testSubject.event(Event.OnAccountMove(accountId = account1.id, newPosition = 2))
        advanceUntilIdle()

        assertThat(accountManager.findAll().map { it.id }).containsExactly(
            account2.id,
            account3.id,
            account1.id,
        )
        assertThat(testSubject.state.value.accounts.map { it.id }).containsExactly(
            account2.id,
            account3.id,
            account1.id,
        )
    }

    private fun createViewModel(
        accountManager: FakeLegacyAccountManager,
        fundingType: FundingType = FundingType.NO_FUNDING,
        brandName: String = "Thunderbird",
    ): SettingsViewModel {
        return SettingsViewModel(
            accountManager = accountManager,
            fundingManager = FakeFundingManager(fundingType),
            brandNameProvider = FakeBrandNameProvider(brandName),
            ioDispatcher = testDispatcher,
        )
    }

    private fun createAccount(
        uuid: String,
        name: String?,
        email: String,
    ): LegacyAccount {
        return FakeLegacyAccount.create(
            id = AccountIdFactory.of(uuid),
            name = name ?: "",
            email = email,
        ).copy(name = name)
    }

    private class FakeFundingManager(
        private val fundingType: FundingType,
    ) : FundingManager {
        override fun getFundingType(): FundingType = fundingType
        override fun addFundingReminder(onOpenFunding: () -> Unit) = Unit
    }

    private class FakeBrandNameProvider(
        override val brandName: String,
    ) : BrandNameProvider
}
