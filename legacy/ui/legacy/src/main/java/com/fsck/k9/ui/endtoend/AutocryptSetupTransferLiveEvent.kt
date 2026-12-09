package com.fsck.k9.ui.endtoend

import android.app.PendingIntent
import com.fsck.k9.controller.MessagingController
import com.fsck.k9.helper.SingleLiveEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.account.AccountId

class AutocryptSetupTransferLiveEvent(
    private val messagingController: MessagingController,
    logger: Logger,
    private val eventScope: CoroutineScope = MainScope(),
) : SingleLiveEvent<AutocryptSetupTransferResult>(logger) {

    fun sendMessageAsync(accountId: AccountId, setupMsg: AutocryptSetupMessage) {
        eventScope.launch {
            val setupMessage = async(Dispatchers.IO) {
                messagingController.sendMessageBlocking(accountId, setupMsg.setupMessage)
            }

            delay(2000)

            try {
                setupMessage.await()
                value = AutocryptSetupTransferResult.Success(setupMsg.showTransferCodePi)
            } catch (e: Exception) {
                value = AutocryptSetupTransferResult.Failure(e)
            }
        }
    }
}

sealed class AutocryptSetupTransferResult {
    data class Success(val showTransferCodePi: PendingIntent) : AutocryptSetupTransferResult()
    data class Failure(val exception: Exception) : AutocryptSetupTransferResult()
}
