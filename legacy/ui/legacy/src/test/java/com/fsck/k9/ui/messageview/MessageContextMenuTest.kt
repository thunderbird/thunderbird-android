package com.fsck.k9.ui.messageview

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

class MessageContextMenuTest {
    @Test
    fun `short title should be returned unchanged`() {
        val text = "https://example.com/image.png"

        val result = contextMenuTitle(text)

        assertThat(result).isEqualTo(text)
    }

    @Test
    fun `long title should be truncated`() {
        val text = "https://example.com/?q=" + "A".repeat(10_000)

        val result = contextMenuTitle(text)

        assertThat(result).isEqualTo(text.take(500) + "…")
    }

    @Test
    fun `regular URL should support context menu`() {
        val result = supportsContextMenu("https://example.com/image.png")

        assertThat(result).isTrue()
    }

    @Test
    fun `data URL should not support context menu`() {
        val result = supportsContextMenu("DATA:image/png;base64,iVBORw0KGgo=")

        assertThat(result).isFalse()
    }

    @Test
    fun `very long URL should not support context menu`() {
        val result = supportsContextMenu("https://example.com/?q=" + "A".repeat(750_000))

        assertThat(result).isFalse()
    }
}
