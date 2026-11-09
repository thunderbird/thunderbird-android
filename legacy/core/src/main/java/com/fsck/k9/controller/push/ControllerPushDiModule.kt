package com.fsck.k9.controller.push

import org.koin.dsl.module

internal val controllerPushDiModule = module {
    single { PushServiceManager(context = get(), logger = get()) }
    single { BootCompleteManager(context = get(), logger = get()) }
    single { AutoSyncManager(context = get(), generalSettingsManager = get(), logger = get()) }
    single {
        AccountPushControllerFactory(
            backendManager = get(),
            messagingController = get(),
            pushFolderTrackingRepository = get(),
            pushFoldersQueryRepository = get(),
            logger = get(),
        )
    }
    single {
        PushController(
            accountManager = get(),
            generalSettingsManager = get(),
            backendManager = get(),
            pushServiceManager = get(),
            bootCompleteManager = get(),
            autoSyncManager = get(),
            alarmPermissionManager = get(),
            pushNotificationManager = get(),
            connectivityManager = get(),
            accountPushControllerFactory = get(),
            pushFolderTrackingRepository = get(),
            logger = get(),
        )
    }

    single<AlarmPermissionManager> { AlarmPermissionManager(context = get(), alarmManager = get(), logger = get()) }
}
