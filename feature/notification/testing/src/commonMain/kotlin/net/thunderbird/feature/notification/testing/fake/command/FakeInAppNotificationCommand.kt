package net.thunderbird.feature.notification.testing.fake.command

import net.thunderbird.feature.notification.api.command.NotificationCommand
import net.thunderbird.feature.notification.api.command.outcome.NotificationCommandOutcome
import net.thunderbird.feature.notification.api.content.InAppNotification
import net.thunderbird.feature.notification.api.receiver.NotificationNotifier
import net.thunderbird.feature.notification.testing.fake.FakeInAppNotification
import net.thunderbird.feature.notification.testing.fake.receiver.FakeInAppNotificationNotifier

class FakeInAppNotificationCommand(
    notification: InAppNotification = FakeInAppNotification(),
    notifier: NotificationNotifier<InAppNotification> = FakeInAppNotificationNotifier(),
) : NotificationCommand<InAppNotification>(notification, notifier) {
    override suspend fun execute(): NotificationCommandOutcome<InAppNotification> =
        error("not implemented")
}
