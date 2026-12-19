package net.thunderbird.feature.debug.settings.ui.featureflag

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.components.ui.testing.coroutines.MainDispatcherHelper
import net.thunderbird.core.featureflag.FeatureFlagKey
import net.thunderbird.core.featureflag.data.configstore.FeatureFlagConfigData
import net.thunderbird.core.featureflag.data.configstore.FeatureFlagConfigStore
import net.thunderbird.core.featureflag.keys.GeneratedFeatureFlagKey.ARCHIVE_MARKS_AS_READ
import net.thunderbird.core.featureflag.provider.RuntimeDebugOverrideFeatureFlagProvider
import net.thunderbird.feature.debug.settings.ui.featureflag.DebugFeatureFlagSectionContract.State

@OptIn(ExperimentalCoroutinesApi::class)
class DebugFeatureFlagSectionViewModelTest {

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
    fun `should ignore and remove stored overrides for feature flags that no longer exist`() = runTest {
        // Arrange
        val configStore = FakeFeatureFlagConfigStore()
        val runtimeProvider = RuntimeDebugOverrideFeatureFlagProvider(
            configStore = configStore,
            logger = TestLogger(),
            scope = backgroundScope,
        )
        runtimeProvider.setOverride(key = REMOVED_FLAG, enabled = true)
        runtimeProvider.setOverride(key = ARCHIVE_MARKS_AS_READ, enabled = true)

        // Act
        val testSubject = DebugFeatureFlagSectionViewModel(
            bundleDefaults = { mapOf(ARCHIVE_MARKS_AS_READ.key to false) },
            runtimeProvider = runtimeProvider,
        )
        runCurrent()

        // Assert
        assertThat(testSubject.state.value).isEqualTo(
            State(
                defaults = persistentMapOf(ARCHIVE_MARKS_AS_READ to false),
                overrides = persistentMapOf(ARCHIVE_MARKS_AS_READ to true),
            ),
        )
        assertThat(configStore.config.first().overrides).isEqualTo(mapOf(ARCHIVE_MARKS_AS_READ.key to true))
    }

    private companion object {
        /** A flag whose override was stored before the flag was removed from the catalog. */
        val REMOVED_FLAG = object : FeatureFlagKey {
            override val key: String = "removed_flag"
        }
    }
}

private class FakeFeatureFlagConfigStore : FeatureFlagConfigStore {
    private val state = MutableStateFlow(FeatureFlagConfigData.DEFAULT)

    override val config: Flow<FeatureFlagConfigData> = state

    override suspend fun update(transform: (FeatureFlagConfigData?) -> FeatureFlagConfigData) {
        state.update { current -> transform(current) }
    }

    override suspend fun clear() {
        state.value = FeatureFlagConfigData.DEFAULT
    }
}
