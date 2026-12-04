package com.fsck.k9.ui.settings.account

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.net.toUri
import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import com.fsck.k9.FakeLegacyAccount
import com.fsck.k9.K9RobolectricTest
import com.fsck.k9.notification.K9NotificationResourceProvider
import com.fsck.k9.notification.NotificationChannelManager
import com.fsck.k9.notification.NotificationConfigurationConverter
import com.fsck.k9.notification.NotificationLightDecoder
import com.fsck.k9.notification.NotificationSettingsUpdater
import com.fsck.k9.notification.NotificationVibrationDecoder
import java.util.ArrayDeque
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.TestScope
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.notification.NotificationSettings
import org.junit.Test
import org.mockito.kotlin.mock
import org.robolectric.RuntimeEnvironment

class AccountSettingsDataStoreNotificationChannelTest : K9RobolectricTest() {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    private val account = FakeLegacyAccount.create().copy(
        notificationSettings = NotificationSettings(isRingEnabled = true, ringtone = OLD_RINGTONE),
    )
    private val accountManager = FakeLegacyAccountManager(listOf(account))

    private val notificationChannelManager = NotificationChannelManager(
        accountManager = accountManager,
        backgroundExecutor = { it.run() },
        notificationManager = notificationManager,
        resourceProvider = K9NotificationResourceProvider(context),
        notificationLightDecoder = NotificationLightDecoder(),
        logger = TestLogger(),
        // Never advanced, so channels are only updated when the test asks for it
        coroutineScope = TestScope(),
    )

    private val testSubject = AccountSettingsDataStore(
        accountManager = accountManager,
        executorService = DirectExecutorService(),
        account = account,
        jobManager = mock(),
        notificationChannelManager = notificationChannelManager,
        notificationController = mock(),
        messagingController = mock(),
        logger = TestLogger(),
    )

    @Test
    fun `changing the ringtone with a missing messages channel should create the channel with the new ringtone`() {
        // Arrange
        assertThat(notificationManager.getNotificationChannel(messagesChannelId(version = 0))).isNull()

        // Act
        testSubject.putString("account_ringtone", NEW_RINGTONE)

        // Assert
        val storedAccount = accountManager.findById(account.id)
        assertThat(storedAccount).isNotNull().all {
            prop(LegacyAccount::messagesNotificationChannelVersion).isEqualTo(0)
            prop("ringtone") { it.notificationSettings.ringtone }.isEqualTo(NEW_RINGTONE)
        }
        assertThat(notificationManager.getNotificationChannel(messagesChannelId(version = 0)))
            .isNotNull()
            .prop("sound") { it.sound }
            .isEqualTo(NEW_RINGTONE.toUri())
    }

    @Test
    fun `changing the ringtone should recreate the messages channel with the new ringtone`() {
        // Arrange
        notificationChannelManager.updateChannels()

        // Act
        testSubject.putString("account_ringtone", NEW_RINGTONE)

        // Assert
        val storedAccount = accountManager.findById(account.id)
        assertThat(storedAccount).isNotNull().all {
            prop(LegacyAccount::messagesNotificationChannelVersion).isEqualTo(1)
            prop("ringtone") { it.notificationSettings.ringtone }.isEqualTo(NEW_RINGTONE)
        }
        assertThat(notificationManager.getNotificationChannel(messagesChannelId(version = 1)))
            .isNotNull()
            .prop("sound") { it.sound }
            .isEqualTo(NEW_RINGTONE.toUri())
        assertThat(notificationManager.getNotificationChannel(messagesChannelId(version = 0))).isNull()
    }

    @Test
    fun `resuming settings should not restore the stored ringtone over a changed channel sound`() {
        // Arrange
        notificationChannelManager.updateChannels()
        val channel = notificationManager.getNotificationChannel(messagesChannelId(version = 0))!!
        channel.setSound(NEW_RINGTONE.toUri(), Notification.AUDIO_ATTRIBUTES_DEFAULT)
        notificationManager.createNotificationChannel(channel)

        val notificationSettingsUpdater = NotificationSettingsUpdater(
            notificationChannelManager = notificationChannelManager,
            notificationConfigurationConverter = NotificationConfigurationConverter(
                notificationLightDecoder = NotificationLightDecoder(),
                notificationVibrationDecoder = NotificationVibrationDecoder(),
            ),
            accountManager = accountManager,
        )
        val channelSettings = notificationSettingsUpdater.updateNotificationSettings(account)
        assertThat(channelSettings).isNotNull()
            .prop(NotificationSettings::ringtone)
            .isEqualTo(NEW_RINGTONE)
        val channelRingtone = checkNotNull(channelSettings?.ringtone)

        // Act
        // AccountSettingsFragment persists the ringtone returned from the system channel on resume.
        testSubject.putString("account_ringtone", channelRingtone)

        // Assert
        assertThat(accountManager.findById(account.id)).isNotNull()
            .prop("ringtone") { it.notificationSettings.ringtone }
            .isEqualTo(NEW_RINGTONE)
    }

