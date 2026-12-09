package com.fsck.k9.job

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.preference.BackgroundOps
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.feature.account.AccountId

private const val TAG = "MailSyncWorkerManager"

class MailSyncWorkerManager
@OptIn(ExperimentalTime::class)
constructor(
    private val workManager: WorkManager,
    val clock: Clock,
    val syncDebugLogger: Logger,
    val generalSettingsManager: GeneralSettingsManager,
    private val logger: Logger,
) {

    fun cancelMailSync(account: LegacyAccount) {
        logger.verbose(tag = TAG) { "Canceling mail sync worker for $account" }
        val uniqueWorkName = createUniqueWorkName(account.id)
        workManager.cancelUniqueWork(uniqueWorkName)
    }

    fun scheduleMailSync(account: LegacyAccount) {
        if (isNeverSyncInBackground()) return

        getSyncIntervalIfEnabled(account)?.let { syncIntervalMinutes ->
            logger.verbose(tag = TAG) { "Scheduling mail sync worker for $account" }
            logger.verbose(tag = TAG) { "  sync interval: $syncIntervalMinutes minutes" }
            syncDebugLogger.info(TAG, null) { "Scheduling mail sync worker $account" }
            syncDebugLogger.info(TAG, null) { "  sync interval: $syncIntervalMinutes minutes\"" }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresStorageNotLow(true)
                .build()

            val lastSyncTime = account.lastSyncTime
            logger.verbose(tag = TAG) { "  last sync time: ${Date(lastSyncTime)}" }
            syncDebugLogger.info(TAG, null) { "last sync time: $lastSyncTime" }

            val initialDelay = calculateInitialDelay(lastSyncTime, syncIntervalMinutes)
            logger.verbose(tag = TAG) { "  initial delay: $initialDelay ms" }
            syncDebugLogger.info(TAG, null) { "  initial delay: $initialDelay ms" }

            val data = workDataOf(MailSyncWorker.EXTRA_ACCOUNT_UUID to account.id.toString())

            val mailSyncRequest = PeriodicWorkRequestBuilder<MailSyncWorker>(syncIntervalMinutes, TimeUnit.MINUTES)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, INITIAL_BACKOFF_DELAY_MINUTES, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(data)
                .addTag(MAIL_SYNC_TAG)
                .build()

            val uniqueWorkName = createUniqueWorkName(account.id)
            workManager.enqueueUniquePeriodicWork(
                uniqueWorkName,
                ExistingPeriodicWorkPolicy.REPLACE,
                mailSyncRequest,
            )
        }
    }

    private fun isNeverSyncInBackground() =
        generalSettingsManager.getConfig().network.backgroundOps == BackgroundOps.NEVER

    private fun getSyncIntervalIfEnabled(account: LegacyAccount): Long? {
        val intervalMinutes = account.automaticCheckIntervalMinutes
        if (intervalMinutes <= INTERVAL_MINUTES_NEVER) {
            return null
        }

        return intervalMinutes.toLong()
    }

    private fun calculateInitialDelay(lastSyncTime: Long, syncIntervalMinutes: Long): Long {
        @OptIn(ExperimentalTime::class)
        val now = clock.now().toEpochMilliseconds()
        val nextSyncTime = lastSyncTime + (syncIntervalMinutes * 60L * 1000L)

        return if (lastSyncTime > now || nextSyncTime <= now) {
            0L
        } else {
            nextSyncTime - now
        }
    }

    private fun createUniqueWorkName(accountId: AccountId): String {
        return "$MAIL_SYNC_TAG:$accountId"
    }

    companion object {
        const val INTERVAL_MINUTES_NEVER = -1
        const val MAIL_SYNC_TAG = "MailSync"
        private const val INITIAL_BACKOFF_DELAY_MINUTES = 5L
    }
}
