package com.fsck.k9.job

import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager

private const val TAG = "K9JobManager"

class K9JobManager(
    private val workManager: WorkManager,
    private val accountManager: LegacyAccountManager,
    private val mailSyncWorkerManager: MailSyncWorkerManager,
    private val syncDebugFileLogManager: FileLogLimitWorkManager,
    private val logger: Logger,
) {
    fun scheduleDebugLogLimit(contentUriString: String): Flow<WorkInfo?> {
        return syncDebugFileLogManager.scheduleFileLogTimeLimit(contentUriString)
    }

    fun cancelDebugLogLimit() {
        syncDebugFileLogManager.cancelFileLogTimeLimit()
    }

    fun scheduleAllMailJobs() {
        logger.verbose(tag = TAG) { "scheduling all jobs" }
        scheduleMailSync()
    }

    fun scheduleMailSync(account: LegacyAccount) {
        mailSyncWorkerManager.cancelMailSync(account)
        mailSyncWorkerManager.scheduleMailSync(account)
    }

    private fun scheduleMailSync() {
        cancelAllMailSyncJobs()

        accountManager.findAll().forEach { account ->
            mailSyncWorkerManager.scheduleMailSync(account)
        }
    }

    private fun cancelAllMailSyncJobs() {
        logger.verbose(tag = TAG) { "canceling mail sync job" }
        workManager.cancelAllWorkByTag(MailSyncWorkerManager.MAIL_SYNC_TAG)
    }
}
