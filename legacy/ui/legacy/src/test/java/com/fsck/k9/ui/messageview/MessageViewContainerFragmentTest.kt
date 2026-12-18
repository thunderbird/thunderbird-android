package com.fsck.k9.ui.messageview

import androidx.fragment.app.FragmentActivity
import app.k9mail.legacy.message.controller.MessageReference
import assertk.assertThat
import assertk.assertions.isTrue
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import org.junit.Test
import org.robolectric.Robolectric

private val ACCOUNT_ID = AccountIdFactory.of("6b84207b-25de-4dab-97c3-953bbf03fec6")
private val MESSAGE_REFERENCE = MessageReference(
    accountId = ACCOUNT_ID,
    folderId = LegacyFolderIdFactory.of(ACCOUNT_ID.value, 1L),
    uid = "uid-1",
)

class MessageViewContainerFragmentTest : RobolectricTest() {

    @Test
    fun `hotkey actions before the container is resumed are ignored`() {
        // Arrange
        val activityController = Robolectric.buildActivity(TestActivity::class.java).create()
        val testSubject = MessageViewContainerFragment.newInstance(MESSAGE_REFERENCE, isShowAccountIndicator = false)
        activityController.get().supportFragmentManager.beginTransaction()
            .add(android.R.id.content, testSubject)
            .commitNow()

        // Act
        testSubject.invokeAllHotkeyActions()

        // Assert
        assertThat(testSubject.isAdded).isTrue()
    }

    @Test
    fun `hotkey actions before the message view fragment exists are ignored`() {
        // Arrange
        val activityController = Robolectric.buildActivity(TestActivity::class.java).setup()
        val testSubject = MessageViewContainerFragment.newInstance(MESSAGE_REFERENCE, isShowAccountIndicator = false)
        activityController.get().supportFragmentManager.beginTransaction()
            .add(android.R.id.content, testSubject)
            .commitNow()

        // Act
        testSubject.invokeAllHotkeyActions()

        // Assert
        assertThat(testSubject.isResumed).isTrue()
    }

    private fun MessageViewContainerFragment.invokeAllHotkeyActions() {
        onDelete()
        onReply()
        onReplyAll()
        onForward()
        onToggleRead()
        onToggleFlagged()
        onMove()
        onCopy()
        onArchive()
    }

    class TestActivity : FragmentActivity(),
        MessageViewContainerFragment.MessageViewContainerListener {
        override fun closeMessageView() = Unit
        override fun setActiveMessage(messageReference: MessageReference) = Unit
    }
}
