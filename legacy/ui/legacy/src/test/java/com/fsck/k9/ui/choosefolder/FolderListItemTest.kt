package com.fsck.k9.ui.choosefolder

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import kotlin.test.Test
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

private val ACCOUNT_ID = AccountIdFactory.create()

class FolderListItemTest {

    @Test
    fun `identifier should be the same for the same folder`() {
        // Arrange
        val folderId = FolderIdFactory.create()

        // Act
        val first = createItem(folderId).identifier
        val second = createItem(folderId).identifier

        // Assert
        assertThat(second).isEqualTo(first)
    }

    @Test
    fun `identifier should differ between folders backed by legacy storage`() {
        // Arrange
        val folderIds = (0L until FOLDER_COUNT).map { LegacyFolderIdFactory.of(ACCOUNT_ID.value, it) }

        // Act
        val identifiers = folderIds.map { createItem(it).identifier }.toSet()

        // Assert
        assertThat(identifiers).hasSize(folderIds.size)
    }

    @Test
    fun `identifier should differ between folders not backed by legacy storage`() {
        // Arrange
        val folderIds = List(FOLDER_COUNT.toInt()) { FolderIdFactory.create() }

        // Act
        val identifiers = folderIds.map { createItem(it).identifier }.toSet()

        // Assert
        assertThat(identifiers).hasSize(folderIds.size)
    }

    @Test
    fun `identifier should differ between folders of both kinds`() {
        // Arrange
        val legacyFolderIds = (0L until FOLDER_COUNT).map { LegacyFolderIdFactory.of(ACCOUNT_ID.value, it) }
        val otherFolderIds = List(FOLDER_COUNT.toInt()) { FolderIdFactory.create() }
        val folderIds = legacyFolderIds + otherFolderIds

        // Act
        val identifiers = folderIds.map { createItem(it).identifier }.toSet()

        // Assert
        assertThat(identifiers).hasSize(folderIds.size)
    }

    private fun createItem(folderId: FolderId) = FolderListItem(
        folderId = folderId,
        folderIconResource = 0,
        displayName = "irrelevant",
    )

    private companion object {
        const val FOLDER_COUNT = 10_000L
    }
}
