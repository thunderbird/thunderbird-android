package com.fsck.k9.ui.push

import com.fsck.k9.controller.push.PushController
import com.fsck.k9.notification.NotificationChannelManager
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

internal val pushUiDiModule = module {
    factory<PushInfoContract.DisablePush> {
        val pushController: PushController = get()
        PushInfoContract.DisablePush { pushController.disablePush() }
    }

    viewModel {
        val notificationChannelManager: NotificationChannelManager = get()
        PushInfoViewModel(
            appNameProvider = get(),
            pushChannelId = notificationChannelManager.pushChannelId,
            disablePush = get(),
        )
    }
}
