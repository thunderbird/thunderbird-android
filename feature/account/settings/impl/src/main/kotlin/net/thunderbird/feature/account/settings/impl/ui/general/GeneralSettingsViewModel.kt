package net.thunderbird.feature.account.settings.impl.ui.general

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.outcome.handle
import net.thunderbird.core.ui.contract.mvi.BaseViewModel
import net.thunderbird.core.validation.input.IntegerInputField
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.settings.impl.domain.AccountSettingsDomainContract.AccountSettingError
import net.thunderbird.feature.account.settings.impl.domain.AccountSettingsDomainContract.UpdateGeneralSettingCommand
import net.thunderbird.feature.account.settings.impl.domain.AccountSettingsDomainContract.UseCase
import net.thunderbird.feature.account.settings.impl.ui.general.GeneralSettingsContract.Effect
import net.thunderbird.feature.account.settings.impl.ui.general.GeneralSettingsContract.Event
import net.thunderbird.feature.account.settings.impl.ui.general.GeneralSettingsContract.State

private const val TAG = "GeneralSettingsViewModel"

@Suppress("TooManyFunctions")
internal class GeneralSettingsViewModel(
    private val accountId: AccountId,
    private val getAccountName: UseCase.GetAccountName,
    private val getAccountProfile: UseCase.GetAccountProfile,
    private val updateGeneralSettings: UseCase.UpdateGeneralSettings,
    private val updateAvatarImage: UseCase.UpdateAvatarImage,
    private val logger: Logger,
    initialState: State = State(),
) : BaseViewModel<State, Event, Effect>(initialState), GeneralSettingsContract.ViewModel {

    init {
        observeAccountName()
        observeGeneralSettings()
    }

    override fun event(event: Event) {
        when (event) {
            is Event.OnBackPressed -> emitEffect(Effect.NavigateBack)
            is Event.OnAvatarChange -> updateSetting(UpdateGeneralSettingCommand.UpdateAvatar(event.avatar))
            is Event.OnColorChange -> updateSetting(UpdateGeneralSettingCommand.UpdateColor(event.color))
            is Event.OnNameChange -> updateSetting(UpdateGeneralSettingCommand.UpdateName(event.name))
            is Event.OnSelectAvatarImageClick -> emitEffect(Effect.OpenAvatarImagePicker)
            is Event.OnAvatarImagePicked -> onAvatarImagePicked(event)
            is Event.OnManageFoldersSelected -> emitEffect(Effect.OpenManageFolders)
            is Event.OnAccountIdClick -> emitEffect(Effect.CopyAccountId(accountId.toString()))
        }
    }

    private fun onAvatarImagePicked(event: Event.OnAvatarImagePicked) {
        viewModelScope.launch {
            updateAvatarImage(accountId, event.uri).handle(
                onSuccess = { avatarImage ->
                    updateSetting(UpdateGeneralSettingCommand.UpdateAvatar(avatarImage))
                },
                onFailure = { handleError(it) },
            )
        }
    }

    private fun observeAccountName() {
        getAccountName(accountId)
            .onEach { outcome ->
                outcome.handle(
                    onSuccess = { updateState { state -> state.copy(subtitle = it) } },
                    onFailure = { handleError(it) },
                )
            }.launchIn(viewModelScope)
    }

    private fun observeGeneralSettings() {
        getAccountProfile(accountId)
            .onEach { outcome ->
                outcome.handle(
                    onSuccess = { profile ->
                        updateState { state ->
                            state.copy(
                                name = state.name.updateValue(profile.name),
                                color = IntegerInputField(value = profile.color),
                                avatar = profile.avatar,
                            )
                        }
                    },
                    onFailure = { handleError(it) },
                )
            }.launchIn(viewModelScope)
    }

    private fun updateSetting(command: UpdateGeneralSettingCommand) {
        viewModelScope.launch {
            updateGeneralSettings(accountId, command)
        }
    }

    private fun handleError(error: AccountSettingError) {
        when (error) {
            is AccountSettingError.NotFound -> logger.error(tag = TAG, message = { error.message })
            is AccountSettingError.StorageError -> logger.error(tag = TAG, message = { error.message })
            is AccountSettingError.UnsupportedFormat -> logger.error(tag = TAG, message = { error.message })
            is AccountSettingError.UnsupportedMessageFormat -> logger.error(tag = TAG, message = { error.message })
            is AccountSettingError.UnsupportedQuoteStyle -> logger.error(tag = TAG, message = { error.message })
        }
    }
}
