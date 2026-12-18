package com.fsck.k9.ui.choosefolder

import android.app.Activity
import android.content.Intent
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

class ChooseFolderResultContractTest : RobolectricTest() {
    private val testSubject = ChooseFolderResultContract(ChooseFolderActivity.Action.MOVE)

    @Test
    fun `parseResult should return the selected folder`() {
        // Arrange
        val folderId = LegacyFolderIdFactory.of(AccountIdFactory.create().value, 23L)
        val intent = createResultIntent(folderId)

        // Act
        val result = testSubject.parseResult(Activity.RESULT_OK, intent)

        // Assert
        assertThat(result).isEqualTo(
            ChooseFolderResultContract.Result(
                folderId = folderId,
                folderDisplayName = FOLDER_DISPLAY_NAME,
                messageReference = MESSAGE_REFERENCE,
            ),
        )
    }

    @Test
    fun `parseResult should return a selected folder that is not backed by legacy storage`() {
        // Arrange
        val folderId = FolderIdFactory.create()
        val intent = createResultIntent(folderId)

        // Act
        val result = testSubject.parseResult(Activity.RESULT_OK, intent)

        // Assert
        assertThat(result?.folderId).isEqualTo(folderId)
    }

    @Test
    fun `parseResult should return null when the result contains no selected folder`() {
        // Arrange
        val intent = Intent().apply {
            putExtra(ChooseFolderActivity.RESULT_FOLDER_DISPLAY_NAME, FOLDER_DISPLAY_NAME)
        }

        // Act
        val result = testSubject.parseResult(Activity.RESULT_OK, intent)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `parseResult should return null when the selected folder can't be read`() {
        // Arrange
        val intent = Intent().apply {
            putExtra(ChooseFolderActivity.RESULT_SELECTED_FOLDER_ID, "not a folder id")
            putExtra(ChooseFolderActivity.RESULT_FOLDER_DISPLAY_NAME, FOLDER_DISPLAY_NAME)
        }

        // Act
        val result = testSubject.parseResult(Activity.RESULT_OK, intent)

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `parseResult should return null when the selection was cancelled`() {
        // Arrange
        val intent = createResultIntent(FolderIdFactory.create())

        // Act
        val result = testSubject.parseResult(Activity.RESULT_CANCELED, intent)

        // Assert
        assertThat(result).isNull()
    }

    private fun createResultIntent(folderId: FolderId): Intent {
        return Intent().apply {
            putExtra(ChooseFolderActivity.RESULT_SELECTED_FOLDER_ID, folderId.toString())
            putExtra(ChooseFolderActivity.RESULT_FOLDER_DISPLAY_NAME, FOLDER_DISPLAY_NAME)
            putExtra(ChooseFolderActivity.RESULT_MESSAGE_REFERENCE, MESSAGE_REFERENCE)
        }
    }

    private companion object {
        const val FOLDER_DISPLAY_NAME = "Archive"
        const val MESSAGE_REFERENCE = "reference"
    }
}
