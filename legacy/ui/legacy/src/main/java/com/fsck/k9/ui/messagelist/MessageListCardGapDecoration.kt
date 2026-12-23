package com.fsck.k9.ui.messagelist

import android.graphics.Rect
import android.view.View
import androidx.annotation.Px
import androidx.recyclerview.widget.RecyclerView
import com.fsck.k9.ui.messagelist.item.ComposableMessageViewHolder
import com.fsck.k9.ui.messagelist.item.MessageViewHolder

/**
 * Leaves a gap below each message, so the cards of a stack remain separate items.
 */
internal class MessageListCardGapDecoration(@Px private val gap: Int) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val viewHolder = parent.getChildViewHolder(view)
        if (viewHolder is MessageViewHolder || viewHolder is ComposableMessageViewHolder) {
            outRect.bottom = gap
        }
    }
}
