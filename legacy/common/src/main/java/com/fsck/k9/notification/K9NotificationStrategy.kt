package com.fsck.k9.notification

import net.thunderbird.core.android.common.contact.ContactRepository
import app.k9mail.legacy.di.DI
import com.fsck.k9.QuietTimeChecker
import com.fsck.k9.mail.K9MailLib
import com.fsck.k9.mail.Message
import com.fsck.k9.mailstore.LocalFolder
import com.fsck.k9.mailstore.LocalMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.core.common.mail.toEmailAddressOrNull
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.core.preference.notification.NotificationPreference
import net.thunderbird.feature.account.AccountId

private const val TAG = "K9NotificationStrategy"

class K9NotificationStrategy(
    private val contactRepository: ContactRepository,
    private val generalSettingsManager: GeneralSettingsManager,
    private val accountManager: LegacyAccountManager,
    private val logger: Logger,
) : NotificationStrategy {

    @Suppress("ReturnCount")
    override fun shouldNotifyForMessage(
        accountId: AccountId,
        localFolder: LocalFolder,
        message: LocalMessage,
        isOldMessage: Boolean,
    ): Boolean {
        val account = accountManager.findById(accountId) ?: return false

        if (!generalSettingsManager.getConfig().notification.isNotificationDuringQuietTimeEnabled &&
            generalSettingsManager.getConfig().notification.isQuietTime
        ) {
            logger.verbose(tag = TAG) { "No notification: Quiet time is active" }
            return false
        }

        if (!account.isNotifyNewMail) {
            logger.verbose(tag = TAG) { "No notification: Notifications are disabled" }
            return false
        }

        if (!localFolder.isVisible) {
            logger.verbose(tag = TAG) { "No notification: Message is in folder not being displayed" }
            return false
        }

        if (!localFolder.isNotificationsEnabled) {
            logger.verbose(tag = TAG) { "No notification: Notifications are not enabled for this folder" }
            return false
        }

        if (isOldMessage) {
            logger.verbose(tag = TAG) { "No notification: Message is old" }
            return false
        }

        if (message.isSet(Flag.SEEN)) {
            logger.verbose(tag = TAG) { "No notification: Message is marked as read" }
            return false
        }

        if (account.isIgnoreChatMessages && message.isChatMessage) {
            logger.verbose(tag = TAG) { "No notification: Notifications for chat messages are disabled" }
            return false
        }

        if (!account.isNotifySelfNewMail && account.isAnIdentity(message.from)) {
            logger.verbose(tag = TAG) { "No notification: Notifications for messages from yourself are disabled" }
            return false
        }

        if (account.isNotifyContactsMailOnly &&
            !contactRepository.hasAnyContactFor(message.from.asList().mapNotNull { it.address.toEmailAddressOrNull() })
        ) {
            logger.verbose(tag = TAG) { "No notification: Message is not from a known contact" }
            return false
        }

        return true
    }

    private val Message.isChatMessage: Boolean
        get() = getHeader(K9MailLib.CHAT_HEADER).isNotEmpty()

    @OptIn(ExperimentalTime::class)
    private val NotificationPreference.isQuietTime: Boolean
        get() {
            if (!isQuietTimeEnabled) {
                return false
            }

            val clock = DI.get<Clock>()
            val quietTimeChecker = QuietTimeChecker(
                clock = clock,
                quietTimeStart = quietTimeStarts,
                quietTimeEnd = quietTimeEnds,
            )
            return quietTimeChecker.isQuietTime
        }
}
