package com.fsck.k9.ui.push

import androidx.compose.runtime.Composable
import com.fsck.k9.ui.push.PushInfoContract.State
import net.thunderbird.components.ui.bolt.PreviewWithThemesLightDark
import net.thunderbird.components.ui.bolt.common.annotation.PreviewDevices

@Composable
@PreviewDevices
internal fun PushInfoScreenPreview() {
    PreviewWithThemesLightDark {
        PushInfoScreen(
            state = State(
                appName = "Thunderbird",
                isConfigureNotificationVisible = true,
                isDisablePushEnabled = true,
            ),
            onEvent = {},
        )
    }
}
