package net.thunderbird.feature.mail.folder

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class UnifiedFolderSettingsTest {

    @Test
    fun `given default settings when includes is called then includes every role`() {
        // Arrange
        val testSubject = UnifiedFolderSettings()

        FolderRole.entries.forEach { role ->
            // Act
            val result = testSubject.includes(role)

            // Assert
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `given excluded role when includes is called then excludes only that role`() {
        // Arrange
        val testSubject = UnifiedFolderSettings(excludedRoles = setOf(FolderRole.SENT))

        // Act
        val sentResult = testSubject.includes(FolderRole.SENT)
        val inboxResult = testSubject.includes(FolderRole.INBOX)

        // Assert
        assertThat(sentResult).isFalse()
        assertThat(inboxResult).isTrue()
    }

    @Test
    fun `given excluded account when includes is called then excludes every role except the outbox`() {
        // Arrange
        val testSubject = UnifiedFolderSettings(isAccountIncluded = false)

        FolderRole.entries.filter { it != FolderRole.OUTBOX }.forEach { role ->
            // Act
            val result = testSubject.includes(role)

            // Assert
            assertThat(result).isFalse()
        }
    }

    @Test
    fun `given excluded account and outbox role when includes is called then includes the outbox`() {
        // Arrange
        val testSubject = UnifiedFolderSettings(
            isAccountIncluded = false,
            excludedRoles = setOf(FolderRole.OUTBOX),
        )

        // Act
        val result = testSubject.includes(FolderRole.OUTBOX)

        // Assert
        assertThat(result).isTrue()
    }
}
