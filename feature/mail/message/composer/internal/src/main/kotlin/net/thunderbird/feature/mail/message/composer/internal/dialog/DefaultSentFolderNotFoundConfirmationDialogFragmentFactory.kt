package net.thunderbird.feature.mail.message.composer.internal.dialog

import android.os.Bundle
import androidx.fragment.app.FragmentManager
import net.thunderbird.feature.mail.message.composer.dialog.SentFolderNotFoundConfirmationDialogFragmentFactory
import net.thunderbird.feature.mail.message.composer.dialog.SentFolderNotFoundConfirmationDialogFragmentFactory.Companion.ACCOUNT_UUID_ARG

private const val TAG = "SentFolderNotFoundConfirmationDialogFragment"

internal class DefaultSentFolderNotFoundConfirmationDialogFragmentFactory :
    SentFolderNotFoundConfirmationDialogFragmentFactory {
    override fun show(accountUuid: String, fragmentManager: FragmentManager) {
        SentFolderNotFoundConfirmationDialogFragment().apply {
            arguments = Bundle().apply { putString(ACCOUNT_UUID_ARG, accountUuid) }
            show(fragmentManager, TAG)
        }
    }
}
