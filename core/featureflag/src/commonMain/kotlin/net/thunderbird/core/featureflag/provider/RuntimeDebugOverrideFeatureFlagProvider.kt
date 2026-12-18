package net.thunderbird.core.featureflag.provider

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.io.IOException
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.featureflag.FeatureFlagKey
import net.thunderbird.core.featureflag.data.configstore.FeatureFlagConfigData
import net.thunderbird.core.featureflag.data.configstore.FeatureFlagConfigStore
import net.thunderbird.core.featureflag.data.configstore.safeUpdate
import net.thunderbird.core.featureflag.keys.GeneratedFeatureFlagKey
import net.thunderbird.core.featureflag.model.FlagOverrides
import net.thunderbird.core.featureflag.provider.context.FeatureFlagContext

private const val TAG = "RuntimeDebugOverrideFeatureFlagProvider"

/**
 * Runtime feature-flag provider that owns the debug overrides.
 */
class RuntimeDebugOverrideFeatureFlagProvider(
    private val configStore: FeatureFlagConfigStore,
    private val logger: Logger,
    // The dispatcher is inlined here on purpose: as a separate parameter its default would be
    // evaluated even when a scope is supplied, which throws wherever Dispatchers.Main is absent.
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : BaseCatalogFeatureFlagProvider(
    providerName = "runtime_catalog",
    logger = logger,
    scope = scope,
) {
    private val forcedResolvedFlags = MutableStateFlow<FlagOverrides?>(null)

    /** The current debug overrides (flag key -> enabled), observable by the debug settings UI. */
    val data: StateFlow<FeatureFlagConfigData> = configStore
        .config
        .onEach { data ->
            logger.verbose(TAG) { "$logPrefix runtime override data update: $data" }
            // Keeps flag evaluation in sync with the persisted overrides, so a toggle takes effect
            // without recreating the provider.
            forcedResolvedFlags.update { data.overrides }
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = FeatureFlagConfigData.DEFAULT,
        )

    val overrides: Flow<FlagOverrides> = data.map { it.overrides }

    override val resolvedFlags: StateFlow<FlagOverrides> =
        combine(overrides, forcedResolvedFlags) { overrides, forced ->
            overrides + forced.orEmpty()
        }.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap(),
        )

    override suspend fun initialize(initialContext: FeatureFlagContext) {
        super.initialize(initialContext)
        updateState { CatalogFeatureFlagProvider.State.Resolved }
    }

    /** Sets the override for [key] to [enabled] and persists it. */
    suspend fun setOverride(key: FeatureFlagKey, enabled: Boolean) {
        val key = key.key
        logger.verbose(TAG) { "$logPrefix overriding '$key' with '$enabled' value" }
        configStore.safeUpdate { current: FeatureFlagConfigData ->
            current.copy(overrides = current.overrides + (key to enabled))
        }
    }

    /** Removes the override for [key] and persists the change. */
    suspend fun clearOverride(key: FeatureFlagKey) {
        val key = key.key
        logger.verbose(TAG) { "$logPrefix clearing '$key' override" }
        configStore.safeUpdate { current: FeatureFlagConfigData ->
            current.copy(overrides = current.overrides - key)
        }
    }

    /** Removes all overrides and persists the change. */
    suspend fun clearAllOverrides() {
        logger.verbose(TAG) { "$logPrefix clearing all flag overrides" }
        // Only the overrides are dropped; clearing the whole store would also discard the
        // per-install targeting key used for rollout bucketing.
        configStore.safeUpdate { current: FeatureFlagConfigData ->
            current.copy(overrides = emptyMap())
        }
    }

    /**
     * Removes the overrides of flags that no longer exist, e.g. an override stored before its flag was removed,
     * and persists the change. Nothing is written when there is nothing to remove.
     *
     * The cleanup is best-effort: storage failures are logged and the stored overrides are left as they are.
     */
    suspend fun clearUnknownOverrides() {
        try {
            val unknownKeys = configStore.config.first().overrides.keys.filter { key -> key.isUnknownFlagKey() }
            if (unknownKeys.isEmpty()) return

            logger.verbose(TAG) { "$logPrefix clearing overrides of unknown flags: $unknownKeys" }
            configStore.safeUpdate { current: FeatureFlagConfigData ->
                current.copy(overrides = current.overrides.filterKeys { key -> !key.isUnknownFlagKey() })
            }
        } catch (e: IOException) {
            logger.warn(TAG, throwable = e) { "$logPrefix failed to clear overrides of unknown flags" }
        }
    }

    private fun String.isUnknownFlagKey(): Boolean = GeneratedFeatureFlagKey.fromKey(this) == null

    override fun toString(): String {
        return """
            |feature-flag provider '${metadata.name}':
            |   resolvedFlags = ${resolvedFlags()},
        """.trimMargin()
    }
}
