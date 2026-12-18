package com.fsck.k9.preferences

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import net.thunderbird.core.preference.display.inboxSettings.DisplayInboxSettings
import net.thunderbird.core.preference.display.inboxSettings.DisplayInboxSettingsPreferenceManager
import net.thunderbird.core.preference.display.visualSettings.DisplayVisualSettings
import net.thunderbird.core.preference.display.visualSettings.DisplayVisualSettingsPreferenceManager
import net.thunderbird.feature.navigation.drawer.api.NavigationDrawerExternalContract.DrawerConfig
import org.junit.Test

class DefaultDrawerConfigManagerTest {
    private val inboxSettings = MutableStateFlow(DisplayInboxSettings())
    private val visualSettings = MutableStateFlow(DisplayVisualSettings())

    @Test
    fun `getConfigFlow() should emit new config when settings change`() = runTest {
        val testSubject = DefaultDrawerConfigManager(
            coroutineScope = backgroundScope,
            displayInboxSettingsPreferenceManager = FakeInboxSettingsManager(inboxSettings),
            displayVisualSettingsPreferenceManager = FakeVisualSettingsManager(visualSettings),
        )

        testSubject.getConfigFlow().test {
            assertThat(awaitItem()).isEqualTo(config(unifiedFolders = false, expandAllFolder = false))

            inboxSettings.value = DisplayInboxSettings(isShowUnifiedInbox = true)
            assertThat(awaitItem()).isEqualTo(config(unifiedFolders = true, expandAllFolder = false))

            visualSettings.value = DisplayVisualSettings(drawerExpandAllFolder = true)
            assertThat(awaitItem()).isEqualTo(config(unifiedFolders = true, expandAllFolder = true))
        }
    }

    private fun config(unifiedFolders: Boolean, expandAllFolder: Boolean) = DrawerConfig(
        showUnifiedFolders = unifiedFolders,
        showStarredCount = false,
        expandAllFolder = expandAllFolder,
    )

    private class FakeInboxSettingsManager(
        private val state: MutableStateFlow<DisplayInboxSettings>,
    ) : DisplayInboxSettingsPreferenceManager {
        override fun save(config: DisplayInboxSettings) {
            state.value = config
        }

        override fun getConfig() = state.value

        override fun getConfigFlow() = state
    }

    private class FakeVisualSettingsManager(
        private val state: MutableStateFlow<DisplayVisualSettings>,
    ) : DisplayVisualSettingsPreferenceManager {
        override fun save(config: DisplayVisualSettings) {
            state.value = config
        }

        override fun getConfig() = state.value

        override fun getConfigFlow() = state
    }
}
