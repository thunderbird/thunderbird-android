package com.fsck.k9.ui.messageview

import android.net.Uri
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.fsck.k9.mailstore.AttachmentViewInfo
import com.fsck.k9.ui.helper.SizeFormatter
import net.thunderbird.core.android.testing.RobolectricTest
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(qualifiers = "en")
class MessagePrinterAttachmentsTest : RobolectricTest() {
    private val sizeFormatter = SizeFormatter(RuntimeEnvironment.getApplication().resources)

    @Test
    fun `should return empty string when there are no attachments`() {
        // Arrange
        val attachments = emptyList<AttachmentViewInfo>()

        // Act
        val result = buildAttachmentsHtml(attachments, TITLE, sizeFormatter)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `should list attachment name and formatted size`() {
        // Arrange
        val attachments = listOf(attachment(displayName = "report.pdf", size = 2_500))

        // Act
        val result = buildAttachmentsHtml(attachments, TITLE, sizeFormatter)

        // Assert
        assertThat(result).isEqualTo("<p><b>Attachments:</b><br>report.pdf (2.5 kB)</p>")
    }

    @Test
    fun `should omit size when attachment size is unknown`() {
        // Arrange
        val attachments = listOf(
            attachment(displayName = "photo.jpg", size = AttachmentViewInfo.UNKNOWN_SIZE),
        )

        // Act
        val result = buildAttachmentsHtml(attachments, TITLE, sizeFormatter)

        // Assert
        assertThat(result).isEqualTo("<p><b>Attachments:</b><br>photo.jpg</p>")
    }

    @Test
    fun `should escape angle brackets in file name`() {
        // Arrange
        val attachments = listOf(attachment(displayName = "<script>.txt", size = 10))

        // Act
        val result = buildAttachmentsHtml(attachments, TITLE, sizeFormatter)

        // Assert
        assertThat(result).isEqualTo("<p><b>Attachments:</b><br>&lt;script&gt;.txt (10 B)</p>")
    }

    private fun attachment(displayName: String, size: Long) = AttachmentViewInfo(
        mimeType = "application/octet-stream",
        displayName = displayName,
        size = size,
        internalUri = Uri.EMPTY,
        inlineAttachment = false,
        part = null,
        isContentAvailable = true,
    )

    private companion object {
        const val TITLE = "Attachments"
    }
}
