package net.thunderbird.feature.changelog.internal

import net.thunderbird.feature.changelog.internal.ui.ChangelogViewModel
import net.thunderbird.feature.changelog.internal.ui.RecentChangesViewModel
import net.thunderbird.feature.navigation.changelog.api.ChangeLogMode
import net.thunderbird.feature.navigation.changelog.api.ChangelogNavigation
import net.thunderbird.feature.navigation.changelog.api.RecentChangesContract
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

val featureChangelogDiModule = module {
    single<ChangelogProvider> { ChangelogProvider(context = get(), provider = get(), logger = get()) }
    single<ChangelogVersionHistory> {
        ChangelogVersionHistory(
            context = get(),
            changeLogProvider = get(),
            logger = get(),
            storageProvider = get(),
        )
    }
    single { ChangeLogManager(changelogVersionHistory = get(), appCoroutineScope = get(named("AppCoroutineScope"))) }
    viewModel { (mode: ChangeLogMode) ->
        ChangelogViewModel(generalSettingsManager = get(), changeLogManager = get(), mode = mode)
    }
    viewModel {
        RecentChangesViewModel(generalSettingsManager = get(), changeLogManager = get())
    } bind RecentChangesContract.ViewModel::class
    single<ChangelogNavigation> { DefaultChangelogNavigation() }
}
