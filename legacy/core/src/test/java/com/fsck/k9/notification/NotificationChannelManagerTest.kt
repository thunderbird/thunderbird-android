package com.fsck.k9.notification

import android.app.NotificationManager
import android.content.Context
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.prop
import com.fsck.k9.FakeLegacyAccount
import com.fsck.k9.K9RobolectricTest
import kotlinx.coroutines.test.TestScope
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class NotificationChannelManagerTest : K9RobolectricTest() {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    @Test
    fun `channel group should be named after the account`() {
        // Arrange
        val account = FakeLegacyAccount.create()
        val testSubject = createTestSubject(account)

        // Act
        testSubject.updateChannels()

        // Assert
        assertThat(notificationManager.getNotificationChannelGroup(account.id.toString()))
            .isNotNull()
            .prop("name") { it.name }
            .isEqualTo("fake")
    }

    @Test
    fun `channel group should fall back to the email address when the account name is null`() {
        assertChannelGroupFallsBackToEmail(accountName = null)
    }

    @Test
    fun `channel group should fall back to the email address when the account name is empty`() {
        assertChannelGroupFallsBackToEmail(accountName = "")
    }

    @Test
    fun `channel group should fall back to the email address when the account name is blank`() {
        assertChannelGroupFallsBackToEmail(accountName = "  ")
    }

    private fun assertChannelGroupFallsBackToEmail(accountName: String?) {
        // Arrange
        val account = FakeLegacyAccount.create().let {
            it.copy(name = accountName, profile = it.profile.copy(name = accountName.orEmpty()))
        }
        val testSubject = createTestSubject(account)

        // Act
        testSubject.updateChannels()

        // Assert
        assertThat(notificationManager.getNotificationChannelGroup(account.id.toString()))
            .isNotNull()
            .prop("name") { it.name }
            .isEqualTo(FakeLegacyAccount.ACCOUNT_EMAIL)
    }

    private fun createTestSubject(account: LegacyAccount) = NotificationChannelManager(
        accountManager = FakeLegacyAccountManager(listOf(account)),
        backgroundExecutor = { it.run() },
        notificationManager = notificationManager,
        resourceProvider = TestNotificationResourceProvider(),
        notificationLightDecoder = NotificationLightDecoder(),
        coroutineScope = TestScope(),
        logger = TestLogger(),
    )
}
