package com.fsck.k9.ui.messagelist

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.fsck.k9.ui.messagelist.ScrolledContentDividerDecoration.Companion.isContentScrolled
import org.junit.Test

class ScrolledContentDividerDecorationTest {
    @Test
    fun `list at rest is not scrolled`() {
        assertThat(isContentScrolled(firstVisiblePosition = 0, firstVisibleTop = 0, contentTop = 0)).isFalse()
    }

    @Test
    fun `list at rest with empty notification banner is not scrolled`() {
        assertThat(isContentScrolled(firstVisiblePosition = 1, firstVisibleTop = 0, contentTop = 0)).isFalse()
    }

    @Test
    fun `list at rest below a global banner is not scrolled`() {
        assertThat(isContentScrolled(firstVisiblePosition = 1, firstVisibleTop = 80, contentTop = 80)).isFalse()
    }

    @Test
    fun `partially hidden first message means the list is scrolled`() {
        assertThat(isContentScrolled(firstVisiblePosition = 1, firstVisibleTop = -1, contentTop = 0)).isTrue()
    }

    @Test
    fun `later message at the top means the list is scrolled`() {
        assertThat(isContentScrolled(firstVisiblePosition = 2, firstVisibleTop = 0, contentTop = 0)).isTrue()
    }
}