    @Test
    fun `saving another setting after recreating the channel should keep the new channel version`() {
        // Arrange
        notificationChannelManager.updateChannels()
        testSubject.putString("account_ringtone", NEW_RINGTONE)

        // Act
        testSubject.putBoolean("always_show_cc_bcc", true)

        // Assert
        val storedAccount = accountManager.findById(account.id)
        assertThat(storedAccount).isNotNull().all {
            prop(LegacyAccount::messagesNotificationChannelVersion).isEqualTo(1)
            prop(LegacyAccount::isAlwaysShowCcBcc).isTrue()
        }
    }

    @Test
    fun `refreshing account should show latest values and preserve pending edits`() {
        // Arrange
        val executorService = QueuedExecutorService()
        val dataStore = AccountSettingsDataStore(
            accountManager = accountManager,
            executorService = executorService,
            account = account,
            jobManager = mock(),
            notificationChannelManager = notificationChannelManager,
            notificationController = mock(),
            messagingController = mock(),
            logger = TestLogger(),
        )
        dataStore.putBoolean("always_show_cc_bcc", true)
        accountManager.updateSync(account.id) {
            it.copy(name = UPDATED_ACCOUNT_NAME, messagesNotificationChannelVersion = 4)
        }

        // Act
        dataStore.refreshAccount(accountManager.findById(account.id)!!)

        // Assert
        assertThat(dataStore.getString("account_description", null)).isEqualTo(UPDATED_ACCOUNT_NAME)
        assertThat(dataStore.getBoolean("always_show_cc_bcc", false)).isTrue()

        executorService.runAll()
        assertThat(accountManager.findById(account.id)).isNotNull().all {
            prop(LegacyAccount::name).isEqualTo(UPDATED_ACCOUNT_NAME)
            prop(LegacyAccount::messagesNotificationChannelVersion).isEqualTo(4)
            prop(LegacyAccount::isAlwaysShowCcBcc).isTrue()
        }
    }

    @Test
    fun `creating the messages channel with ringing disabled should create a channel without sound`() {
        // Arrange
        accountManager.updateSync(account.id) {
            it.copy(notificationSettings = it.notificationSettings.copy(isRingEnabled = false))
        }

        // Act
        notificationChannelManager.updateChannels()

        // Assert
        assertThat(notificationManager.getNotificationChannel(messagesChannelId(version = 0)))
            .isNotNull()
            .prop("sound") { it.sound }
            .isNull()
    }

    private fun messagesChannelId(version: Int): String {
        val suffix = if (version == 0) "" else "_$version"
        return "messages_channel_${account.id}$suffix"
    }

    private companion object {
        const val OLD_RINGTONE = "content://settings/system/notification_sound"
        const val NEW_RINGTONE = "content://media/internal/audio/media/42"
        const val UPDATED_ACCOUNT_NAME = "Updated account"
    }
}

private class QueuedExecutorService : AbstractExecutorService() {
    private val tasks = ArrayDeque<Runnable>()
    private var isShutdown = false

    override fun execute(command: Runnable) {
        tasks.addLast(command)
    }

    fun runAll() {
        while (tasks.isNotEmpty()) {
            tasks.removeFirst().run()
        }
    }

    override fun shutdown() {
        isShutdown = true
    }

    override fun shutdownNow(): List<Runnable> = buildList {
        while (tasks.isNotEmpty()) add(tasks.removeFirst())
        shutdown()
    }

    override fun isShutdown(): Boolean = isShutdown

    override fun isTerminated(): Boolean = isShutdown && tasks.isEmpty()

    override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = isTerminated
}
