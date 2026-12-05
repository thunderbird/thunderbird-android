package net.thunderbird.feature.notification.impl.ui.dialog

import androidx.fragment.app.FragmentManager
import net.thunderbird.feature.notification.api.ui.dialog.ErrorNotificationsDialogFragmentFactory

private const val TAG = "ErrorNotificationsDialogFragment"

internal class DefaultErrorNotificationsDialogFragmentFactory : ErrorNotificationsDialogFragmentFactory {

    override fun show(fragmentManager: FragmentManager) {
        ErrorNotificationsDialogFragment().show(fragmentManager, TAG)
    }
}
