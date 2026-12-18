package com.fsck.k9.ui.settings

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import net.thunderbird.core.ui.contract.mvi.UnidirectionalViewModel
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.funding.api.FundingType

internal interface SettingsContract {

    interface ViewModel : UnidirectionalViewModel<State, Event, Effect>

    @Stable
    data class AccountItem(
        val id: AccountId,
        val name: String?,
        val email: String,
    )

    @Stable
    data class State(
        val accounts: ImmutableList<AccountItem> = persistentListOf(),
        val fundingType: FundingType = FundingType.NO_FUNDING,
        val brandName: String = "",
    )

    sealed interface Event {
        data object OnGeneralSettingsClick : Event
        data class OnAccountClick(val accountId: AccountId) : Event
        data class OnAccountMove(val accountId: AccountId, val newPosition: Int) : Event
        data object OnAddAccountClick : Event
        data object OnExportSettingsClick : Event
        data object OnImportSettingsClick : Event
        data object OnAboutClick : Event
        data object OnGetHelpClick : Event
        data object OnSupportClick : Event
    }

    sealed interface Effect {
        data object NavigateToGeneralSettings : Effect
        data class NavigateToAccountSettings(val accountId: AccountId) : Effect
        data object NavigateToAddAccount : Effect
        data object NavigateToExportSettings : Effect
        data object NavigateToImportSettings : Effect
        data object NavigateToAbout : Effect
        data object OpenHelpUrl : Effect
        data object NavigateToFunding : Effect
        data object OpenFundingUrl : Effect
        data object LaunchOnboarding : Effect
    }
}
