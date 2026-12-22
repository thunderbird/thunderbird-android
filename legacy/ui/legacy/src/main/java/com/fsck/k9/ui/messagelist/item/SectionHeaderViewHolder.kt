package com.fsck.k9.ui.messagelist.item

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import com.fsck.k9.ui.R
import com.google.android.material.textview.MaterialTextView

class SectionHeaderViewHolder(view: View) : MessageListViewHolder(view) {
    val titleView: MaterialTextView = view.findViewById(R.id.section_title)

    fun bind(title: String) {
        titleView.text = title
    }

    companion object {
        fun create(layoutInflater: LayoutInflater, parent: ViewGroup): SectionHeaderViewHolder {
            val view = layoutInflater.inflate(R.layout.message_list_item_section_header, parent, false)
            ViewCompat.setAccessibilityHeading(view, true)
            return SectionHeaderViewHolder(view)
        }
    }
}
