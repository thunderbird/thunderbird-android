package net.thunderbird.feature.funding.googleplay.ui.reminder

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import net.thunderbird.components.ui.testing.coroutines.MainDispatcherHelper
import net.thunderbird.core.android.common.activity.ActivityProvider
import net.thunderbird.core.testing.TestClock
import net.thunderbird.feature.funding.api.FundingSettings
import net.thunderbird.feature.funding.common.R
import net.thunderbird.feature.funding.common.api.FundingReminderContract
import net.thunderbird.feature.funding.common.api.FundingReminderContract.Dialog
import net.thunderbird.feature.funding.common.api.FundingReminderDialogState
import net.thunderbird.feature.funding.common.ui.reminder.FundingReminder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class FundingReminderTest {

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

    @Test
    fun `should set reference timestamp when not set`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP_UNSET)
        val fragmentObserver = FakeFragmentLifecycleObserver()
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            scope = CoroutineScope(mainDispatcher.testDispatcher),
            clock = TestClock(Instant.fromEpochMilliseconds(REMINDER_REFERENCE_TIMESTAMP)),
        )

        testSubject.registerReminder { }

        assertThat(settings.getReminderReferenceTimestamp()).isEqualTo(REMINDER_REFERENCE_TIMESTAMP)
        assertThat(fragmentObserver.isRegistered).isFalse()
    }

    @Test
    fun `should not set reference timestamp when already set`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP)
        val fragmentObserver = FakeFragmentLifecycleObserver()
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            scope = CoroutineScope(mainDispatcher.testDispatcher),
            clock = TestClock(Instant.fromEpochMilliseconds(REMINDER_REFERENCE_TIMESTAMP)),
        )

        testSubject.registerReminder { }

        assertThat(settings.getReminderReferenceTimestamp()).isEqualTo(REMINDER_REFERENCE_TIMESTAMP)
        assertThat(fragmentObserver.isRegistered).isFalse()
    }

    @Test
    fun `should not register reminder when reminder was shown`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP,
            fundingReminderCount = REMINDER_COUNTER_MAX,
        )
        val fragmentObserver = FakeFragmentLifecycleObserver()
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        testSubject.registerReminder { }

        assertThat(fragmentObserver.isRegistered).isFalse()
    }

    /**
     * An incremented counter should be enough to prevent the reminder from displaying,
     * if the max number of reminders have already been shown
     */
    @Test
    fun `should not register reminder when previously incremented`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP_UNSET,
            fundingReminderCount = REMINDER_COUNTER_MAX,
        )
        val currentTime = REMINDER_REFERENCE_TIMESTAMP + FUNDING_REMINDER_DELAY_MILLIS
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> dialogShown = true },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        testSubject.registerReminder { }

        assertThat(dialogShown).isFalse()
        assertThat(fragmentObserver.isRegistered).isFalse()
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(LAST_REMINDER_SHOWN_UNSET)
        assertThat(REMINDER_COUNTER_MAX).isEqualTo(settings.getReminderShownCount())
    }

    @Test
    fun `should register reminder when reminder was not shown and conditions met`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP_UNSET,
        )
        val currentTime = REMINDER_REFERENCE_TIMESTAMP + FUNDING_REMINDER_DELAY_MILLIS
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        var dialogState: FundingReminderDialogState? = null
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, state ->
                dialogShown = true
                dialogState = state
            },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        // Should not be set until after register reminder called
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_UNSET)

        // Test the reminder functionality
        testSubject.registerReminder { }

        assertThat(dialogShown).isEqualTo(true)
        assertThat(dialogState).isEqualTo(FundingReminderDialogState(headerRes = null, bodyRes = null))
        assertThat(fragmentObserver.isRegistered).isTrue()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_FIRST_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(currentTime)
    }

    @Test
    fun `second reminder does not show if first has no set timestamp`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP_UNSET,
            fundingReminderCount = REMINDER_COUNTER_FIRST_SHOWN, // Prevent first reminder from showing
        )
        val currentTime = REMINDER_REFERENCE_TIMESTAMP + FUNDING_REMINDER_DELAY_MILLIS
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> dialogShown = true },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        // Test the reminder functionality
        testSubject.registerReminder { }

        assertThat(dialogShown).isEqualTo(false)
        assertThat(fragmentObserver.isRegistered).isFalse()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_FIRST_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(REMINDER_SHOWN_TIMESTAMP_UNSET)
    }

    @Test
    fun `second reminder does not show if no reminders have been shown yet`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        // Only the first reminder could show with these settings
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP_UNSET,
            fundingReminderCount = REMINDER_COUNTER_UNSET,
        )
        val currentTime = REMINDER_REFERENCE_TIMESTAMP + FUNDING_REMINDER_DELAY_MILLIS
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> dialogShown = true },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        // Test the reminder functionality
        testSubject.registerReminder { }

        // Assert that only one donation reminder has displayed, the first one
        assertThat(dialogShown).isEqualTo(true)
        assertThat(fragmentObserver.isRegistered).isTrue()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_FIRST_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(currentTime)
    }

    @Test
    fun `second reminder shows and increments timestamp and counter after first and after set time`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP,
            fundingReminderCount = REMINDER_COUNTER_FIRST_SHOWN,
        )
        val currentTime = REMINDER_SHOWN_TIMESTAMP + (FUNDING_REMINDER_DELAY_MILLIS * 2)
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        var dialogState: FundingReminderDialogState? = null
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, state ->
                dialogShown = true
                dialogState = state
            },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        // Test the reminder functionality
        testSubject.registerReminder { }

        assertThat(dialogShown).isEqualTo(true)
        assertThat(dialogState).isEqualTo(FundingReminderDialogState(headerRes = null, bodyRes = null))
        assertThat(fragmentObserver.isRegistered).isTrue()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_SECOND_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(currentTime)
    }

    @Test
    fun `third reminder shows and increments timestamp and counter after second and after set time`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP,
            fundingReminderCount = REMINDER_COUNTER_SECOND_SHOWN,
        )
        val currentTime = REMINDER_SHOWN_TIMESTAMP + (FUNDING_REMINDER_DELAY_MILLIS * 3)
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        var dialogState: FundingReminderDialogState? = null
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, state ->
                dialogShown = true
                dialogState = state
            },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        // Test the reminder functionality
        testSubject.registerReminder { }

        assertThat(dialogShown).isEqualTo(true)
        assertThat(dialogState).isEqualTo(
            FundingReminderDialogState(
                headerRes = R.string.funding_reminder_eoy_title,
                bodyRes = R.string.funding_reminder_eoy_content,
            ),
        )
        assertThat(fragmentObserver.isRegistered).isTrue()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_THIRD_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(currentTime)
    }

    @Test
    fun `fourth reminder is not shown shows and increments timestamp and counter after second and after set time`() {
        val activity = createTestActivity()
        val activityProvider = FakeActivityProvider(activity)
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP,
            fundingReminderCount = REMINDER_COUNTER_THIRD_SHOWN,
        )
        val currentTime = REMINDER_SHOWN_TIMESTAMP + (FUNDING_REMINDER_DELAY_MILLIS * 4)
        val fragmentObserver = FakeFragmentLifecycleObserver()
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        // Test the reminder functionality
        testSubject.registerReminder { }

        assertThat(fragmentObserver.isRegistered).isFalse()
    }

    @Test
    fun `given first reminder is not due when registering then reminder stays hidden and settings are unchanged`() {
        val activityProvider = FakeActivityProvider(createTestActivity())
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP_UNSET,
            fundingReminderCount = REMINDER_COUNTER_UNSET,
        )
        val currentTime = REMINDER_REFERENCE_TIMESTAMP + FUNDING_REMINDER_DELAY_MILLIS - 1
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> dialogShown = true },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        testSubject.registerReminder { }

        assertThat(dialogShown).isFalse()
        assertThat(fragmentObserver.isRegistered).isFalse()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_UNSET)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(REMINDER_SHOWN_TIMESTAMP_UNSET)
    }

    @Test
    fun `given second reminder is not due when registering then reminder stays hidden and settings are unchanged`() {
        val activityProvider = FakeActivityProvider(createTestActivity())
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP,
            fundingReminderCount = REMINDER_COUNTER_FIRST_SHOWN,
        )
        val currentTime = REMINDER_SHOWN_TIMESTAMP + (FUNDING_REMINDER_DELAY_MILLIS * 2) - 1
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> dialogShown = true },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        testSubject.registerReminder { }

        assertThat(dialogShown).isFalse()
        assertThat(fragmentObserver.isRegistered).isFalse()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_FIRST_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(REMINDER_SHOWN_TIMESTAMP)
    }

    @Test
    fun `given third reminder is not due when registering then reminder stays hidden and settings are unchanged`() {
        val activityProvider = FakeActivityProvider(createTestActivity())
        val settings = FakeFundingSettings(
            reminderReferenceTimestamp = REMINDER_REFERENCE_TIMESTAMP,
            reminderShownTimestamp = REMINDER_SHOWN_TIMESTAMP,
            fundingReminderCount = REMINDER_COUNTER_SECOND_SHOWN,
        )
        val currentTime = REMINDER_SHOWN_TIMESTAMP + (FUNDING_REMINDER_DELAY_MILLIS * 3) - 1
        val fragmentObserver = FakeFragmentLifecycleObserver()
        var dialogShown = false
        val testSubject = createTestSubject(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = { _, _ -> dialogShown = true },
            clock = TestClock(Instant.fromEpochMilliseconds(currentTime)),
            scope = CoroutineScope(mainDispatcher.testDispatcher),
        )

        testSubject.registerReminder { }

        assertThat(dialogShown).isFalse()
        assertThat(fragmentObserver.isRegistered).isFalse()
        assertThat(settings.getReminderShownCount()).isEqualTo(REMINDER_COUNTER_SECOND_SHOWN)
        assertThat(settings.getReminderShownTimestamp()).isEqualTo(REMINDER_SHOWN_TIMESTAMP)
    }

    private fun createTestSubject(
        activityProvider: ActivityProvider,
        settings: FundingSettings,
        fragmentObserver: FundingReminderContract.FragmentLifecycleObserver,
        dialog: Dialog = Dialog { fragmentManager, fundingDialogState -> },
        clock: TestClock = TestClock(Instant.fromEpochMilliseconds(0)),
        scope: CoroutineScope,
    ): FundingReminder {
        return FundingReminder(
            activityProvider = activityProvider,
            settings = settings,
            fragmentObserver = fragmentObserver,
            dialog = dialog,
            clock = clock,
            scope = scope,
        )
    }

    private fun createTestActivity(
        packageManager: PackageManager = createPackageManager(),
        testLifecycleOwner: LifecycleOwner = TestLifecycleOwner(),
    ): AppCompatActivity {
        val activity = mock<AppCompatActivity>()
        whenever(activity.supportFragmentManager).thenReturn(mock())
        whenever(activity.packageManager).thenReturn(packageManager)
        whenever(activity.packageName).thenReturn(PACKAGE_NAME)
        whenever(activity.lifecycle).thenReturn(testLifecycleOwner.lifecycle)
        return activity
    }

    private fun createPackageManager(): PackageManager {
        val packageManager = mock<PackageManager>()
        whenever(packageManager.getPackageInfo(PACKAGE_NAME, 0)).thenReturn(PackageInfo())
        return packageManager
    }

    private companion object {
        const val PACKAGE_NAME = "test.package.name"

        const val INSTALL_TIME = 1000L
        const val REMINDER_REFERENCE_TIMESTAMP_UNSET = 0L
        const val REMINDER_REFERENCE_TIMESTAMP = 1000L
        const val REMINDER_SHOWN_TIMESTAMP_UNSET = 0L
        const val REMINDER_SHOWN_TIMESTAMP = 1111L

        const val LAST_REMINDER_SHOWN_UNSET = 0L

        const val REMINDER_COUNTER_UNSET = 0
        const val REMINDER_COUNTER_FIRST_SHOWN = 1
        const val REMINDER_COUNTER_SECOND_SHOWN = 2
        const val REMINDER_COUNTER_THIRD_SHOWN = 3
        const val REMINDER_COUNTER_MAX = REMINDER_COUNTER_THIRD_SHOWN

        const val FUNDING_REMINDER_DELAY_MILLIS = 3 * 24 * 60 * 60 * 1000L
    }
}
