package com.fsck.k9.ui.messageview

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.fsck.k9.ui.R
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.feature.mail.message.reader.api.domain.ReplyAction
import net.thunderbird.feature.mail.message.reader.api.domain.ReplyActions
import org.junit.Test
import org.robolectric.Robolectric

class MessageReplyBarTest : RobolectricTest() {
    private val activity = Robolectric.buildActivity(AppCompatActivity::class.java).create().get()
    private val context: Context =
        ContextThemeWrapper(activity, com.google.android.material.R.style.Theme_Material3_Light)
    private val listener = FakeMessageHeaderClickListener()
    private val testSubject = LayoutInflater.from(context)
        .inflate(R.layout.message_view_reply_bar, FrameLayout(context), false) as MessageReplyBar

    private val replyButton: View = testSubject.findViewById(R.id.reply_bar_reply)
    private val replyAllButton: View = testSubject.findViewById(R.id.reply_bar_reply_all)
    private val forwardButton: View = testSubject.findViewById(R.id.reply_bar_forward)

    @Test
    fun `bar is hidden until reply actions are known`() {
        assertThat(testSubject.isVisible).isFalse()
    }

    @Test
    fun `message with a single recipient only offers reply and forward`() {
        testSubject.show(ReplyActions(defaultAction = ReplyAction.REPLY))

        assertThat(testSubject.isVisible).isTrue()
        assertThat(visibleButtons()).containsExactly(true, false, true)
    }

    @Test
    fun `reply all is offered as additional action`() {
        testSubject.show(ReplyActions(ReplyAction.REPLY, additionalActions = listOf(ReplyAction.REPLY_ALL)))

        assertThat(visibleButtons()).containsExactly(true, true, true)
    }

    @Test
    fun `reply all is offered as default action`() {
        testSubject.show(ReplyActions(ReplyAction.REPLY_ALL, additionalActions = listOf(ReplyAction.REPLY)))

        assertThat(visibleButtons()).containsExactly(true, true, true)
    }

    @Test
    fun `message that can not be replied to only offers forward`() {
        testSubject.show(ReplyActions(defaultAction = null))

        assertThat(visibleButtons()).containsExactly(false, false, true)
    }

    @Test
    fun `buttons notify the listener`() {
        testSubject.setMessageHeaderClickListener(listener)

        replyButton.performClick()
        replyAllButton.performClick()
        forwardButton.performClick()

        assertThat(listener.replyToSenderCount).isEqualTo(1)
        assertThat(listener.menuItems).containsExactly(R.id.reply_all, R.id.forward)
    }

    private fun visibleButtons() = listOf(replyButton, replyAllButton, forwardButton).map { it.isVisible }

    private class FakeMessageHeaderClickListener : MessageHeaderClickListener {
        val menuItems = mutableListOf<Int>()
        var replyToSenderCount = 0

        override fun onParticipantsContainerClick() = Unit

        override fun onMenuItemClick(itemId: Int) {
            menuItems.add(itemId)
        }

        override fun onReplyToSenderClick() {
            replyToSenderCount++
        }

        override fun onViewAllAttachmentsClick() = Unit
    }
}
