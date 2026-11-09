package com.fsck.k9.job

import android.content.ContentResolver
import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.fsck.k9.controller.MessagingController
import com.fsck.k9.mail.AuthType
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.preference.BackgroundOps
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.feature.account.AccountIdFactory

private const val TAG = "MailSyncWorker"

// IMPORTANT: Update K9WorkerFactory when moving this class and the FQCN no longer starts with "com.fsck.k9".
class MailSyncWorker(
    private val messagingController: MessagingController,
    private val accountManager: LegacyAccountManager,
    private val generalSettingsManager: GeneralSettingsManager,
    private val logger: Logger,
    context: Context,
    parameters: WorkerParameters,
) : Worker(context, parameters) {

    override fun doWork(): Result {
        val accountId = inputData.getString(EXTRA_ACCOUNT_UUID)?.let { AccountIdFactory.of(it) }
        requireNotNull(accountId)

        logger.debug(tag = TAG) { "Executing periodic mail sync for account $accountId" }

        if (isBackgroundSyncDisabled()) {
            logger.debug(tag = TAG) { "Background sync is disabled. Skipping mail sync." }
            return Result.success()
        }

        val account = accountManager.findById(accountId)
        if (account == null) {
            logger.error(tag = TAG) { "Account $accountId not found. Can't perform mail sync." }
            return Result.failure()
        }

        if (account.isPeriodicMailSyncDisabled) {
            logger.debug(tag = TAG) { "Periodic mail sync has been disabled for this account. Skipping mail sync." }
            return Result.success()
        }

        if (account.incomingServerSettings.isMissingCredentials) {
            logger.debug(tag = TAG) { "Password for this account is missing. Skipping mail sync." }
            return Result.success()
        }

        if (account.incomingServerSettings.authenticationType == AuthType.XOAUTH2 && account.oAuthState == null) {
            logger.debug(tag = TAG) { "Account requires sign-in. Skipping mail sync." }
            return Result.success()
        }

        val success = messagingController.performPeriodicMailSync(accountId)

        return if (success) Result.success() else Result.retry()
    }

    private fun isBackgroundSyncDisabled(): Boolean {
        return when (generalSettingsManager.getConfig().network.backgroundOps) {
            BackgroundOps.NEVER -> true
            BackgroundOps.ALWAYS -> false
            BackgroundOps.WHEN_CHECKED_AUTO_SYNC -> !ContentResolver.getMasterSyncAutomatically()
        }
    }

    private val LegacyAccount.isPeriodicMailSyncDisabled
        get() = automaticCheckIntervalMinutes <= 0

    companion object {
        const val EXTRA_ACCOUNT_UUID = "accountUuid"
    }
}
