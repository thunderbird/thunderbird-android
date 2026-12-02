package net.thunderbird.feature.debug.settings.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.k9mail.core.ui.compose.common.koin.koinPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import net.thunderbird.components.ui.bolt.PreviewWithThemesLightDark
import net.thunderbird.core.android.common.provider.NotificationIconResourceProvider
import net.thunderbird.core.common.resources.StringsResourceManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.profile.AccountProfile
import net.thunderbird.feature.account.profile.AccountProfileRepository
import net.thunderbird.feature.debug.settings.navigation.SecretDebugSettingsRoute
import net.thunderbird.feature.debug.settings.ui.notification.DebugNotificationSectionViewModel
import net.thunderbird.feature.notification.api.content.InAppNotification
import net.thunderbird.feature.notification.api.content.Notification
import net.thunderbird.feature.notification.api.receiver.InAppNotificationStream

@PreviewLightDark
@Composable
private fun SecretDebugSettingsScreenPreview() {
    koinPreview {
        single<InAppNotificationStream> {
            object : InAppNotificationStream {
                override val notifications: StateFlow<Set<InAppNotification>> = MutableStateFlow(emptySet())
            }
        }
        single<NotificationIconResourceProvider> {
            object : NotificationIconResourceProvider {
                override val pushNotificationIcon: Int = 0
            }
        }
        single<DebugNotificationSectionViewModel> {
            DebugNotificationSectionViewModel(
                stringsResourceManager = object : StringsResourceManager {
                    override fun stringResource(resourceId: Int): String = "fake"

                    override fun stringResource(resourceId: Int, vararg formatArgs: Any?): String = "fake"
                },
                accountProfileRepository = object : AccountProfileRepository {
                    override fun getAll(): Flow<List<AccountProfile>> = flowOf(listOf())
                    override fun getById(id: AccountId): Flow<AccountProfile?> = flowOf(null)
                    override suspend fun update(accountProfile: AccountProfile) = Unit
                },
                notificationSender = { _: Notification -> error("not implemented") },
                inAppNotificationStream = get(),
                notificationIconResourceProvider = get(),
            )
        }
    } WithContent {
        PreviewWithThemesLightDark {
            SecretDebugSettingsScreen(
                starterTab = SecretDebugSettingsRoute().tab,
                onNavigateBack = { },
                onFinish = { },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
