package net.thunderbird.feature.funding.common.ui

import android.app.Application
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.fragment.app.FragmentActivity
import app.k9mail.core.ui.compose.testing.ComposeTest
import app.k9mail.core.ui.compose.testing.onNodeWithText
import net.thunderbird.components.ui.bolt.theme.thunderbird.ThunderbirdBoltTheme
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.funding.common.R
import net.thunderbird.feature.funding.common.ui.FundingReminderContainerFragment.Companion.FUNDING_DIALOG_BODY
import net.thunderbird.feature.funding.common.ui.FundingReminderContainerFragment.Companion.FUNDING_DIALOG_HEADER
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class FundingReminderContainerFragmentTest : ComposeTest() {

    private lateinit var activityController: ActivityController<FragmentActivity>

    @Before
    fun setUp() {
        startKoin {
            modules(
                module {
                    single<FeatureThemeProvider> { TestFeatureThemeProvider() }
                },
            )
        }
    }

    @After
    fun tearDown() {
        try {
            if (::activityController.isInitialized) {
                activityController.pause().stop().destroy()
            }
        } finally {
            stopKoin()
        }
    }

    @Test
    fun `given null arguments when fragment is shown then default content is displayed`() {
        // Arrange
        val arguments: Bundle? = null

        // Act
        showFragment(arguments)

        // Assert
        assertContent(
            headerRes = R.string.funding_reminder_title,
            bodyRes = R.string.funding_reminder_appeal_content,
        )
    }

    @Test
    fun `given empty arguments when fragment is shown then default content is displayed`() {
        // Arrange
        val arguments = Bundle()

        // Act
        showFragment(arguments)

        // Assert
        assertContent(
            headerRes = R.string.funding_reminder_title,
            bodyRes = R.string.funding_reminder_appeal_content,
        )
    }

    @Test
    fun `given zero resource ids when fragment is shown then default content is displayed`() {
        // Arrange
        val arguments = Bundle().apply {
            putInt(FUNDING_DIALOG_HEADER, 0)
            putInt(FUNDING_DIALOG_BODY, 0)
        }

        // Act
        showFragment(arguments)

        // Assert
        assertContent(
            headerRes = R.string.funding_reminder_title,
            bodyRes = R.string.funding_reminder_appeal_content,
        )
    }

    @Test
    fun `given explicit header and body when fragment is shown then supplied content is displayed`() {
        // Arrange
        val arguments = Bundle().apply {
            putInt(FUNDING_DIALOG_HEADER, R.string.funding_reminder_eoy_title)
            putInt(FUNDING_DIALOG_BODY, R.string.funding_reminder_eoy_content)
        }

        // Act
        showFragment(arguments)

        // Assert
        assertContent(
            headerRes = R.string.funding_reminder_eoy_title,
            bodyRes = R.string.funding_reminder_eoy_content,
        )
    }

    @Test
    fun `given missing header when fragment is shown then default header and supplied body are displayed`() {
        // Arrange
        val arguments = Bundle().apply {
            putInt(FUNDING_DIALOG_BODY, R.string.funding_reminder_eoy_content)
        }

        // Act
        showFragment(arguments)

        // Assert
        assertContent(
            headerRes = R.string.funding_reminder_title,
            bodyRes = R.string.funding_reminder_eoy_content,
        )
    }

    @Test
    fun `given missing body when fragment is shown then supplied header and default body are displayed`() {
        // Arrange
        val arguments = Bundle().apply {
            putInt(FUNDING_DIALOG_HEADER, R.string.funding_reminder_eoy_title)
        }

        // Act
        showFragment(arguments)

        // Assert
        assertContent(
            headerRes = R.string.funding_reminder_eoy_title,
            bodyRes = R.string.funding_reminder_appeal_content,
        )
    }

    private fun showFragment(arguments: Bundle?) {
        composeTestRule.runOnUiThread {
            activityController = Robolectric.buildActivity(FragmentActivity::class.java).setup()
            FundingReminderContainerFragment().apply {
                this.arguments = arguments
            }.showNow(activityController.get().supportFragmentManager, FUNDING_REMINDER_DIALOG_TAG)
        }
        composeTestRule.waitForIdle()
    }

    private fun assertContent(headerRes: Int, bodyRes: Int) {
        onNodeWithText(headerRes).assertIsDisplayed()
        onNodeWithText(bodyRes).assertIsDisplayed()
    }

    private companion object {
        const val FUNDING_REMINDER_DIALOG_TAG = "FundingReminderDialog"
    }
}

private class TestFeatureThemeProvider : FeatureThemeProvider {

    @Composable
    override fun WithTheme(content: @Composable () -> Unit) {
        ThunderbirdBoltTheme(content = content)
    }

    @Composable
    override fun WithTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
        ThunderbirdBoltTheme(darkTheme = darkTheme, content = content)
    }
}
