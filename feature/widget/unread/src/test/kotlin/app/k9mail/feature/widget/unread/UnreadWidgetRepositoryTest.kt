package app.k9mail.feature.widget.unread

import app.k9mail.feature.widget.unread.UnreadWidgetRepository.Companion.fromStoredFolderId
import app.k9mail.feature.widget.unread.UnreadWidgetRepository.Companion.toStoredFolderId
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

class UnreadWidgetRepositoryTest {
    @Test
    fun `folder backed by legacy storage should be stored as its legacy number`() {
        // Arrange
        val folderId = LegacyFolderIdFactory.of(42L)

        // Act
        val result = toStoredFolderId(folderId)

        // Assert
        assertThat(result).isEqualTo("42")
    }

    @Test
    fun `folder not backed by legacy storage should be stored as its text`() {
        // Arrange
        val folderId = FolderIdFactory.create()

        // Act
        val result = toStoredFolderId(folderId)

        // Assert
        assertThat(result).isEqualTo(folderId.toString())
    }

    @Test
    fun `stored legacy number should be read as legacy folder`() {
        // Act
        val result = fromStoredFolderId("42")

        // Assert
        assertThat(result).isEqualTo(LegacyFolderIdFactory.of(42L))
    }

    @Test
    fun `stored folder text should be read as folder id`() {
        // Arrange
        val folderId = FolderIdFactory.create()

        // Act
        val result = fromStoredFolderId(folderId.toString())

        // Assert
        assertThat(result).isEqualTo(folderId)
    }

    @Test
    fun `stored negative number should be read as no folder`() {
        // Act
        val result = fromStoredFolderId("-1")

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `unreadable stored value should be read as no folder`() {
        // Act
        val result = fromStoredFolderId("not a folder id")

        // Assert
        assertThat(result).isNull()
    }
}
