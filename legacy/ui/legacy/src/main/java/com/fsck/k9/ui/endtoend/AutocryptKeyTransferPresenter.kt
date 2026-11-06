package com.fsck.k9.ui.endtoend

import android.app.PendingIntent
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.account.AccountIdFactory
import org.openintents.openpgp.OpenPgpApiManager
import org.openintents.openpgp.OpenPgpApiManager.OpenPgpApiManagerCallback
import org.openintents.openpgp.OpenPgpApiManager.OpenPgpProviderError

private const val TAG = "AutocryptKeyTransferPresenter"

class AutocryptKeyTransferPresenter internal constructor(
    lifecycleOwner: LifecycleOwner,
    private val openPgpApiManager: OpenPgpApiManager,
    private val accountManager: LegacyAccountManager,
    private val viewModel: AutocryptKeyTransferViewModel,
    private val view: AutocryptKeyTransferActivity,
    private val logger: Logger,
    private val presenterScope: CoroutineScope = MainScope(),
) {

    private lateinit var account: LegacyAccount
    private lateinit var showTransferCodePi: PendingIntent

    init {
        viewModel.autocryptSetupMessageLiveEvent.observe(lifecycleOwner) { msg ->
            msg?.let { onEventAutocryptSetupMessage(it) }
        }
        viewModel.autocryptSetupTransferLiveEvent.observe(lifecycleOwner) { pi ->
            onLoadedAutocryptSetupTransfer(pi)
        }
    }

    fun initFromIntent(accountUuid: String?) {
        if (accountUuid == null) {
            view.finishWithInvalidAccountError()
            return
        }

        account = accountManager.findById(AccountIdFactory.of(accountUuid))
            ?: error("Account $accountUuid not found")

        openPgpApiManager.setOpenPgpProvider(
            account.openPgpProvider,
            object : OpenPgpApiManagerCallback {
                override fun onOpenPgpProviderStatusChanged() {
                    if (openPgpApiManager.openPgpProviderState == OpenPgpApiManager.OpenPgpProviderState.UI_REQUIRED) {
                        view.finishWithProviderConnectError(openPgpApiManager.readableOpenPgpProviderName)
                    }
                }

                override fun onOpenPgpProviderError(error: OpenPgpProviderError) {
                    view.finishWithProviderConnectError(openPgpApiManager.readableOpenPgpProviderName)
                }
            },
        )

        view.setAddress(account.identities[0].email!!)

        viewModel.autocryptSetupTransferLiveEvent.recall()
    }

    fun onClickHome() {
        view.finishAsCancelled()
    }

    fun onClickTransferSend() {
        view.sceneGeneratingAndSending()

        presenterScope.launch {
            view.uxDelay()
            view.setLoadingStateGenerating()

            viewModel.autocryptSetupMessageLiveEvent.loadAutocryptSetupMessageAsync(
                openPgpApiManager.openPgpApi,
                account,
            )
        }
    }

    fun onClickShowTransferCode() {
        view.launchUserInteractionPendingIntent(showTransferCodePi)
    }

    private fun onEventAutocryptSetupMessage(setupMsg: AutocryptSetupMessage) {
        view.setLoadingStateSending()
        view.sceneGeneratingAndSending()

        viewModel.autocryptSetupTransferLiveEvent.sendMessageAsync(account.id, setupMsg)
    }

    private fun onLoadedAutocryptSetupTransfer(result: AutocryptSetupTransferResult?) {
        when (result) {
            null -> view.sceneBegin()
            is AutocryptSetupTransferResult.Success -> {
                showTransferCodePi = result.showTransferCodePi
                view.setLoadingStateFinished()
                view.sceneFinished()
            }

            is AutocryptSetupTransferResult.Failure -> {
                logger.error(tag = TAG, throwable = result.exception) { "Error sending setup message" }
                view.setLoadingStateSendingFailed()
                view.sceneSendError()
            }
        }
    }
}
