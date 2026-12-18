package net.thunderbird.core.featureflag.inject

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import net.thunderbird.core.configstore.ConfigId
import net.thunderbird.core.featureflag.data.configstore.DefaultFeatureFlagConfigStore
import net.thunderbird.core.featureflag.data.configstore.FeatureFlagConfigStore
import net.thunderbird.core.featureflag.domain.RemoteFeatureFlagDomainContract
import net.thunderbird.core.featureflag.domain.RemoteFeatureFlagDomainContract.FetchEnabledFeatureFlags
import net.thunderbird.core.featureflag.domain.usecase.DefaultFetchEnabledFeatureFlags
import net.thunderbird.core.featureflag.domain.usecase.DefaultUpdateRemoteFeatureFlagAvailability
import net.thunderbird.core.featureflag.inject.qualifier.FEATURE_FLAG_JSON_QUALIFIER
import net.thunderbird.core.featureflag.inject.qualifier.InjectQualifier
import net.thunderbird.core.featureflag.model.FlagRegistryOverride
import net.thunderbird.core.featureflag.navigation.DefaultRemoteFeatureFlagNavigation
import net.thunderbird.core.featureflag.navigation.RemoteFeatureFlagNavigation
import net.thunderbird.core.featureflag.provider.BundledCatalogFeatureFlagProvider
import net.thunderbird.core.featureflag.provider.BundledFeatureFlagDefaults
import net.thunderbird.core.featureflag.provider.CatalogFeatureFlagProvider
import net.thunderbird.core.featureflag.provider.RemoteCatalogFeatureFlagProvider
import net.thunderbird.core.featureflag.provider.evaluator.DefaultMultiFeatureFlagProviderEvaluator
import net.thunderbird.core.featureflag.provider.evaluator.MultiFeatureFlagProviderEvaluator
import net.thunderbird.core.featureflag.serialization.DefaultFeatureFlagCatalogJsonParser
import net.thunderbird.core.featureflag.serialization.FeatureFlagCatalogJsonParser
import net.thunderbird.core.featureflag.serialization.FlagRegistryOverrideSerializer
import net.thunderbird.core.featureflag.ui.RemoteFeatureFlagUiContract
import net.thunderbird.core.featureflag.ui.RemoteFeatureFlagViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureFlagModule = module {
    single(named(FEATURE_FLAG_JSON_QUALIFIER)) {
        Json {
            serializersModule = SerializersModule {
                contextual(kClass = FlagRegistryOverride::class, serializer = get<FlagRegistryOverrideSerializer>())
            }

            ignoreUnknownKeys = false
        }
    }
    factory<FeatureFlagCatalogJsonParser> {
        DefaultFeatureFlagCatalogJsonParser(
            json = get(named(FEATURE_FLAG_JSON_QUALIFIER)),
        )
    }
    single<FeatureFlagConfigStore> {
        DefaultFeatureFlagConfigStore(
            id = ConfigId(backend = "feature_flag", feature = "storage"),
            provider = get(),
        )
    }
    single {
        BundledCatalogFeatureFlagProvider(
            dataSource = get(named(InjectQualifier.Local)),
            logger = get(),
        )
    }
    single<CatalogFeatureFlagProvider>(named(InjectQualifier.Local)) {
        get<BundledCatalogFeatureFlagProvider>()
    }
    single<BundledFeatureFlagDefaults> {
        get<BundledCatalogFeatureFlagProvider>()
    }
    single {
        RemoteCatalogFeatureFlagProvider(
            configStore = get(),
            dataSource = get(named(InjectQualifier.Remote)),
            logger = get(),
        )
    }
    single<CatalogFeatureFlagProvider>(named(InjectQualifier.Remote)) {
        get<RemoteCatalogFeatureFlagProvider>()
    }

    single<MultiFeatureFlagProviderEvaluator> {
        DefaultMultiFeatureFlagProviderEvaluator(
            providers = buildList {
                getOrNull<CatalogFeatureFlagProvider>(named(InjectQualifier.InMemory))
                    ?.let { add(it) }
                // The remote catalog is disabled until its problems are fixed, so it is never fetched.
                // See https://github.com/thunderbird/thunderbird-android/issues/12166 and
                // https://github.com/thunderbird/thunderbird-android/issues/12167
                add(get<CatalogFeatureFlagProvider>(named(InjectQualifier.Local)))
            },
            logger = get(),
        )
    }
    single<FetchEnabledFeatureFlags> {
        DefaultFetchEnabledFeatureFlags(
            logger = get(),
            configStore = get(),
            featureFlagProvider = get(),
            remoteDataSource = get(named(InjectQualifier.Remote)),
        )
    }
    single<RemoteFeatureFlagDomainContract.UpdateRemoteFeatureFlagAvailability> {
        DefaultUpdateRemoteFeatureFlagAvailability(
            get(),
        )
    }
    single<RemoteFeatureFlagNavigation> { DefaultRemoteFeatureFlagNavigation(platformConfigProvider = get()) }
    viewModel<RemoteFeatureFlagUiContract.ViewModel> {
        RemoteFeatureFlagViewModel(get(), get())
    }
    includes(platformFeatureFlagModule)
}

expect val platformFeatureFlagModule: Module
