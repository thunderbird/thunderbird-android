package com.fsck.k9.notification

import net.thunderbird.components.core.logging.Logger
import org.koin.dsl.module

internal val notificationDiModule = module {
    single<NotificationActionCreator> {
        K9NotificationActionCreator(
            context = get(),
            defaultFolderProvider = get(),
            accountManager = get(),
            generalSettingsManager = get(),
        )
    }
    single<NotificationResourceProvider> { K9NotificationResourceProvider(get()) }
    single<NotificationStrategy> {
        K9NotificationStrategy(
            contactRepository = get(),
            generalSettingsManager = get(),
            accountManager = get(),
            logger = get(),
        )
    }
}
