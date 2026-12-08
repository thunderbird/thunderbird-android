package com.fsck.k9.ui.choosefolder

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.ui.choosefolder.ChooseFolderActivity.Action
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

class ChooseFolderResultContract(
    private val action: Action,
) : ActivityResultContract<ChooseFolderResultContract.Input, ChooseFolderResultContract.Result?>() {

    override fun createIntent(context: Context, input: Input): Intent {
        return ChooseFolderActivity.buildLaunchIntent(
            context = context,
            action = action,
            accountId = input.accountId,
            currentFolderId = input.currentFolderId,
            scrollToFolderId = input.scrollToFolderId,
            messageReference = input.messageReference,
        )
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Result? {
        return intent.takeIf { resultCode == Activity.RESULT_OK }?.let {
            // A result without a selected folder is treated like a cancelled selection.
            val selectedFolderId = ChooseFolderActivity.parseFolderId(
                it.getStringExtra(ChooseFolderActivity.RESULT_SELECTED_FOLDER_ID),
            ) ?: return null

            Result(
                folderId = selectedFolderId,
                folderDisplayName = it.getStringExtra(ChooseFolderActivity.RESULT_FOLDER_DISPLAY_NAME)!!,
                messageReference = it.getStringExtra(ChooseFolderActivity.RESULT_MESSAGE_REFERENCE),
            )
        }
    }

    data class Input(
        val accountId: AccountId,
        val currentFolderId: FolderId? = null,
        val scrollToFolderId: FolderId? = null,
        val messageReference: MessageReference? = null,
    )

    data class Result(
        val folderId: FolderId,
        val folderDisplayName: String,
        val messageReference: String?,
    )
}
