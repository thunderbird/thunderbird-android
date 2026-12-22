package com.fsck.k9.ui.messageview

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.core.view.isVisible
import com.fsck.k9.ui.R
import com.google.android.material.button.MaterialButtonGroup
import net.thunderbird.feature.mail.message.reader.api.domain.ReplyAction
import net.thunderbird.feature.mail.message.reader.api.domain.ReplyActions

/**
 * Bar with the reply and forward actions that is displayed below a message.
 *
 * Note: This view is tightly coupled to message_view_reply_bar.xml
 */
class MessageReplyBar(context: Context, attrs: AttributeSet?) : MaterialButtonGroup(context, attrs) {
    private lateinit var replyButton: View
    private lateinit var replyAllButton: View
    private lateinit var forwardButton: View

    override fun onFinishInflate() {
        super.onFinishInflate()
        replyButton = findViewById(R.id.reply_bar_reply)
        replyAllButton = findViewById(R.id.reply_bar_reply_all)
        forwardButton = findViewById(R.id.reply_bar_forward)
    }

    fun show(replyActions: ReplyActions) {
        val availableActions = replyActions.additionalActions + listOfNotNull(replyActions.defaultAction)
        replyButton.isVisible = ReplyAction.REPLY in availableActions
        replyAllButton.isVisible = ReplyAction.REPLY_ALL in availableActions
        isVisible = true
    }

    fun setMessageHeaderClickListener(listener: MessageHeaderClickListener?) {
        replyButton.setOnClickListener { listener?.onReplyToSenderClick() }
        replyAllButton.setOnClickListener { listener?.onMenuItemClick(R.id.reply_all) }
        forwardButton.setOnClickListener { listener?.onMenuItemClick(R.id.forward) }
    }
}
