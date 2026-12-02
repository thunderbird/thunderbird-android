package net.thunderbird.feature.mail.message.list.internal.ui.dialog

import android.os.Bundle
import androidx.fragment.app.FragmentManager
import net.thunderbird.feature.mail.message.list.ui.dialog.SetupArchiveFolderDialogFragmentFactory

private const val TAG = "SetupArchiveFolderDialogFragmentFactory"
const val ACCOUNT_UUID_ARG = "SetupArchiveFolderDialogFragmentFactory_accountUuid"

internal class DefaultSetupArchiveFolderDialogFragmentFactory: SetupArchiveFolderDialogFragmentFactory {


    override fun show(accountUuid: String, fragmentManager: FragmentManager) {
        SetupArchiveFolderDialogFragment()
            .apply {
                arguments = Bundle().apply { putString(ACCOUNT_UUID_ARG, accountUuid) }
            }
            .show(fragmentManager, TAG)
    }
}
