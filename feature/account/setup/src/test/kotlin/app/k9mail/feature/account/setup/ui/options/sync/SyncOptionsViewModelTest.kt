package app.k9mail.feature.account.setup.ui.options.sync

import app.k9mail.core.android.permissions.Permission
import app.k9mail.core.android.permissions.PermissionChecker
import app.k9mail.core.android.permissions.PermissionState
import app.k9mail.core.ui.compose.testing.mvi.assertThatAndEffectTurbineConsumed
import app.k9mail.core.ui.compose.testing.mvi.eventStateTest
import app.k9mail.core.ui.compose.testing.mvi.runMviTest
import app.k9mail.core.ui.compose.testing.mvi.turbinesWithInitialStateCheck
import app.k9mail.feature.account.common.data.InMemoryAccountStateRepository
import app.k9mail.feature.account.common.domain.entity.AccountState
import app.k9mail.feature.account.common.domain.entity.AccountSyncOptions
import app.k9mail.feature.account.setup.domain.entity.EmailCheckFrequency
import app.k9mail.feature.account.setup.domain.entity.EmailDisplayCount
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.Effect
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.Event
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.State
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import net.thunderbird.components.ui.testing.coroutines.MainDispatcherHelper

private class FakePermissionChecker(private val state: PermissionState) : PermissionChecker {
    override fun checkPermission(permission: Permission): PermissionState = state
}

class SyncOptionsViewModelTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val mainDispatcher = MainDispatcherHelper(UnconfinedTestDispatcher())

    @BeforeTest
    fun setUp() {
        mainDispatcher.setUp()
    }

    @AfterTest
    fun tearDown() {
        mainDispatcher.tearDown()
    }

    private val testSubject = SyncOptionsViewModel(
        accountStateRepository = InMemoryAccountStateRepository(),
        permissionChecker = FakePermissionChecker(PermissionState.Granted),
    )

    @Test
    fun `should change state when OnCheckFrequencyChanged event is received`() = runMviTest {
        eventStateTest(
            viewModel = testSubject,
            initialState = State(),
            event = Event.OnCheckFrequencyChanged(EmailCheckFrequency.EVERY_12_HOURS),
            expectedState = State(checkFrequency = EmailCheckFrequency.EVERY_12_HOURS),
        )
    }

    @Test
    fun `should change state when OnMessageDisplayCountChanged event is received`() = runMviTest {
        eventStateTest(
            viewModel = testSubject,
            initialState = State(),
            event = Event.OnMessageDisplayCountChanged(EmailDisplayCount.MESSAGES_1000),
            expectedState = State(messageDisplayCount = EmailDisplayCount.MESSAGES_1000),
        )
    }

    @Test
    fun `should change state when OnShowNotificationChanged event is received`() = runMviTest {
        eventStateTest(
            viewModel = testSubject,
            initialState = State(),
            event = Event.OnShowNotificationChanged(false),
            expectedState = State(showNotification = false),
        )
    }

    @Test
    fun `should enable notifications when OnShowNotificationChanged true is received with permission granted`() =
        runMviTest {
            eventStateTest(
                viewModel = SyncOptionsViewModel(
                    accountStateRepository = InMemoryAccountStateRepository(),
                    permissionChecker = FakePermissionChecker(PermissionState.Granted),
                    initialState = State(showNotification = false),
                ),
                initialState = State(showNotification = false),
                event = Event.OnShowNotificationChanged(true),
                expectedState = State(showNotification = true),
            )
        }

    @Test
    fun `should request notification permission when OnShowNotificationChanged true is received with permission denied`() =
        runMviTest {
            val viewModel = SyncOptionsViewModel(
                accountStateRepository = InMemoryAccountStateRepository(),
                permissionChecker = FakePermissionChecker(PermissionState.Denied),
            )
            val turbines = turbinesWithInitialStateCheck(viewModel, State())

            viewModel.event(Event.OnShowNotificationChanged(true))

            turbines.assertThatAndEffectTurbineConsumed {
                isEqualTo(Effect.RequestNotificationPermission)
            }
        }

    @Test
    fun `should not change state when OnShowNotificationChanged false is received with permission denied`() =
        runMviTest {
            eventStateTest(
                viewModel = SyncOptionsViewModel(
                    accountStateRepository = InMemoryAccountStateRepository(),
                    permissionChecker = FakePermissionChecker(PermissionState.Denied),
                ),
                initialState = State(),
                event = Event.OnShowNotificationChanged(false),
                expectedState = State(showNotification = false),
            )
        }

    @Test
    fun `should enable notifications when NotificationPermissionResult granted event is received`() = runMviTest {
        eventStateTest(
            viewModel = SyncOptionsViewModel(
                accountStateRepository = InMemoryAccountStateRepository(),
                permissionChecker = FakePermissionChecker(PermissionState.Granted),
                initialState = State(showNotification = false),
            ),
            initialState = State(showNotification = false),
            event = Event.NotificationPermissionResult(granted = true),
            expectedState = State(showNotification = true),
        )
    }

    @Test
    fun `should not enable notifications when NotificationPermissionResult denied event is received`() = runMviTest {
        eventStateTest(
            viewModel = testSubject,
            initialState = State(),
            event = Event.NotificationPermissionResult(granted = false),
            expectedState = State(showNotification = false),
        )
    }

    @Test
    fun `should store state and emit NavigateNext effect when OnNextClicked event received and input valid`() =
        runMviTest {
            val accountStateRepository = InMemoryAccountStateRepository()
            val initialState = State(
                checkFrequency = EmailCheckFrequency.EVERY_HOUR,
                messageDisplayCount = EmailDisplayCount.MESSAGES_1000,
                showNotification = true,
            )
            val viewModel = SyncOptionsViewModel(
                accountStateRepository = accountStateRepository,
                permissionChecker = FakePermissionChecker(PermissionState.Granted),
                initialState = initialState,
            )
            val turbines = turbinesWithInitialStateCheck(
                viewModel = viewModel,
                initialState = initialState,
            )

            viewModel.event(Event.OnNextClicked)

            turbines.assertThatAndEffectTurbineConsumed {
                isEqualTo(Effect.NavigateNext)
            }

            assertThat(accountStateRepository.getState()).isEqualTo(
                AccountState(
                    syncOptions = AccountSyncOptions(
                        checkFrequencyInMinutes = 60,
                        messageDisplayCount = 1000,
                        showNotification = true,
                    ),
                ),
            )
        }

    @Test
    fun `should emit NavigateBack effect when OnBackClicked event received`() = runMviTest {
        val viewModel = testSubject
        val turbines = turbinesWithInitialStateCheck(viewModel, State())

        viewModel.event(Event.OnBackClicked)

        assertThat(turbines.awaitEffectItem()).isEqualTo(Effect.NavigateBack)
    }
}
