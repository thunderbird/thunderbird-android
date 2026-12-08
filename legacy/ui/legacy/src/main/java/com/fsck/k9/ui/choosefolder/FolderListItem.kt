package com.fsck.k9.ui.choosefolder

import android.view.View
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.fsck.k9.ui.R
import com.google.android.material.textview.MaterialTextView
import com.mikepenz.fastadapter.items.AbstractItem
import kotlin.uuid.ExperimentalUuidApi
import net.thunderbird.feature.mail.folder.FolderId

class FolderListItem(
    val folderId: FolderId,
    private val folderIconResource: Int,
    val displayName: String,
) : AbstractItem<FolderListViewHolder>() {
    override var identifier = folderId.toItemIdentifier()

    override val layoutRes = R.layout.folder_list_item
    override val type: Int = 1

    override fun getViewHolder(v: View) = FolderListViewHolder(v)

    override fun bindView(holder: FolderListViewHolder, payloads: List<Any>) {
        super.bindView(holder, payloads)
        holder.icon.setImageResource(folderIconResource)
        holder.name.text = displayName
    }
}

class FolderListViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
    val icon: ImageView = itemView.findViewById(R.id.folder_icon)
    val name: MaterialTextView = itemView.findViewById(R.id.folder_name)
}

/**
 * Returns a number that identifies this folder's row in the list.
 *
 * The list needs a numeric ID per row. It is derived from both halves of the folder ID and only used to tell rows
 * apart; it is not the folder's database ID and must not be stored or passed on.
 */
@OptIn(ExperimentalUuidApi::class)
private fun FolderId.toItemIdentifier(): Long {
    return value.toLongs { mostSignificantBits, leastSignificantBits -> mostSignificantBits xor leastSignificantBits }
}
