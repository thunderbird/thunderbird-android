package com.fsck.k9.ui.settings

import androidx.compose.runtime.Composable
import com.fsck.k9.ui.settings.SettingsContract.AccountItem
import com.fsck.k9.ui.settings.SettingsContract.State
import kotlinx.collections.immutable.persistentListOf
import net.thunderbird.components.ui.bolt.PreviewWithThemesLightDark
import net.thunderbird.components.ui.bolt.common.annotation.PreviewDevices
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.funding.api.FundingType

@Composable
@PreviewDevices
internal fun SettingsScreenPreview() {
    PreviewWithThemesLightDark {
        SettingsScreen(
            state = State(
                accounts = persistentListOf(
                    AccountItem(
                        id = AccountIdFactory.of("11111111-1111-4111-8111-111111111111"),
                        name = "Personal",
                        email = "personal@example.org",
                    ),
                    AccountItem(
                        id = AccountIdFactory.of("22222222-2222-4222-8222-222222222222"),
                        name = "Work",
                        email = "work@example.org",
                    ),
                    AccountItem(
                        id = AccountIdFactory.of("33333333-3333-4333-8333-333333333333"),
                        name = null,
                        email = "minimal@example.org",
                    ),
                ),
                fundingType = FundingType.GOOGLE_PLAY,
                brandName = "Thunderbird",
            ),
            onEvent = {},
        )
    }
}
