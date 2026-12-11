package com.fsck.k9.ui.settings

import androidx.lifecycle.viewModelScope
import com.fsck.k9.ui.settings.SettingsContract.AccountItem
import com.fsck.k9.ui.settings.SettingsContract.Effect
import com.fsck.k9.ui.settings.SettingsContract.Event
import com.fsck.k9.ui.settings.SettingsContract.State
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.common.provider.BrandNameProvider
import net.thunderbird.core.ui.contract.mvi.BaseViewModel
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.funding.api.FundingManager
import net.thunderbird.feature.funding.api.FundingType

internal class SettingsViewModel(
    private val accountManager: LegacyAccountManager,
    fundingManager: FundingManager,
    brandNameProvider: BrandNameProvider,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseViewModel<State, Event, Effect>(
    initialState = State(
        fundingType = fundingManager.getFundingType(),
        brandName = brandNameProvider.brandName,
    ),
),
    SettingsContract.ViewModel {

    init {
        observeAccounts()
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            accountManager.observeAll().collect { accounts ->
                if (accounts.isEmpty()) {
                    emitEffect(Effect.LaunchOnboarding)
                } else {
                    val accountItems = accounts.map { account ->
                        AccountItem(
                            id = account.id,
                            name = account.name,
                            email = account.email,
                        )
                    }.toImmutableList()

                    updateState { currentState ->
                        currentState.copy(accounts = accountItems)
                    }
                }
            }
        }
    }

    override fun event(event: Event) {
        when (event) {
            is Event.OnGeneralSettingsClick -> emitEffect(Effect.NavigateToGeneralSettings)
            is Event.OnAccountClick -> emitEffect(Effect.NavigateToAccountSettings(event.accountId))
            is Event.OnAccountMove -> moveAccount(event.accountId, event.newPosition)
            is Event.OnAddAccountClick -> emitEffect(Effect.NavigateToAddAccount)
            is Event.OnExportSettingsClick -> emitEffect(Effect.NavigateToExportSettings)
            is Event.OnImportSettingsClick -> emitEffect(Effect.NavigateToImportSettings)
            is Event.OnAboutClick -> emitEffect(Effect.NavigateToAbout)
            is Event.OnGetHelpClick -> emitEffect(Effect.OpenHelpUrl)
            is Event.OnSupportClick -> handleSupportClick()
        }
    }

    private fun handleSupportClick() {
        when (state.value.fundingType) {
            FundingType.GOOGLE_PLAY -> emitEffect(Effect.NavigateToFunding)
            FundingType.LINK -> emitEffect(Effect.OpenFundingUrl)
            FundingType.NO_FUNDING -> Unit
        }
    }

    private fun moveAccount(accountId: AccountId, newPosition: Int) {
        viewModelScope.launch(ioDispatcher) {
            withContext(NonCancellable) {
                accountManager.moveAccount(accountId, newPosition)
            }
        }
    }
}
