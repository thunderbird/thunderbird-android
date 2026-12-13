package com.fsck.k9.ui.push

import com.fsck.k9.controller.push.PushController
import com.fsck.k9.notification.NotificationChannelManager
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

internal val pushUiDiModule = module {
    viewModel {
        val notificationChannelManager: NotificationChannelManager = get()
        val pushController: PushController = get()
        PushInfoViewModel(
            appNameProvider = get(),
            pushChannelId = notificationChannelManager.pushChannelId,
            disablePush = pushController::disablePush,
        )
    }
}
